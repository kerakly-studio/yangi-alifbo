package uz.yangialifbo.keyboard.suggest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** The arithmetic behind `=`: parsing, formatting and what the resolver replaces. */
class CalculatorTest {

    private fun calc(text: String) = Calculator.evaluate(text)

    @Test
    fun theFourOperationsAndTheirOrder() {
        assertEquals("20", calc("54-34"))
        assertEquals("14", calc("2+3*4"))
        assertEquals("20", calc("(2+3)*4"))
        assertEquals("2.5", calc("5/2"))
        assertEquals("7", calc("10-2-1"))
        assertEquals("2", calc("16/4/2"))
        assertEquals("12", calc("2×3×2"))
        assertEquals("3", calc("6÷2"))
        assertEquals("5", calc("8−3"))
    }

    @Test
    fun signsAndNesting() {
        assertEquals("-1", calc("2-3"))
        assertEquals("1", calc("-2+3"))
        assertEquals("5", calc("3--2"))
        assertEquals("-8", calc("2*-4"))
        assertEquals("21", calc("((1+2))*(3+4)"))
    }

    @Test
    fun percentAfterAPlusOrMinusIsAPercentOfTheLeftSide() {
        assertEquals("110", calc("100+10%"))
        assertEquals("90", calc("100-10%"))
        assertEquals("121", calc("100+10%+10%"))
        assertEquals("100.2", calc("50+10%*2+50"))
    }

    @Test
    fun percentAfterAProductOrQuotientOrAloneIsAHundredth() {
        assertEquals("20", calc("200*10%"))
        assertEquals("1000", calc("100/10%"))
        assertEquals("0.5", calc("50%"))
        assertEquals("-2.9", calc("10%-3"))
        assertEquals("0.05", calc("50%*10%"))
    }

    @Test
    fun percentBetweenTwoOperandsIsNotACalculation() {
        assertNull(calc("10%3"))
        assertNull(calc("10%(3)"))
        assertNull(calc("5%0"))
    }

    @Test
    fun pointAndCommaBothMeanADecimal() {
        assertEquals("3.5", calc("2.5+1"))
        assertEquals("3,5", calc("2,5+1"))
        assertEquals("0,5", calc("1/2,0"))
        assertEquals("0.5", calc(".25+.25"))
    }

    @Test
    fun spacesAroundNumbersAndSignsAreFine() {
        assertEquals("20", calc("54 - 34"))
        assertEquals("20", calc(" ( 2 + 3 ) * 4 "))
        assertNull(calc("5 5+1"))
    }

    @Test
    fun anExpressionNeedsAnOperator() {
        assertNull(calc("5"))
        assertNull(calc("-5"))
        assertNull(calc("(5)"))
        assertNull(calc(""))
    }

    @Test
    fun badInputGivesNothing() {
        assertNull(calc("5/0"))
        assertNull(calc("5%0"))
        assertNull(calc("5+"))
        assertNull(calc("*5"))
        assertNull(calc("(5+3"))
        assertNull(calc("5+3)"))
        assertNull(calc("5++"))
        assertNull(calc("5**3"))
        assertNull(calc("1.2.3+1"))
        assertNull(calc("5.+1"))
        assertNull(calc("2(3)"))
        assertNull(calc("2+a"))
    }

    @Test
    fun tooLargeNumbersGiveNothing() {
        assertNull(calc("999999999*999999999"))
        assertNull(calc("1000000000000000+1"))
        assertEquals("999999999999999", calc("999999999999998+1"))
    }

    @Test
    fun resultsAreShortAndRounded() {
        assertEquals("0.3", calc("0.1+0.2"))
        assertEquals("0.3333333333", calc("1/3"))
        assertEquals("0.6666666667", calc("2/3"))
        assertEquals("3", calc("1.5+1.5"))
        assertEquals("0", calc("5-5"))
        assertEquals("15241383936", calc("123456*123456"))
        assertEquals("1234.567891", calc("1234.5678910001+0"))
        assertEquals("0.0000000001", calc("1/10000000000"))
    }

    @Test
    fun aCommaInTheInputKeepsTheCommaInTheResult() {
        assertEquals("0,3", calc("0,1+0,2"))
        assertEquals("5", calc("2,5*2"))
        assertEquals("0.3", calc("0.1+0.2"))
    }

    // region resolve: the expression in front of the caret

    private fun expression(before: String) = Calculator.resolve(before)

    @Test
    fun onlyATextEndingInEqualsIsLookedAt() {
        assertNull(expression("54-34"))
        assertNull(expression("54-34=20"))
        assertNull(expression("54-34= "))
        assertNull(expression("="))
        assertNull(expression("5="))
    }

    @Test
    fun theExpressionIsAsWrittenWithTheEquals() {
        assertEquals(Calculator.Outcome("54-34=", "20"), expression("54-34="))
        assertEquals(Calculator.Outcome("54 - 34 =", "20"), expression("54 - 34 ="))
        assertEquals(Calculator.Outcome("2,5+1=", "3,5"), expression("2,5+1="))
        assertEquals(Calculator.Outcome("(2+3)×4=", "20"), expression("(2+3)×4="))
    }

    @Test
    fun theSentenceInFrontIsLeftOut() {
        assertEquals(Calculator.Outcome("5+3=", "8"), expression("Hisob: 5+3="))
        assertEquals(Calculator.Outcome("5+3=", "8"), expression("Salom. 5+3="))
        assertEquals(Calculator.Outcome("5+3=", "8"), expression("narx 12 so'm\n5+3="))
        assertEquals(Calculator.Outcome("5 + 3 =", "8"), expression("jami 5 + 3 ="))
    }

    @Test
    fun aLetterRightInFrontMakesItAName() {
        assertNull(expression("x2+3="))
        assertNotNull(expression("x 2+3="))
    }

    @Test
    fun anExpressionTooLongIsCutAtItsWindow() {
        val long = "1+".repeat(40) + "1="
        assertNull(expression(long).takeIf { it?.expression?.length ?: 0 > 70 })
    }

    @Test
    fun theResolverAnswersWithTheLineTheResultAndTheLengthToReplace() {
        val resolver = CalculatorResolver()
        val found = resolver.resolve(TextContext("", "Hisob: 54-34="))!!
        assertEquals("54-34=20", found.display)
        assertEquals("54-34=20", found.insert)
        assertEquals("20", found.alternative)
        assertEquals("54-34=", found.source)
        assertEquals(6, found.replaces)
        assertEquals(Suggestion.Kind.CALCULATOR, found.kind)
    }

    @Test
    fun withSpacesTheResultStandsApartFromTheEquals() {
        val found = CalculatorResolver().resolve(TextContext("", "54 - 34 ="))!!
        assertEquals("54 - 34 = 20", found.insert)
        assertEquals(9, found.replaces)
        assertEquals("20", found.alternative)
    }

    @Test
    fun theResolverNeverActsOnItsOwn() {
        assertEquals(false, CalculatorResolver().auto)
        val engine = SuggestionEngine({ null })
        assertNull(engine.resolve("54-34="))
        assertNotNull(engine.offer("54-34="))
        assertNull(engine.offer("54-34"))
    }
}
