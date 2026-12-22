import UIKit

/// Everything the "About us" screen points at, in one place.
enum AppLinks {
    static let website = URL(string: "https://kerakly.uz")!
    static let shareLink = "https://kerakly.uz/yangi-alifbo?src=app-ios"
    static let privacy = URL(string: "https://kerakly.uz/yangi-alifbo/privacy")!
    /// Our unchanged fork of dkaraush/tinyasr, pinned by tag `yangi-alifbo-voice-v1`.
    static let tinyasr = URL(string: "https://github.com/kerakly-studio/tinyasr")!
    static let otherApps = URL(string: "https://kerakly.uz/#ilovalar")!
    static let instagram = URL(string: "https://www.instagram.com/kerakly_studio/")!

    static let supportBot = "keraklySupportBot"
    static let channel = "kerakly_studio"

    /// Numeric App Store id (the part after `id` in the store link). Fill it in
    /// once the app is live: until then the "rate" row stays hidden.
    static let appStoreID = ""

    static var reviewURL: URL? {
        guard !appStoreID.isEmpty else { return nil }
        return URL(string: "https://apps.apple.com/app/id\(appStoreID)?action=write-review")
    }

    /// Opens the Telegram app when it is installed, the web page otherwise.
    static func openTelegram(_ name: String) {
        let app = URL(string: "tg://resolve?domain=\(name)")!
        let web = URL(string: "https://t.me/\(name)")!
        UIApplication.shared.open(app, options: [:]) { opened in
            if !opened {
                UIApplication.shared.open(web)
            }
        }
    }

    static func open(_ url: URL) {
        UIApplication.shared.open(url)
    }

    /// "1.1.0 (9)", read from the bundle so it can never go stale.
    static var versionText: String {
        let info = Bundle.main.infoDictionary
        let version = info?["CFBundleShortVersionString"] as? String ?? "?"
        let build = info?["CFBundleVersion"] as? String ?? "?"
        return "v\(version) (\(build))"
    }

    /// Prefilled for the "report a problem" share sheet.
    static var diagnosticsText: String {
        let device = UIDevice.current
        return "Yangi alifbo \(versionText)\n\(device.model), iOS \(device.systemVersion)\n\n"
    }
}
