import XCTest

final class KeyboardSetupStateTests: XCTestCase {

    func testNothingEnabled() {
        XCTAssertEqual(KeyboardSetupState.resolve(activeLanguages: ["en-US", "emoji"],
                                                  reportedFullAccess: nil), .notEnabled)
    }

    func testCyrillicUzbekIsNotOurs() {
        XCTAssertEqual(KeyboardSetupState.resolve(activeLanguages: ["en-US", "uz-Cyrl"],
                                                  reportedFullAccess: nil), .notEnabled)
    }

    /// The old exact `uz-Latn` match never fired: iOS reports `uz`.
    func testAddedWithoutFullAccess() {
        XCTAssertEqual(KeyboardSetupState.resolve(activeLanguages: ["uz", "en-US"],
                                                  reportedFullAccess: nil), .addedNeedsFullAccess)
        XCTAssertEqual(KeyboardSetupState.resolve(activeLanguages: ["uz", "en-US"],
                                                  reportedFullAccess: false), .addedNeedsFullAccess)
    }

    /// Apple's Uzbek keyboard also reports `uz`: the input modes alone never mean ready.
    func testInputModesAloneNeverMeanReady() {
        XCTAssertNotEqual(KeyboardSetupState.resolve(activeLanguages: ["uz", "uz", "en-US"],
                                                     reportedFullAccess: nil), .ready)
    }

    func testReadyNeedsTheReportAndTheInputMode() {
        XCTAssertEqual(KeyboardSetupState.resolve(activeLanguages: ["uz"],
                                                  reportedFullAccess: true), .ready)
    }

    /// A stale `true` from before the keyboard was removed does not count.
    func testReportWithoutInputModeIsNotEnabled() {
        XCTAssertEqual(KeyboardSetupState.resolve(activeLanguages: ["en-US", "emoji"],
                                                  reportedFullAccess: true), .notEnabled)
        XCTAssertEqual(KeyboardSetupState.resolve(activeLanguages: ["en-US", "uz-Cyrl"],
                                                  reportedFullAccess: true), .notEnabled)
        XCTAssertEqual(KeyboardSetupState.resolve(activeLanguages: [],
                                                  reportedFullAccess: false), .notEnabled)
    }

    func testStatusSignalNameFollowsTheGroup() {
        XCTAssertEqual(KeyboardStatusSignal.name(forGroup: AppGroupContainer.defaultIdentifier),
                       "uz.yangialifbo.keyboard.keyboardStatusChanged")
        XCTAssertNotEqual(KeyboardStatusSignal.name, PreferencesSignal.name)
    }

    func testReportRoundTrips() {
        let prefs = KeyboardPrefs(suiteName: "uz.yangialifbo.tests.\(UUID().uuidString)",
                                  groupAvailable: false)
        XCTAssertNil(prefs.reportedFullAccess)
        prefs.reportFullAccess(true)
        XCTAssertEqual(prefs.reportedFullAccess, true)
        prefs.reportFullAccess(false)
        XCTAssertEqual(prefs.reportedFullAccess, false)
    }
}
