#if VOICE
import Foundation

/// Carries "the keyboard asked for dictation" (`yangialifbo://dictate`) to the SwiftUI tree. A cold start sets it
/// before the views exist, so the request is kept until shown.
@MainActor
final class VoiceRouter: ObservableObject {
    static let shared = VoiceRouter()

    /// The keyboard sent the person here to start the background session.
    @Published private(set) var fromKeyboard = false
    /// Counts requests, so a second tap on the keyboard's microphone starts a second round.
    @Published private(set) var requestID = 0

    func open(from url: URL) {
        guard DictationHandoff.parse(url) != nil else { return }
        fromKeyboard = true
        requestID += 1
        VoicePresenter.shared.present()
    }

    func finishedHandoff() { fromKeyboard = false }
}
#endif
