import XCTest

final class UzTransliteratorTests: XCTestCase {

    private func check(_ typed: String, _ expected: String, line: UInt = #line) {
        XCTAssertEqual(UzTransliterator.convert(typed), expected, typed, line: line)
    }

    func testTheOldSpellingsBecomeTheNewLetters() {
        check("yaxshimisiz", "yaxşimisiz")
        check("choy", "çoy")
        check("o'zbek", "özbek")
        check("O'zbekiston", "Özbekiston")
        check("g'isht", "ğişt")
        check("ma'no", "maʼno")
        check("Shahar", "Şahar")
    }

    func testEveryApostropheTheKeyboardsTypeCounts() {
        for a in ["'", "’", "‘", "ʻ", "ʼ", "`", "´"] {
            check("o\(a)zbek", "özbek")
            check("G\(a)ofur", "Ğofur")
            check("ma\(a)no", "maʼno")
        }
    }

    func testCapitalsFollowTheFirstLetterOfThePair() {
        check("SHAHAR", "ŞAHAR")
        check("CHOY", "ÇOY")
        check("O'ZBEK", "ÖZBEK")
        check("shAhar", "şAhar")
    }

    func testTheRestStays() {
        check("salom", "salom")
        check("tong", "tong")
        check("bog'", "boğ")
        check("'salom", "'salom") // a quote in front of a word
        check("s", "s")
        check("", "")
    }
}
