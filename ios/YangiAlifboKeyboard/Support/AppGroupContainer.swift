import Foundation

/// The shared container both targets read and write (spec §5).
///
/// One place that knows the App Group id, so the keyboard, the host app, the
/// background photo and the clipboard history cannot drift apart.
enum AppGroupContainer {

    /// The id the project was built with: `APP_GROUP_ID` of `Config/Base.xcconfig` (or
    /// the git-ignored `Local.xcconfig`), which both `.entitlements` files and the
    /// `AppGroupIdentifier` Info.plist key read. Targets without that key (the unit tests)
    /// get the default.
    static let identifier = resolve(infoValue: Bundle.main.object(forInfoDictionaryKey: infoKey))

    static let infoKey = "AppGroupIdentifier"
    static let defaultIdentifier = "group.uz.yangialifbo.keyboard"

    /// Picks the id out of an Info.plist value; an absent, empty or unexpanded
    /// (`$(APP_GROUP_ID)`) value means the default.
    static func resolve(infoValue: Any?) -> String {
        guard let value = (infoValue as? String)?.trimmingCharacters(in: .whitespaces),
              value.hasPrefix("group."), !value.contains("$") else {
            return defaultIdentifier
        }
        return value
    }

    /// The group id without its `group.` prefix: what the bundle ids are built from
    /// (`uz.yangialifbo.keyboard`). Names that must be unique per install derive from it.
    static func scope(of identifier: String = AppGroupContainer.identifier) -> String {
        identifier.hasPrefix("group.") ? String(identifier.dropFirst("group.".count)) : identifier
    }

    /// `true` when this process really holds the App Group entitlement.
    ///
    /// `UserDefaults(suiteName:)` is **not** a valid check: it returns a non-nil object
    /// even without the entitlement (an unsigned simulator build, a missing capability),
    /// and then every process quietly keeps its own private copy of the settings, so the
    /// host app's switches never reach the keyboard. Only the container lookup tells.
    static func isAvailable(identifier: String = AppGroupContainer.identifier) -> Bool {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: identifier) != nil
    }

    static var rootURL: URL? {
        FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: identifier)
    }

    /// A subfolder of the container, created on demand.
    static func folderURL(named name: String, create: Bool = false) -> URL? {
        guard let rootURL else { return nil }
        let url = rootURL.appendingPathComponent(name, isDirectory: true)
        if create {
            try? FileManager.default.createDirectory(at: url,
                                                     withIntermediateDirectories: true)
        }
        return url
    }

    /// A file directly inside the container.
    static func fileURL(named name: String) -> URL? {
        rootURL?.appendingPathComponent((name as NSString).lastPathComponent,
                                        isDirectory: false)
    }
}
