import XCTest

/// "Delete word" counts and one-key deletion of whole emoji. iOS removes a whole
/// grapheme per `deleteBackward()`, which `String.removeLast()` mirrors, so the
/// counts have to be in `Character`s, never in code units.
final class WordDeleterTests: XCTestCase {

    /// Deletes like the text field does: `count` backspaces of one grapheme each.
    private func afterDeleteWord(_ text: String) -> String {
        var result = text
        for _ in 0..<WordDeleter.deleteCount(before: text) { result.removeLast() }
        return result
    }

    func testAWordIsDeleted() {
        XCTAssertEqual(WordDeleter.deleteCount(before: "salom dunyo"), 5)
        XCTAssertEqual(afterDeleteWord("salom dunyo"), "salom ")
    }

    func testTrailingSpaceGoesWithTheWord() {
        XCTAssertEqual(WordDeleter.deleteCount(before: "salom dunyo "), 6)
    }

    func testEmptyContextDeletesNothing() {
        XCTAssertEqual(WordDeleter.deleteCount(before: nil), 0)
        XCTAssertEqual(WordDeleter.deleteCount(before: ""), 0)
    }

    func testAFlagCountsAsOneCharacter() {
        XCTAssertEqual(WordDeleter.deleteCount(before: "salom \u{1F1FA}\u{1F1FF}"), 1)
        XCTAssertEqual(afterDeleteWord("salom \u{1F1FA}\u{1F1FF}"), "salom ")
    }

    func testAFamilyAndASkinToneAndAHeartCountAsOneCharacterEach() {
        let family = "\u{1F468}\u{200D}\u{1F469}\u{200D}\u{1F467}"
        let thumbs = "\u{1F44D}\u{1F3FD}"
        let heart = "\u{2764}\u{FE0F}"
        for emoji in [family, thumbs, heart] {
            XCTAssertEqual(emoji.count, 1, emoji)
            XCTAssertEqual(WordDeleter.deleteCount(before: "ab " + emoji), 1, emoji)
            XCTAssertEqual(afterDeleteWord("ab " + emoji), "ab ", emoji)
        }
    }

    func testAnEmojiInsideAWordIsNotCutInHalf() {
        let word = "ha\u{1F44D}\u{1F3FD}ha"
        XCTAssertEqual(WordDeleter.deleteCount(before: "x " + word), 5)
        XCTAssertEqual(afterDeleteWord("x " + word), "x ")
    }

    func testTheSafetyCapNeverSplitsAnEmoji() {
        // 80 characters, emoji on the 64 boundary: the cap is in characters.
        let long = String(repeating: "a", count: 63) + "\u{1F44D}\u{1F3FD}" + String(repeating: "b", count: 16)
        let count = WordDeleter.deleteCount(before: long)
        XCTAssertEqual(count, Metrics.Gesture.maxWordDeleteLength)
        var result = long
        for _ in 0..<count { result.removeLast() }
        XCTAssertTrue(result.allSatisfy { $0 == "a" || $0 == "\u{1F44D}\u{1F3FD}" })
    }

    // MARK: - Ported from the Android GraphemesTest

    private let uzFlag = "\u{1F1FA}\u{1F1FF}"
    private let ruFlag = "\u{1F1F7}\u{1F1FA}"

    func testAKeycapIsOneCharacter() {
        let keycap = "1\u{FE0F}\u{20E3}"
        XCTAssertEqual(keycap.count, 1)
        XCTAssertEqual(WordDeleter.deleteCount(before: "x " + keycap), 1)
        XCTAssertEqual(afterDeleteWord("x " + keycap), "x ")
    }

    func testTwoFlagsInARowAreTwoCharacters() {
        XCTAssertEqual(WordDeleter.deleteCount(before: "go " + uzFlag + ruFlag), 2)
        var text = "go " + uzFlag + ruFlag
        text.removeLast()
        XCTAssertEqual(text, "go " + uzFlag)
    }

    func testALoneRegionalIndicatorIsDeletedAlone() {
        // The second flag is still half typed: the last character is the lone letter.
        let text = uzFlag + "\u{1F1F7}"
        XCTAssertEqual(text.count, 2)
        var result = text
        result.removeLast()
        XCTAssertEqual(result, uzFlag)
    }

    func testASkinTonedFamilyIsOneCharacter() {
        let family = "\u{1F469}\u{1F3FD}\u{200D}\u{1F469}\u{1F3FD}\u{200D}\u{1F467}\u{1F3FD}\u{200D}\u{1F466}\u{1F3FD}"
        XCTAssertEqual(family.count, 1)
        XCTAssertEqual(afterDeleteWord("a " + family), "a ")
    }

    func testTheRainbowFlagIsOneCharacter() {
        let rainbow = "\u{1F3F3}\u{FE0F}\u{200D}\u{1F308}"
        XCTAssertEqual(rainbow.count, 1)
        XCTAssertEqual(afterDeleteWord("a " + rainbow), "a ")
    }

    func testASubdivisionFlagWithTagsIsOneCharacter() {
        // England: black flag + tag letters g b e n g + cancel tag.
        let england = "\u{1F3F4}\u{E0067}\u{E0062}\u{E0065}\u{E006E}\u{E0067}\u{E007F}"
        XCTAssertEqual(england.count, 1)
        XCTAssertEqual(WordDeleter.deleteCount(before: "x " + england), 1)
        XCTAssertEqual(afterDeleteWord("x " + england), "x ")
    }

    func testAJoinerBetweenArabicLettersDoesNotGlueThemTogether() {
        // beh ZWJ beh: the joiner stays with the first letter, the second is its own.
        let text = "\u{628}\u{200D}\u{628}"
        var result = text
        result.removeLast()
        XCTAssertEqual(result, "\u{628}\u{200D}")
    }

    func testPlainEmojiAndLettersOfTheAlphabetAreOneCharacter() {
        for text in ["\u{1F60A}", "\u{F6}", "\u{11F}", "\u{2BC}"] {
            XCTAssertEqual(WordDeleter.deleteCount(before: "a " + text), 1, text)
        }
    }
}
