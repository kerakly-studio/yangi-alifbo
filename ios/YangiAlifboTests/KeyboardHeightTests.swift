import XCTest

final class KeyboardHeightTests: XCTestCase {

    func testRowHeightsAreShareOfTheSystemKey() {
        XCTAssertEqual(KeyboardHeight.compact.baseRowHeight, 36)
        XCTAssertEqual(KeyboardHeight.normal.baseRowHeight, 42)
        XCTAssertEqual(KeyboardHeight.tall.baseRowHeight, 47)
        XCTAssertEqual(KeyboardHeight.xtall.baseRowHeight, 51)
    }
}
