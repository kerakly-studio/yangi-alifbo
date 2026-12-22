import Foundation

/// The status card's `KeyboardSetupState`, kept current.
///
/// Worked out again on `refresh()` (the card calls it on appear and whenever the app
/// comes back to the foreground) and when the keyboard posts `KeyboardStatusSignal`,
/// which is what moves the card to "ready" while the user is still in the app's own
/// text field.
final class KeyboardStatusModel: ObservableObject {

    @Published private(set) var state = KeyboardStatus.current()

    private var isObserving = false

    init() {
        startObserving()
    }

    deinit {
        stopObserving()
    }

    func refresh() {
        let current = KeyboardStatus.current()
        if current != state {
            state = current
        }
    }

    // MARK: - Darwin notification

    private func startObserving() {
        guard !isObserving else { return }
        isObserving = true
        CFNotificationCenterAddObserver(
            CFNotificationCenterGetDarwinNotifyCenter(),
            Unmanaged.passUnretained(self).toOpaque(),
            { _, observer, _, _, _ in
                guard let observer else { return }
                let me = Unmanaged<KeyboardStatusModel>.fromOpaque(observer).takeUnretainedValue()
                // The keyboard has just written; give the defaults daemon a moment to
                // hand the new value to this process before it is read.
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.08) {
                    me.refresh()
                }
            },
            KeyboardStatusSignal.name as CFString,
            nil,
            .deliverImmediately
        )
    }

    private func stopObserving() {
        guard isObserving else { return }
        isObserving = false
        CFNotificationCenterRemoveObserver(
            CFNotificationCenterGetDarwinNotifyCenter(),
            Unmanaged.passUnretained(self).toOpaque(),
            CFNotificationName(KeyboardStatusSignal.name as CFString),
            nil
        )
    }
}
