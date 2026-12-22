import XCTest

final class EmojiDataTests: XCTestCase {

    private func realData() throws -> EmojiData {
        // <repo>/ios/YangiAlifboTests/EmojiTests.swift -> <repo>/emoji/emoji.txt
        let url = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("emoji/emoji.txt")
        return EmojiData.parse(try String(contentsOf: url, encoding: .utf8))
    }

    func testParsesCategoriesSkinsAndVersions() {
        let data = EmojiData.parse("""
        # comment
        @ faces
        1F600|1.0|
        @ people
        1F44B|0.6|1F44B 1F3FB;1F44B 1F3FC;1F44B 1F3FD;1F44B 1F3FE;1F44B 1F3FF
        @ unknown
        1F600|1.0|
        garbage
        """)
        XCTAssertEqual(data.sections.map(\.category), [.faces, .people])
        XCTAssertEqual(data.sections[0].emojis, [Emoji(text: "😀", version: 1.0, skins: [])])
        let wave = data.sections[1].emojis[0]
        XCTAssertEqual(wave.skins.count, 5)
        XCTAssertEqual(wave.skins.first, "👋🏻")
        XCTAssertEqual(wave.skins.last, "👋🏿")
    }

    func testMalformedLinesAreSkipped() {
        let data = EmojiData.parse("@ faces\nZZZ|1.0|\n1F600|abc|\n1F600\n1F601|1.0|\n")
        XCTAssertEqual(data.sections[0].emojis.map(\.text), ["😁"])
    }

    func testRealFileHasEveryCategoryInOrder() throws {
        let data = try realData()
        XCTAssertEqual(data.sections.map(\.category), Array(EmojiCategory.allCases.dropFirst()))
        XCTAssertTrue((1800...2200).contains(data.flat.count))
        for section in data.sections { XCTAssertGreaterThan(section.emojis.count, 50, "\(section.category)") }
    }

    func testRealFileSkinsAndUniqueness() throws {
        let data = try realData()
        let wave = try XCTUnwrap(data.sections.first { $0.category == .people }?.emojis.first { $0.text == "👋" })
        XCTAssertEqual(wave.skins, ["👋🏻", "👋🏼", "👋🏽", "👋🏾", "👋🏿"])
        XCTAssertTrue(data.sections.first { $0.category == .flags }!.emojis.allSatisfy { $0.skins.isEmpty })
        let texts = data.flat.map(\.text)
        XCTAssertEqual(texts.count, Set(texts).count)
    }
}

final class EmojiRecentsTests: XCTestCase {

    func testNewestFirstWithoutRepeats() {
        var r = EmojiRecents()
        r.use("😀"); r.use("😂"); r.use("😀")
        XCTAssertEqual(r.list, ["😀", "😂"])
    }

    func testKeepsAtMostThirty() {
        var r = EmojiRecents()
        for i in 0..<40 { r.use("x\(i)") }
        XCTAssertEqual(r.list.count, 30)
        XCTAssertEqual(r.list.first, "x39")
        XCTAssertEqual(r.list.last, "x10")
    }

    func testRoundTripsIncludingSequences() {
        var r = EmojiRecents()
        r.use("🏳️‍🌈"); r.use("👋🏽"); r.use("🇺🇿")
        XCTAssertEqual(EmojiRecents.decode(r.encoded), r)
        XCTAssertEqual(EmojiRecents.decode(nil).list, [])
    }
}

final class SkinChoicesTests: XCTestCase {

    func testRememberedPerEmojiNotGlobally() {
        var s = SkinChoices()
        s.choose("👋", tone: 2)
        XCTAssertEqual(s.tone(of: "👋"), 2)
        XCTAssertEqual(s.tone(of: "👍"), -1)
    }

    func testChoosingThePlainOneForgets() {
        var s = SkinChoices()
        s.choose("👋", tone: 3)
        s.choose("👋", tone: -1)
        XCTAssertEqual(s.tone(of: "👋"), -1)
        XCTAssertEqual(s.count, 0)
    }

    func testKeepsTwoHundredAndDropsLeastRecent() {
        var s = SkinChoices()
        for i in 0..<210 { s.choose("e\(i)", tone: i % 5) }
        XCTAssertEqual(s.count, 200)
        XCTAssertEqual(s.tone(of: "e0"), -1)
        XCTAssertEqual(s.tone(of: "e209"), 209 % 5)
    }

    func testRechoosingRefreshesRecency() {
        var s = SkinChoices(limit: 2)
        s.choose("a", tone: 0); s.choose("b", tone: 1); s.choose("a", tone: 4); s.choose("c", tone: 2)
        XCTAssertEqual(s.tone(of: "a"), 4)
        XCTAssertEqual(s.tone(of: "b"), -1)
    }

    func testRoundTripsAndIgnoresBadLines() {
        var s = SkinChoices()
        s.choose("👋", tone: 1); s.choose("👨‍👩‍👧", tone: 4)
        let back = SkinChoices.decode(s.encoded + "\nbroken\nx=9\ny=z")
        XCTAssertEqual(back.tone(of: "👋"), 1)
        XCTAssertEqual(back.tone(of: "👨‍👩‍👧"), 4)
        XCTAssertEqual(back.count, 2)
    }
}

final class EmojiSupportTests: XCTestCase {

    private let skins = ["a1", "a2", "a3", "a4", "a5"]
    private lazy var data = EmojiData(sections: [
        .init(category: .faces, emojis: [Emoji(text: "old", version: 1, skins: []), Emoji(text: "new", version: 15, skins: [])]),
        .init(category: .people, emojis: [Emoji(text: "a", version: 1, skins: skins),
                                          Emoji(text: "b", version: 1, skins: ["b1", "b2", "b3", "b4", "b5"])]),
        .init(category: .flags, emojis: [Emoji(text: "newflag", version: 15, skins: [])])
    ])

    private func support(_ drawn: Set<String>) -> EmojiSupport {
        EmojiSupport.compute(data) { drawn.contains($0) }
    }

    func testHidesWhatHasNoGlyphAndDropsEmptyCategories() {
        let all: Set<String> = ["old", "a", "a1", "a2", "a3", "a4", "a5", "b", "b1", "b2", "b3", "b4", "b5"]
        let filtered = support(all).filter(data)
        XCTAssertEqual(filtered.sections.map(\.category), [.faces, .people])
        XCTAssertEqual(filtered.sections[0].emojis.map(\.text), ["old"])
    }

    func testUndrawableToneKeepsTheEmojiWithoutTones() {
        let filtered = support(["old", "a", "a1", "a2", "a3", "a4", "a5", "b", "b1"]).filter(data)
        XCTAssertEqual(filtered.sections[1].emojis[0].skins, skins)
        XCTAssertEqual(filtered.sections[1].emojis[1].skins, [])
    }

    func testCacheStringRoundTripsAndBrokenOnesAreRejected() {
        let s = support(["old", "a"])
        XCTAssertEqual(EmojiSupport.decode(s.encoded), s)
        XCTAssertNil(EmojiSupport.decode(nil))
        XCTAssertNil(EmojiSupport.decode("1,2"))
        XCTAssertNil(EmojiSupport.decode("x;y"))
    }

    func testGlyphCheckKnowsDrawableAndUndrawableText() {
        XCTAssertTrue(GlyphCheck.canDraw("😀"))
        XCTAssertTrue(GlyphCheck.canDraw("🇺🇿"))
        XCTAssertTrue(GlyphCheck.canDraw("👋🏽"))
        XCTAssertTrue(GlyphCheck.canDraw("👨‍👩‍👧"))
        XCTAssertFalse(GlyphCheck.canDraw("\u{10FFFD}"))
        XCTAssertFalse(GlyphCheck.canDraw("ab"))
    }
}

final class EmojiLiftTests: XCTestCase {

    private func lift(tablet: Bool = false, strips: CGFloat, height: CGFloat) -> CGFloat {
        PanelMetrics.emojiLift(tablet: tablet, stripsHeight: strips, keyboardHeight: height)
    }

    func testAToolbarHoldsTheFieldInPortrait() {
        XCTAssertEqual(lift(strips: 52, height: 260), 0)
    }

    func testNothingAboveTheKeysGrowsByWhatTheFieldLacks() {
        XCTAssertEqual(lift(strips: 6, height: 216), 38)
    }

    func testALowKeyboardGrowsForTheGridButByOneRowAtMost() {
        XCTAssertEqual(lift(strips: 44, height: 180), 26)
        XCTAssertEqual(lift(strips: 6, height: 120), 44)
    }

    func testAnIPadKeepsItsHeight() {
        XCTAssertEqual(lift(tablet: true, strips: 0, height: 120), 0)
    }
}
