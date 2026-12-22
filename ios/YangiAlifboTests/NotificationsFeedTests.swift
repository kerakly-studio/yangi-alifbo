import XCTest

final class NotificationsFeedTests: XCTestCase {

    private let sample = """
    {"items":[
      {"id":"1","title":"Old","body":"b","important":false,"created_at":"2026-11-01T12:00:00Z"},
      {"id":2,"title":"Newest","body":"b","url":"https://kerakly.uz","important":true,"created_at":"2026-11-27T09:30:00+05:00"},
      {"id":"3","title":"Mid","body":"b","url":"javascript:alert(1)","created_at":"2026-11-20T18:00:00.500+05:00"},
      {"title":"No id","body":"b"}
    ]}
    """

    private func parsed() throws -> [NotificationItem] {
        try NotificationsFeed.parse(Data(sample.utf8))
    }

    func testParsesFieldsAndSkipsEntriesWithoutId() throws {
        let items = try parsed()
        XCTAssertEqual(items.map(\.id), ["1", "2", "3"])
        XCTAssertTrue(items[1].important)
        XCTAssertFalse(items[0].important)
        XCTAssertEqual(items[1].url?.absoluteString, "https://kerakly.uz")
    }

    func testOnlyHttpLinksSurvive() throws {
        XCTAssertNil(try parsed()[2].url)
    }

    func testSortsNewestFirst() throws {
        XCTAssertEqual(NotificationsFeed.newestFirst(try parsed()).map(\.id), ["2", "3", "1"])
    }

    func testOffsetAndZuluStampsAgree() {
        XCTAssertEqual(NotificationsFeed.date("2026-11-01T12:00:00Z"),
                       NotificationsFeed.date("2026-11-01T17:00:00+05:00"))
    }

    func testUnreadableStampSortsLast() {
        XCTAssertEqual(NotificationsFeed.date("yesterday"), Date(timeIntervalSince1970: 0))
    }

    func testCountsUnread() throws {
        let items = try parsed()
        XCTAssertEqual(NotificationsFeed.unreadCount(items, read: ["1"]), 2)
        XCTAssertEqual(NotificationsFeed.unreadCount(items, read: ["1", "2", "3"]), 0)
    }

    func testRejectsWrongShape() {
        XCTAssertThrowsError(try NotificationsFeed.parse(Data(#"{"nope":[]}"#.utf8)))
    }
}
