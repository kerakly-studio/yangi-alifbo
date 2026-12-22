import XCTest

/// Suggestions start on for a new install and off after an update; the value is written once
/// (`SuggestionsDefaultTest.kt`).
final class SuggestionsDefaultTests: XCTestCase {

    private var suite = ""
    private var localName = ""
    private var local: UserDefaults!

    override func setUp() {
        suite = "test.suggestions.\(UUID().uuidString)"
        localName = suite + ".local"
        local = UserDefaults(suiteName: localName)
    }

    override func tearDown() {
        UserDefaults().removePersistentDomain(forName: suite)
        UserDefaults().removePersistentDomain(forName: localName)
    }

    private func prefs() -> KeyboardPrefs {
        KeyboardPrefs(suiteName: suite, groupAvailable: true, local: local)
    }

    func testTheRule() {
        XCTAssertEqual(KeyboardPrefs.initialSuggestions(storedKeys: [], usedBefore: false), true)
        XCTAssertEqual(KeyboardPrefs.initialSuggestions(storedKeys: [], usedBefore: true), false)
        XCTAssertEqual(KeyboardPrefs.initialSuggestions(storedKeys: [KeyboardPrefs.Keys.layoutVariant], usedBefore: false), false)
        for used in [false, true] {
            XCTAssertNil(KeyboardPrefs.initialSuggestions(storedKeys: [KeyboardPrefs.Keys.suggestions], usedBefore: used))
        }
    }

    func testANewInstallStartsOnAndStaysSo() {
        let first = prefs()
        first.settleSuggestionsDefault(oldInstallKeys: ["old"])
        XCTAssertTrue(first.suggestionsEnabled)
        first.keyboardUsed = true
        local.set(1, forKey: "old")
        let later = prefs()
        later.settleSuggestionsDefault(oldInstallKeys: ["old"])
        XCTAssertTrue(later.suggestionsEnabled)
    }

    func testAnOldSharedSettingMeansAnUpdate() {
        let old = prefs()
        old.keyboardUsed = true
        old.settleSuggestionsDefault(oldInstallKeys: [])
        XCTAssertFalse(old.suggestionsEnabled)
    }

    func testAKeyOfThisProcessMeansAnUpdateAndTheUsersChoiceWins() {
        local.set(34.0, forKey: "old")
        let updated = prefs()
        updated.settleSuggestionsDefault(oldInstallKeys: ["old"])
        XCTAssertFalse(updated.suggestionsEnabled)
        updated.suggestionsEnabled = true
        updated.settleSuggestionsDefault(oldInstallKeys: ["old"])
        XCTAssertTrue(updated.suggestionsEnabled)
    }

    func testLayoutVariantIsStoredAsIs() {
        let prefs = prefs()
        prefs.layoutVariant = .abcUz
        prefs.layoutVariant = .qwertyEn
        XCTAssertEqual(prefs.layoutVariant, .qwertyEn)
        XCTAssertNil(prefs.store.object(forKey: "alphabet_variant"))
    }

    func testDropRetiredKeysRemovesOnlyThem() {
        let prefs = prefs()
        prefs.store.set("abc_uz", forKey: "alphabet_variant")
        prefs.store.set("tall", forKey: "keyboard_height")
        prefs.layoutVariant = .qwertyEn
        prefs.dropRetiredKeys()
        XCTAssertNil(prefs.store.object(forKey: "alphabet_variant"))
        XCTAssertNil(prefs.store.object(forKey: "keyboard_height"))
        XCTAssertEqual(prefs.layoutVariant, .qwertyEn)
        prefs.dropRetiredKeys()
    }
}
