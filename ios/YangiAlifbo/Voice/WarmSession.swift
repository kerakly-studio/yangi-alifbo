#if VOICE
import AVFoundation
import UIKit

/// The host app's half of the warm session (see `VoiceMailbox`). Started while the app is on screen; from then on
/// the audio engine runs, in the background too, so the process stays alive and the keyboard can ask for words.
///
/// iOS does not let an app *start* recording from the background, so the microphone stays open for the whole
/// session (the orange dot). Between dictations every buffer is dropped unread. The session ends by itself after
/// `timeoutMinutes` without a dictation, or on a call, Siri or another recorder.
@MainActor
final class WarmSession: ObservableObject {
    static let shared = WarmSession()

    enum Phase: Equatable {
        case off
        /// Asked for the microphone, or the engine is up and no audio or model yet.
        case starting
        case ready
        case listening
        case failed(String)
        case denied
    }

    @Published private(set) var phase: Phase = .off
    /// Loudness of the running dictation, 0...1: the screen's waveform follows it.
    @Published private(set) var level = 0.0
    /// The last start or dictation: the timeout counts from here.
    @Published private(set) var lastUsed = Date()

    static let timeoutChoices = DictationHandoff.sessionChoices
    /// Read at each heartbeat, so a change applies to a running session. Kept in the App Group: the keyboard's
    /// explanation names the same number.
    static var timeoutMinutes: Int {
        get { DictationHandoff.sessionMinutes() }
        set { DictationHandoff.setSessionMinutes(newValue) }
    }

    private static let maxDictation: TimeInterval = 60

    private let engine = AVAudioEngine()
    private let recognizer = DictationWorker()
    private let mailbox = VoiceMailbox.shared
    private var commands: DarwinSignal?
    private var observers: [NSObjectProtocol] = []
    private var heartbeat: Timer?
    /// The running dictation's command id.
    private var runID: String?
    private var runStarted = Date.distantPast
    private var lastBuffer = Date.distantPast
    private var modelLoaded = false
    /// Changes with every start and end, so late callbacks of an older one are dropped.
    private var epoch = 0

    private init() {
        // Left over from a process that was killed.
        mailbox?.clear()
    }

    var isOn: Bool { phase == .ready || phase == .listening || phase == .starting }

    // MARK: Start and end

    func start() {
        lastUsed = Date()
        guard !isOn, VoiceModelStore.filesAreReady else { return }
        phase = .starting
        MicrophonePermission.request { [weak self] granted in
            guard let self, self.phase == .starting else { return }
            if granted { self.open() } else { self.phase = .denied }
        }
    }

    private func open() {
        epoch += 1
        let mine = epoch
        do {
            let audio = AVAudioSession.sharedInstance()
            // `.playAndRecord` + mixing: music and videos of other apps go on while the session waits.
            try audio.setCategory(.playAndRecord, mode: .default,
                                  options: [.mixWithOthers, .defaultToSpeaker, .allowBluetoothA2DP])
            // Without this the keyboard's vibration and clicks stop for as long as the microphone is open.
            try audio.setAllowHapticsAndSystemSoundsDuringRecording(true)
            try audio.setActive(true)
            try startEngine(epoch: mine)
        } catch {
            fail(error.localizedDescription)
            return
        }
        observe()
        commands = DarwinSignal(VoiceMailbox.commandSignal) { [weak self] in
            MainActor.assumeIsolatedCompat { self?.commandArrived() }
        }
        let timer = Timer(timeInterval: VoiceMailbox.heartbeatEvery, repeats: true) { [weak self] _ in
            MainActor.assumeIsolatedCompat { self?.tick() }
        }
        RunLoop.main.add(timer, forMode: .common)
        heartbeat = timer
        recognizer.load(threads: min(DictationWorker.performanceCores(), 2)) { [weak self] error in
            guard let self, mine == self.epoch else { return }
            if let error { self.fail(error); return }
            self.modelLoaded = true
            self.becomeReady()
        }
    }

    /// Ready once both the model is in memory and the microphone delivers.
    private func becomeReady() {
        guard phase == .starting, modelLoaded, lastBuffer != .distantPast else { return }
        phase = .ready
        lastUsed = Date()
        mailbox?.beat()
    }

    func end() {
        guard phase != .off else { return }
        if let runID { report(.init(id: runID, phase: .failed)) }
        close()
        phase = .off
    }

    private func fail(_ message: String) {
        Log.error("Voice session: \(message)")
        if let runID { report(.init(id: runID, phase: .failed)) }
        close()
        phase = .failed(message)
    }

    private func close() {
        epoch += 1
        runID = nil
        level = 0
        heartbeat?.invalidate()
        heartbeat = nil
        commands = nil
        observers.forEach(NotificationCenter.default.removeObserver)
        observers = []
        mailbox?.clear()
        engine.inputNode.removeTap(onBus: 0)
        engine.stop()
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        recognizer.unload()
        modelLoaded = false
        lastBuffer = .distantPast
    }

    // MARK: Audio

    private func startEngine(epoch mine: Int) throws {
        let input = engine.inputNode
        input.removeTap(onBus: 0)
        let tap = try AudioTap(format: input.outputFormat(forBus: 0)) { [weak self] samples in
            DispatchQueue.main.async {
                MainActor.assumeIsolatedCompat { self?.heard(samples, epoch: mine) }
            }
        }
        input.installTap(onBus: 0, bufferSize: 4096, format: tap.format, block: tap.block)
        engine.prepare()
        try engine.start()
    }

    private func heard(_ samples: [Float], epoch mine: Int) {
        guard mine == epoch else { return }
        let first = lastBuffer == .distantPast
        lastBuffer = Date()
        if first { becomeReady() }
        // Not dictating: the audio is dropped here.
        guard let id = runID, phase == .listening else { return }
        recognizer.feed(samples) { [weak self] text, committed, level, verdict in
            DispatchQueue.main.async {
                MainActor.assumeIsolatedCompat {
                    guard let self, self.runID == id, self.phase == .listening else { return }
                    self.level = level
                    self.report(.init(id: id, phase: .listening, committed: committed, text: text, level: level))
                    if verdict != .listen { self.finish() }
                }
            }
        }
    }

    // MARK: The keyboard's commands

    private func commandArrived() {
        guard let command = mailbox?.command() else { return }
        switch command.action {
        case .start:
            guard command.id != runID, phase == .ready || phase == .listening else { return }
            begin(command)
        case .stop:
            if command.id == runID { finish() }
        case .cancel:
            if command.id == runID { cancel() }
        }
    }

    private func begin(_ command: VoiceMailbox.Command) {
        if phase == .listening { cancel() }
        let id = command.id
        runID = id
        runStarted = Date()
        lastUsed = runStarted
        phase = .listening
        // The session opens on the recognizer's queue before any audio of this run is fed there.
        recognizer.open(language: command.language.rawValue) { [weak self] error in
            guard let self, self.runID == id, let error else { return }
            Log.error("Voice session: \(error)")
            self.report(.init(id: id, phase: .failed))
            self.settle()
        }
        report(.init(id: id, phase: .listening))
    }

    /// "Stop", a silence, or the time limit: the rest is recognized and sent.
    private func finish() {
        guard let id = runID, phase == .listening else { return }
        phase = .ready
        level = 0
        report(.init(id: id, phase: .finishing, committed: mailbox?.state()?.committed ?? "",
                     text: mailbox?.state()?.text ?? ""))
        recognizer.close { [weak self] result in
            DispatchQueue.main.async {
                MainActor.assumeIsolatedCompat {
                    guard let self, self.runID == id else { return }
                    self.report(.init(id: id, phase: .done, committed: result, text: result))
                    self.settle()
                }
            }
        }
    }

    private func cancel() {
        recognizer.close { _ in }
        mailbox?.clearState()
        settle()
    }

    private func settle() {
        runID = nil
        level = 0
        lastUsed = Date()
        if phase == .listening { phase = .ready }
    }

    private func report(_ state: VoiceMailbox.State) {
        mailbox?.report(state)
        DarwinSignal.post(VoiceMailbox.stateSignal)
    }

    // MARK: Heartbeat and interruptions

    private func tick() {
        let now = Date()
        // A heartbeat only while audio really arrives: a dead session must not look alive.
        if phase != .starting, engine.isRunning, now.timeIntervalSince(lastBuffer) < 3 { mailbox?.beat() }
        if phase == .listening {
            if now.timeIntervalSince(runStarted) >= Self.maxDictation { finish() }
        } else if runID == nil, now.timeIntervalSince(lastUsed) >= Double(Self.timeoutMinutes * 60) {
            end()
        }
    }

    private func observe() {
        let center = NotificationCenter.default
        let add = { (name: Notification.Name, action: @escaping @MainActor (Notification) -> Void) in
            self.observers.append(center.addObserver(forName: name, object: nil, queue: .main) { note in
                MainActor.assumeIsolatedCompat { action(note) }
            })
        }
        // A call, Siri, the system's dictation, another recorder: the microphone is theirs now.
        add(AVAudioSession.interruptionNotification) { [weak self] note in
            let raw = note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt
            if raw == AVAudioSession.InterruptionType.began.rawValue { self?.end() }
        }
        add(AVAudioSession.mediaServicesWereResetNotification) { [weak self] _ in self?.end() }
        // Headphones in or out: the engine stops and its input format may have changed.
        add(.AVAudioEngineConfigurationChange) { [weak self] _ in
            guard let self else { return }
            self.engine.stop()
            do { try self.startEngine(epoch: self.epoch) } catch { self.end() }
        }
        add(UIApplication.willTerminateNotification) { [weak self] _ in self?.end() }
    }
}

extension MainActor {
    /// `assumeIsolated` for iOS 15 and 16 too. Only from code that is already on the main thread.
    static func assumeIsolatedCompat(_ body: @MainActor () -> Void) {
        dispatchPrecondition(condition: .onQueue(.main))
        withoutActuallyEscaping(body) { escaping in
            unsafeBitCast(escaping, to: (() -> Void).self)()
        }
    }
}
#endif
