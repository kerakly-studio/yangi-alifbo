import XCTest

/// The App Group fallback. Whether the entitlement is really held cannot be asserted
/// here: on the simulator `containerURL(forSecurityApplicationGroupIdentifier:)`
/// returns a path even for a group the process does not hold, so the check only means
/// something on a device. The flag's behaviour is tested by injecting the answer.
final class KeyboardPrefsTests: XCTestCase {

    func testTheFlagFollowsTheInjectedAvailability() {
        let suite = "uz.yangialifbo.tests.\(UUID().uuidString)"
        XCTAssertTrue(KeyboardPrefs(suiteName: suite, groupAvailable: true).usesSharedContainer)
        XCTAssertFalse(KeyboardPrefs(suiteName: suite, groupAvailable: false).usesSharedContainer)
    }

    func testValuesStillRoundTripWhenTheGroupIsMissing() {
        let prefs = KeyboardPrefs(suiteName: "uz.yangialifbo.tests.\(UUID().uuidString)",
                                  groupAvailable: false)
        prefs.doubleSpacePeriodEnabled = false
        XCTAssertFalse(prefs.doubleSpacePeriodEnabled)
        prefs.doubleSpacePeriodEnabled = true
        XCTAssertTrue(prefs.doubleSpacePeriodEnabled)
    }

    /// iOS has no custom background and no number row switch: nothing registers or reads them.
    func testTheRemovedSettingsAreGone() {
        let prefs = KeyboardPrefs(suiteName: "uz.yangialifbo.tests.\(UUID().uuidString)",
                                  groupAvailable: false)
        for key in ["number_row_enabled", "bg_mode", "bg_color", "bg_image_path", "bg_dim",
                    "key_style", "key_opacity"] {
            XCTAssertNil(prefs.store.object(forKey: key), key)
        }
        XCTAssertEqual(prefs.themeMode, .system)
    }

    func testPickerOrderMatchesTheSpec() {
        XCTAssertEqual(LayoutVariant.allCases.map(\.rawValue),
                       ["qwerty_uz", "qwerty_en", "classic_uz", "alphabet_wc", "qwerty_wc", "alphabet_uz", "abc_uz", "abc_wc"])
    }
}
