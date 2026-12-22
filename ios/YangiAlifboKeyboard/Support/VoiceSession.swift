#if VOICE
import Foundation

/// The "warm session": once the keyboard's 🎤 has opened the app, the app keeps the microphone session and the
/// model alive in the background, and the next 🎤 dictates without leaving the field. This is what the two sides
/// say to each other: small files in the App Group plus a Darwin notification that carries no data.
///
/// - `voice-alive`: the app's heartbeat (a time), only while the microphone really delivers audio.
/// - `voice-command.json`: keyboard → app (start, stop, cancel).
/// - `voice-state.json`: app → keyboard (the words so far). Removed when the keyboard has used the last one.
struct VoiceMailbox {

    struct Command: Codable, Equatable {
        enum Action: String, Codable {
            /// Listen and report.
            case start
            /// Finish what was heard and report it as `done`.
            case stop
            /// Stop listening, report nothing: the keyboard keeps what is in the field.
            case cancel
        }
        var id: String
        var action: Action
        var language: DictationHandoff.Language
    }

    struct State: Codable, Equatable {
        enum Phase: String, Codable { case listening, finishing, done, failed }
        var id: String
        var phase: Phase
        /// The words the model has closed.
        var committed: String = ""
        /// `committed` plus the words it may still change.
        var text: String = ""
        /// Loudness, 0...1.
        var level: Double = 0
    }

    static let heartbeatEvery: TimeInterval = 2
    /// An older heartbeat means the session is gone: 🎤 opens the app again.
    static let heartbeatMaxAge: TimeInterval = 5

    static var commandSignal: String { AppGroupContainer.scope() + ".voice.command" }
    static var stateSignal: String { AppGroupContainer.scope() + ".voice.state" }

    let folder: URL

    /// `nil` without the App Group (no Full Access, an unsigned build).
    static var shared: VoiceMailbox? { AppGroupContainer.rootURL.map(VoiceMailbox.init(folder:)) }

    private var aliveURL: URL { folder.appendingPathComponent("voice-alive") }
    private var commandURL: URL { folder.appendingPathComponent("voice-command.json") }
    private var stateURL: URL { folder.appendingPathComponent("voice-state.json") }

    func beat(now: Date = Date()) {
        try? Data(String(now.timeIntervalSince1970).utf8).write(to: aliveURL, options: .atomic)
    }

    func isAlive(now: Date = Date()) -> Bool {
        guard let data = try? Data(contentsOf: aliveURL),
              let time = Double(String(decoding: data, as: UTF8.self)) else { return false }
        return abs(now.timeIntervalSince1970 - time) <= Self.heartbeatMaxAge
    }

    func send(_ command: Command) { write(command, to: commandURL) }
    func command() -> Command? { read(commandURL) }
    func report(_ state: State) { write(state, to: stateURL) }
    func state() -> State? { read(stateURL) }

    /// Nothing said stays behind.
    func clearState() { try? FileManager.default.removeItem(at: stateURL) }

    /// The session is over.
    func clear() {
        for url in [aliveURL, commandURL, stateURL] { try? FileManager.default.removeItem(at: url) }
    }

    private func write<T: Encodable>(_ value: T, to url: URL) {
        try? JSONEncoder().encode(value).write(to: url, options: .atomic)
    }

    private func read<T: Decodable>(_ url: URL) -> T? {
        (try? Data(contentsOf: url)).flatMap { try? JSONDecoder().decode(T.self, from: $0) }
    }
}

/// A Darwin notification: crosses the process line, carries no data, delivered on the main run loop.
final class DarwinSignal {
    private let name: String
    private let action: () -> Void

    init(_ name: String, _ action: @escaping () -> Void) {
        self.name = name
        self.action = action
        CFNotificationCenterAddObserver(
            CFNotificationCenterGetDarwinNotifyCenter(), Unmanaged.passUnretained(self).toOpaque(),
            { _, observer, _, _, _ in
                guard let observer else { return }
                let signal = Unmanaged<DarwinSignal>.fromOpaque(observer).takeUnretainedValue()
                DispatchQueue.main.async { [weak signal] in signal?.action() }
            },
            name as CFString, nil, .deliverImmediately)
    }

    deinit {
        CFNotificationCenterRemoveObserver(CFNotificationCenterGetDarwinNotifyCenter(),
                                           Unmanaged.passUnretained(self).toOpaque(), nil, nil)
    }

    static func post(_ name: String) {
        CFNotificationCenterPostNotification(CFNotificationCenterGetDarwinNotifyCenter(),
                                             CFNotificationName(name as CFString), nil, nil, true)
    }
}
#endif
