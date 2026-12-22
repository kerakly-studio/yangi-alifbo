import XCTest

final class AppGroupContainerTests: XCTestCase {

    func testDefaultWhenInfoValueIsMissingEmptyOrUnexpanded() {
        let fallback = AppGroupContainer.defaultIdentifier
        XCTAssertEqual(AppGroupContainer.resolve(infoValue: nil), fallback)
        XCTAssertEqual(AppGroupContainer.resolve(infoValue: ""), fallback)
        XCTAssertEqual(AppGroupContainer.resolve(infoValue: "$(APP_GROUP_ID)"), fallback)
        XCTAssertEqual(AppGroupContainer.resolve(infoValue: 5), fallback)
        XCTAssertEqual(AppGroupContainer.resolve(infoValue: "uz.no.group.prefix"), fallback)
    }

    func testCustomGroupIsTaken() {
        XCTAssertEqual(AppGroupContainer.resolve(infoValue: "group.com.example.yangialifbo.keyboard"),
                       "group.com.example.yangialifbo.keyboard")
    }

    func testDefaultKeepsTheOriginalNames() {
        XCTAssertEqual(AppGroupContainer.defaultIdentifier, "group.uz.yangialifbo.keyboard")
        XCTAssertEqual(PreferencesSignal.name(forGroup: AppGroupContainer.defaultIdentifier),
                       "uz.yangialifbo.keyboard.preferences-changed")
    }

    func testSignalNameFollowsTheGroup() {
        XCTAssertEqual(PreferencesSignal.name(forGroup: "group.com.example.yangialifbo.keyboard"),
                       "com.example.yangialifbo.keyboard.preferences-changed")
        XCTAssertEqual(AppGroupContainer.scope(of: "group.a.b"), "a.b")
    }
}
