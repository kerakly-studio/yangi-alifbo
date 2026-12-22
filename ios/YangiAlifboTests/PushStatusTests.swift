import XCTest

final class PushStatusTests: XCTestCase {

    private func freshDefaults() -> UserDefaults {
        let name = "PushStatusTests-\(UUID().uuidString)"
        let d = UserDefaults(suiteName: name)!
        d.removePersistentDomain(forName: name)
        return d
    }

    func testUnreportedStepIsNil() {
        XCTAssertNil(PushStatus.step(.apns, defaults: freshDefaults()))
    }

    func testRecordRoundTrip() {
        let d = freshDefaults()
        PushStatus.record(.apns, ok: false, detail: "no entitlement", defaults: d)
        XCTAssertEqual(PushStatus.step(.apns, defaults: d), .init(ok: false, detail: "no entitlement"))
        PushStatus.record(.apns, ok: true, defaults: d)
        XCTAssertEqual(PushStatus.step(.apns, defaults: d), .init(ok: true, detail: ""))
    }

    func testDetailIsShortenedAndSingleLine() {
        let long = String(repeating: "x", count: 200)
        XCTAssertEqual(PushStatus.shorten(long).count, PushStatus.maxDetail)
        XCTAssertEqual(PushStatus.shorten("a\nb"), "a b")
    }

    func testTopicsFailIfAnyFails() {
        let d = freshDefaults()
        PushStatus.recordTopics(errors: [nil, nil], defaults: d)
        XCTAssertEqual(PushStatus.step(.topics, defaults: d)?.ok, true)
        PushStatus.recordTopics(errors: [nil, NSError(domain: "x", code: 1, userInfo: [NSLocalizedDescriptionKey: "boom"])], defaults: d)
        XCTAssertEqual(PushStatus.step(.topics, defaults: d), .init(ok: false, detail: "boom"))
    }
}
