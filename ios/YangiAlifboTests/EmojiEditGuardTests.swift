import XCTest

final class EmojiEditGuardTests: XCTestCase {

    private typealias State = EmojiEditGuard.State

    private func state(_ before: String, _ after: String = "") -> State {
        State(before: before, after: after)
    }

    func testFivePicksReportedLateOrInStepsAreOurs() {
        var editGuard = EmojiEditGuard(state("salom "))
        var text = "salom "
        var seen = [state(text)]
        for emoji in ["😀", "👍🏽", "🇺🇿", "👨‍👩‍👧", "❤️"] {
            text += emoji
            editGuard.inserted(emoji, now: state(text))
            seen.append(state(text))
        }
        for report in seen {
            XCTAssertFalse(editGuard.isExternal(report, hasSelection: false))
        }
    }

    func testAStaleProxyRightAfterAPickIsOurs() {
        var editGuard = EmojiEditGuard(state("salom"))
        editGuard.inserted("😀", now: state("salom"))
        XCTAssertFalse(editGuard.isExternal(state("salom😀"), hasSelection: false))
    }

    func testAShortenedContextIsOurs() {
        var editGuard = EmojiEditGuard(state("Bir. Ikki "))
        editGuard.inserted("😀", now: state("Ikki 😀"))
        XCTAssertFalse(editGuard.isExternal(state("Ikki 😀"), hasSelection: false))
    }

    func testBackspaceOfAWholeEmojiOrOneCodePointIsOurs() {
        var whole = EmojiEditGuard(state("a👍🏽"))
        whole.deletedBackward(now: state("a👍🏽"))
        XCTAssertFalse(whole.isExternal(state("a"), hasSelection: false))

        var codePoint = EmojiEditGuard(state("a👍🏽"))
        codePoint.deletedBackward(now: state("a👍🏽"))
        XCTAssertFalse(codePoint.isExternal(state("a👍"), hasSelection: false))
    }

    func testBackspaceWithNothingVisibleAcceptsTheNextReport() {
        var editGuard = EmojiEditGuard(state(""))
        editGuard.deletedBackward(now: state(""))
        XCTAssertFalse(editGuard.isExternal(state("yuqoridagi qator"), hasSelection: false))
        XCTAssertTrue(editGuard.isExternal(state("boshqa"), hasSelection: false))
    }

    func testATapElsewhereIsExternal() {
        var editGuard = EmojiEditGuard(state("salom dunyo"))
        XCTAssertTrue(editGuard.isExternal(state("sal", "om dunyo"), hasSelection: false))
        XCTAssertTrue(editGuard.isExternal(state("", "salom dunyo"), hasSelection: false))
    }

    func testATapBetweenTheTextAndAPickedEmojiIsExternal() {
        var editGuard = EmojiEditGuard(state("salom"))
        editGuard.inserted("😀", now: state("salom😀"))
        XCTAssertTrue(editGuard.isExternal(state("salom", "😀"), hasSelection: false))
    }

    func testASelectionOrAClearedFieldIsExternal() {
        var editGuard = EmojiEditGuard(state("salom"))
        XCTAssertTrue(editGuard.isExternal(state("salom"), hasSelection: true))
        XCTAssertTrue(editGuard.isExternal(state(""), hasSelection: false))
    }
}
