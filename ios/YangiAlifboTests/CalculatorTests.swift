import XCTest

/// The arithmetic behind `=`: parsing, formatting and what the resolver replaces (the cases of `CalculatorTest.kt`).
final class CalculatorTests: XCTestCase {

    private func calc(_ text: String) -> String? { Calculator.evaluate(text) }

    func testTheFourOperationsAndTheirOrder() {
        XCTAssertEqual(calc("54-34"), "20")
        XCTAssertEqual(calc("2+3*4"), "14")
        XCTAssertEqual(calc("(2+3)*4"), "20")
        XCTAssertEqual(calc("5/2"), "2.5")
        XCTAssertEqual(calc("10-2-1"), "7")
        XCTAssertEqual(calc("16/4/2"), "2")
        XCTAssertEqual(calc("2×3×2"), "12")
        XCTAssertEqual(calc("6÷2"), "3")
        XCTAssertEqual(calc("8−3"), "5")
    }

    func testSignsAndNesting() {
        XCTAssertEqual(calc("2-3"), "-1")
        XCTAssertEqual(calc("-2+3"), "1")
        XCTAssertEqual(calc("3--2"), "5")
        XCTAssertEqual(calc("2*-4"), "-8")
        XCTAssertEqual(calc("((1+2))*(3+4)"), "21")
    }

    func testPercentAfterAPlusOrMinusIsAPercentOfTheLeftSide() {
        XCTAssertEqual(calc("100+10%"), "110")
        XCTAssertEqual(calc("100-10%"), "90")
        XCTAssertEqual(calc("100+10%+10%"), "121")
        XCTAssertEqual(calc("50+10%*2+50"), "100.2")
    }

    func testPercentAfterAProductOrQuotientOrAloneIsAHundredth() {
        XCTAssertEqual(calc("200*10%"), "20")
        XCTAssertEqual(calc("100/10%"), "1000")
        XCTAssertEqual(calc("50%"), "0.5")
        XCTAssertEqual(calc("10%-3"), "-2.9")
        XCTAssertEqual(calc("50%*10%"), "0.05")
    }

    func testPercentBetweenTwoOperandsIsNotACalculation() {
        for text in ["10%3", "10%(3)", "5%0"] { XCTAssertNil(calc(text), text) }
    }

    func testPointAndCommaBothMeanADecimal() {
        XCTAssertEqual(calc("2.5+1"), "3.5")
        XCTAssertEqual(calc("2,5+1"), "3,5")
        XCTAssertEqual(calc("1/2,0"), "0,5")
        XCTAssertEqual(calc(".25+.25"), "0.5")
    }

    func testSpacesAroundNumbersAndSignsAreFine() {
        XCTAssertEqual(calc("54 - 34"), "20")
        XCTAssertEqual(calc(" ( 2 + 3 ) * 4 "), "20")
        XCTAssertNil(calc("5 5+1"))
    }

    func testAnExpressionNeedsAnOperator() {
        for text in ["5", "-5", "(5)", ""] { XCTAssertNil(calc(text), text) }
    }

    func testBadInputGivesNothing() {
        for text in ["5/0", "5%0", "5+", "*5", "(5+3", "5+3)", "5++", "5**3", "1.2.3+1", "5.+1", "2(3)", "2+a"] {
            XCTAssertNil(calc(text), text)
        }
    }

    func testTooLargeNumbersGiveNothing() {
        XCTAssertNil(calc("999999999*999999999"))
        XCTAssertNil(calc("1000000000000000+1"))
        XCTAssertEqual(calc("999999999999998+1"), "999999999999999")
    }

    func testResultsAreShortAndRounded() {
        XCTAssertEqual(calc("0.1+0.2"), "0.3")
        XCTAssertEqual(calc("1/3"), "0.3333333333")
        XCTAssertEqual(calc("2/3"), "0.6666666667")
        XCTAssertEqual(calc("1.5+1.5"), "3")
        XCTAssertEqual(calc("5-5"), "0")
        XCTAssertEqual(calc("123456*123456"), "15241383936")
        XCTAssertEqual(calc("1234.5678910001+0"), "1234.567891")
        XCTAssertEqual(calc("1/10000000000"), "0.0000000001")
    }

    func testACommaInTheInputKeepsTheCommaInTheResult() {
        XCTAssertEqual(calc("0,1+0,2"), "0,3")
        XCTAssertEqual(calc("2,5*2"), "5")
        XCTAssertEqual(calc("0.1+0.2"), "0.3")
    }

    func testOnlyATextEndingInEqualsIsLookedAt() {
        for text in ["54-34", "54-34=20", "54-34= ", "=", "5="] { XCTAssertNil(Calculator.resolve(text), text) }
    }

    func testTheExpressionIsAsWrittenWithTheEquals() {
        XCTAssertEqual(Calculator.resolve("54-34="), .init(expression: "54-34=", result: "20"))
        XCTAssertEqual(Calculator.resolve("54 - 34 ="), .init(expression: "54 - 34 =", result: "20"))
        XCTAssertEqual(Calculator.resolve("2,5+1="), .init(expression: "2,5+1=", result: "3,5"))
        XCTAssertEqual(Calculator.resolve("(2+3)×4="), .init(expression: "(2+3)×4=", result: "20"))
    }

    func testTheSentenceInFrontIsLeftOut() {
        XCTAssertEqual(Calculator.resolve("Hisob: 5+3="), .init(expression: "5+3=", result: "8"))
        XCTAssertEqual(Calculator.resolve("Salom. 5+3="), .init(expression: "5+3=", result: "8"))
        XCTAssertEqual(Calculator.resolve("narx 12 so'm\n5+3="), .init(expression: "5+3=", result: "8"))
        XCTAssertEqual(Calculator.resolve("jami 5 + 3 ="), .init(expression: "5 + 3 =", result: "8"))
    }

    func testALetterRightInFrontMakesItAName() {
        XCTAssertNil(Calculator.resolve("x2+3="))
        XCTAssertNotNil(Calculator.resolve("x 2+3="))
    }

    func testTheResolverAnswersWithTheLineTheResultAndTheLengthToReplace() {
        let found = CalculatorResolver().resolve(TextContext(word: "", before: "Hisob: 54-34="))
        XCTAssertEqual(found?.display, "54-34=20")
        XCTAssertEqual(found?.insert, "54-34=20")
        XCTAssertEqual(found?.alternative, "20")
        XCTAssertEqual(found?.source, "54-34=")
        XCTAssertEqual(found?.replaces, 6)
        XCTAssertEqual(found?.kind, .calculator)
    }

    func testWithSpacesTheResultStandsApartFromTheEquals() {
        let found = CalculatorResolver().resolve(TextContext(word: "", before: "54 - 34 ="))
        XCTAssertEqual(found?.insert, "54 - 34 = 20")
        XCTAssertEqual(found?.replaces, 9)
        XCTAssertEqual(found?.alternative, "20")
    }

    func testTheResolverNeverActsOnItsOwn() {
        XCTAssertFalse(CalculatorResolver().auto)
        let engine = SuggestionEngine(lexicon: { nil })
        XCTAssertNil(engine.resolve("54-34="))
        XCTAssertNotNil(engine.offer("54-34="))
        XCTAssertNil(engine.offer("54-34"))
    }
}
