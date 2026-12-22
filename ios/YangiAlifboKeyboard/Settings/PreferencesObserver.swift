import Foundation

/// Watches the shared defaults so a layout picked in the host app can reach a
/// keyboard that is already on screen (spec §6 - "prefs listener").
///
/// Two paths, because neither covers everything:
/// - `UserDefaults.didChangeNotification`, delivered reliably **inside** one process;
/// - a Darwin notification (`PreferencesSignal`) that the host app posts after each
///   write. It crosses the app <-> extension boundary, which the first one does not.
///   This is what makes "Always show number row" take effect while the keyboard is
///   open in the host app's own text field.
///
/// The controller also re-reads the preferences in `viewWillAppear`, which covers
/// an extension that was not running when the setting changed.
final class PreferencesObserver {

    var onChange: (() -> Void)?

    private let center: NotificationCenter
    private var token: NSObjectProtocol?
    private var isObservingDarwin = false

    init(center: NotificationCenter = .default) {
        self.center = center
    }

    deinit {
        stop()
    }

    func start() {
        stop()
        token = center.addObserver(forName: UserDefaults.didChangeNotification,
                                   object: nil,
                                   queue: .main) { [weak self] _ in
            self?.onChange?()
        }
        startDarwinObserver()
    }

    func stop() {
        if let token {
            center.removeObserver(token)
        }
        token = nil
        stopDarwinObserver()
    }

    // MARK: - Darwin notification

    private func startDarwinObserver() {
        guard !isObservingDarwin else { return }
        isObservingDarwin = true
        CFNotificationCenterAddObserver(
            CFNotificationCenterGetDarwinNotifyCenter(),
            Unmanaged.passUnretained(self).toOpaque(),
            { _, observer, _, _, _ in
                guard let observer else { return }
                let me = Unmanaged<PreferencesObserver>.fromOpaque(observer).takeUnretainedValue()
                // The host has just written; give the defaults daemon a moment to
                // hand the new values to this process before they are re-read.
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.08) {
                    me.onChange?()
                }
            },
            PreferencesSignal.name as CFString,
            nil,
            .deliverImmediately
        )
    }

    private func stopDarwinObserver() {
        guard isObservingDarwin else { return }
        isObservingDarwin = false
        CFNotificationCenterRemoveObserver(
            CFNotificationCenterGetDarwinNotifyCenter(),
            Unmanaged.passUnretained(self).toOpaque(),
            CFNotificationName(PreferencesSignal.name as CFString),
            nil
        )
    }
}
