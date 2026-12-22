// The voice screen's test field: Debug builds only.
#if VOICE && DEBUG
import AVFoundation
import Foundation

/// Listens to the microphone and turns speech into text with tinyasr, until a silence or "Stop".
/// The audio and the model stay on the device. Main app only.
@MainActor
final class Dictation: ObservableObject {

    enum State: Equatable {
        case idle
        case needsPermission
        case denied
        case loading
        case listening
        case finishing
        case done
        case failed(String)
    }

    @Published private(set) var state: State = .idle
    @Published private(set) var text = ""
    @Published private(set) var level = 0.0

    /// `uz-Latn`, `uz-Cyrl` or `en`.
    var language: DictationHandoff.Language = .uzLatin

    private let engine = AVAudioEngine()
    private let worker = DictationWorker()
    private var epoch = 0

    var isBusy: Bool { state == .loading || state == .listening || state == .finishing }

    // MARK: Start and stop

    func start() {
        guard !isBusy, VoiceModelStore.filesAreReady else { return }
        text = ""
        level = 0
        if !MicrophonePermission.isGranted { state = .needsPermission }
        MicrophonePermission.request { [weak self] granted in
            guard let self else { return }
            if granted { self.begin() } else { self.state = .denied }
        }
    }

    /// "Stop": what was heard is finished and kept.
    func stop() {
        guard state == .listening || state == .loading else { return }
        finish()
    }

    /// Frees the model (the app leaves the screen or goes to the background).
    func unload() {
        guard !isBusy else { return }
        worker.unload()
    }

    private func begin() {
        state = .loading
        epoch += 1
        let mine = epoch
        worker.open(language: language.rawValue) { [weak self] error in
            guard let self, mine == self.epoch else { return }
            if let error { self.state = .failed(error) } else { self.startCapture(epoch: mine) }
        }
    }

    private func startCapture(epoch mine: Int) {
        do {
            let audio = AVAudioSession.sharedInstance()
            try audio.setCategory(.record, mode: .measurement, options: [])
            try audio.setActive(true)
            let input = engine.inputNode
            input.removeTap(onBus: 0)
            let worker = self.worker
            let tap = try AudioTap(format: input.outputFormat(forBus: 0)) { [weak self] samples in
                worker.feed(samples) { text, _, level, verdict in
                    DispatchQueue.main.async {
                        guard let self, mine == self.epoch, self.state == .listening else { return }
                        self.text = text
                        self.level = level
                        if verdict != .listen { self.finish() }
                    }
                }
            }
            input.installTap(onBus: 0, bufferSize: 4096, format: tap.format, block: tap.block)
            engine.prepare()
            try engine.start()
            state = .listening
        } catch {
            state = .failed(error.localizedDescription)
        }
    }

    private func finish() {
        guard state == .listening || state == .loading else { return }
        state = .finishing
        epoch += 1
        engine.inputNode.removeTap(onBus: 0)
        engine.stop()
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        worker.close { [weak self] result in
            DispatchQueue.main.async {
                self?.text = result
                self?.level = 0
                self?.state = .done
            }
        }
    }
}
#endif
