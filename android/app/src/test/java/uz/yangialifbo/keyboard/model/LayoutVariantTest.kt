package uz.yangialifbo.keyboard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Per-variant guards: the rows copied from LAYOUT_SPEC.md section 2, the key counts,
 * the letter coverage and the mandatory `Ç -> c` / `V -> w` escape hatch.
 */
class LayoutVariantTest {

    /** The variants that write the new alphabet; `qwerty_en` has its own test ([QwertyEnLayoutTest]). */
    private val uzVariants = LayoutVariant.entries.filter { it != LayoutVariant.QWERTY_EN }

    /** Every letter key of the variant: the three letter rows, then the toolbar's letters. */
    private fun letterKeys(variant: LayoutVariant): List<Key> =
        UzAlphabet.lettersLayout(variant, numberRow = false).rows
            .take(LanguageLayout.ROW_COUNT)
            .flatMap { it.keys }
            .filter { it.type == KeyType.LETTER } +
            ToolbarBuilder.build(UzAlphabet.layoutFor(variant)).keys.filter { it.type == KeyType.LETTER }

    private fun labels(variant: LayoutVariant): List<String> = letterKeys(variant).map { it.label }

    private fun keyCounts(variant: LayoutVariant): List<Int> =
        UzAlphabet.lettersLayout(variant, numberRow = false).rows.map { it.keys.size }

    private fun keyFor(variant: LayoutVariant, label: String): Key =
        letterKeys(variant).first { it.label == label }

    @Test
    fun classicRowsAndCounts() {
        assertEquals(
            listOf(
                listOf("q", "ş", "e", "r", "t", "y", "u", "i", "o", "p", "ö"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ğ", UzAlphabet.TUTUQ),
                listOf("z", "x", "ç", "v", "b", "n", "m"),
            ),
            UzAlphabet.rowsOf(LayoutVariant.CLASSIC_UZ),
        )
        assertEquals(listOf(11, 11, 9, 6), keyCounts(LayoutVariant.CLASSIC_UZ))
    }

    @Test
    fun alphabetWcRowsAndCounts() {
        assertEquals(
            listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "ö", "p"),
                listOf("a", "s", "ş", "d", "f", "g", "ğ", "h", "j", "k", "l"),
                listOf("z", "x", "c", "ç", "v", "b", "n", "m", UzAlphabet.TUTUQ),
            ),
            UzAlphabet.rowsOf(LayoutVariant.ALPHABET_WC),
        )
        assertEquals(listOf(11, 11, 11, 6), keyCounts(LayoutVariant.ALPHABET_WC))
    }

    @Test
    fun qwertyWcRowsAndCounts() {
        assertEquals(
            listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "ö"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ğ", UzAlphabet.TUTUQ),
                listOf("z", "x", "c", "v", "b", "n", "m", "ş", "ç"),
            ),
            UzAlphabet.rowsOf(LayoutVariant.QWERTY_WC),
        )
        assertEquals(listOf(11, 11, 11, 6), keyCounts(LayoutVariant.QWERTY_WC))
    }

    @Test
    fun alphabetUzRowsAndCounts() {
        assertEquals(
            listOf(
                listOf("q", "e", "r", "t", "y", "u", "i", "o", "ö", "p"),
                listOf("a", "s", "ş", "d", "f", "g", "ğ", "h", "j", "k", "l"),
                listOf("z", "x", "ç", "v", "b", "n", "m", UzAlphabet.TUTUQ),
            ),
            UzAlphabet.rowsOf(LayoutVariant.ALPHABET_UZ),
        )
        assertEquals(listOf(10, 11, 10, 6), keyCounts(LayoutVariant.ALPHABET_UZ))
    }

    @Test
    fun qwertyUzRowsAndCounts() {
        assertEquals(
            listOf(
                listOf("q", "ş", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("z", "x", "ç", "v", "b", "n", "m"),
            ),
            UzAlphabet.rowsOf(LayoutVariant.QWERTY_UZ),
        )
        // Row two: 9 letters between two blanks; row three: shift, 7 letters, backspace.
        assertEquals(listOf(10, 11, 9, 6), keyCounts(LayoutVariant.QWERTY_UZ))
        assertEquals(listOf("ö", "ğ", UzAlphabet.TUTUQ), UzAlphabet.layoutFor(LayoutVariant.QWERTY_UZ).toolbarLetters)
    }

    @Test
    fun abcUzRowsAndCounts() {
        assertEquals(
            listOf(
                listOf("a", "b", "d", "e", "f", "g", "ğ", "h", "i", "j"),
                listOf("k", "l", "m", "n", "o", "ö", "p", "q", "r", "s"),
                listOf("ş", "ç", "t", "u", "v", "x", "y", "z", UzAlphabet.TUTUQ),
            ),
            UzAlphabet.rowsOf(LayoutVariant.ABC_UZ),
        )
        assertEquals(listOf(10, 10, 11, 6), keyCounts(LayoutVariant.ABC_UZ))
    }

    @Test
    fun abcWcRowsAndCounts() {
        assertEquals(
            listOf(
                listOf("a", "b", "d", "e", "f", "g", "ğ", "h", "i", "j", "k"),
                listOf("l", "m", "n", "o", "ö", "p", "q", "r", "s", "ş", "ç"),
                listOf("c", "t", "u", "v", "w", "x", "y", "z", UzAlphabet.TUTUQ),
            ),
            UzAlphabet.rowsOf(LayoutVariant.ABC_WC),
        )
        assertEquals(listOf(11, 11, 11, 6), keyCounts(LayoutVariant.ABC_WC))
    }

    @Test
    fun abcUzSpellsTheAlphabetStraightThrough() {
        val letters = labels(LayoutVariant.ABC_UZ).filter { it != UzAlphabet.TUTUQ }
        assertEquals(UzAlphabet.LETTERS, letters)
    }

    @Test
    fun abcWcIsTheAlphabetWithCAndWSlottedIn() {
        val letters = labels(LayoutVariant.ABC_WC).filter { it != UzAlphabet.TUTUQ }
        // Removing the two foreign letters leaves the official alphabet, in order.
        assertEquals(UzAlphabet.LETTERS, letters - UzAlphabet.FOREIGN_LETTERS.toSet())
        // C and W are absent from the alphabet, so they sit beside Ç and V.
        assertEquals(letters.indexOf("ç") + 1, letters.indexOf("c"))
        assertEquals(letters.indexOf("v") + 1, letters.indexOf("w"))
    }

    @Test
    fun everyVariantCoversTheWholeAlphabetExactlyOnce() {
        for (variant in uzVariants) {
            val letters = labels(variant).filter { it != UzAlphabet.TUTUQ }
            assertEquals(letters.size, letters.distinct().size)
            assertTrue(letters.containsAll(UzAlphabet.LETTERS))
        }
    }

    @Test
    fun everyVariantCarriesExactlyOneTutuqBelgisi() {
        for (variant in uzVariants) {
            assertEquals(1, labels(variant).count { it == UzAlphabet.TUTUQ })
        }
    }

    @Test
    fun wcVariantsHave30LettersAndUzOnlyVariantsHave28() {
        for (variant in uzVariants) {
            val letters = labels(variant).filter { it != UzAlphabet.TUTUQ }
            val expected = if (variant.hasWc) 30 else 28
            assertEquals("${variant.id} letter count", expected, letters.size)
            assertEquals("${variant.id} has w", variant.hasWc, letters.contains("w"))
            assertEquals("${variant.id} has c", variant.hasWc, letters.contains("c"))
        }
    }

    @Test
    fun uzOnlyVariantsExposeCAndWThroughLongPress() {
        for (variant in LayoutVariant.entries.filterNot { it.hasWc }) {
            // `c` always leads, even on `abc_uz` where Ç sits in the digit-bearing row.
            val cedilla = keyFor(variant, "ç").longPress
            assertEquals("${variant.id} ç first", "c", cedilla.first())
            assertEquals("${variant.id} ç family", listOf("c", "ć"), cedilla.take(2))
            assertEquals("${variant.id} v", "w", keyFor(variant, "v").longPress.first())
        }
    }

    @Test
    fun theEscapeHatchPushesTheDigitToTheEndRatherThanDroppingIt() {
        // In the official order Ç sits in the bottom row, so no digit competes with it.
        assertEquals(listOf("c", "ć"), keyFor(LayoutVariant.ABC_UZ, "ç").longPress)
        // Off the top row nothing competes with the escape hatch.
        assertEquals(listOf("c", "ć"), keyFor(LayoutVariant.CLASSIC_UZ, "ç").longPress)
        assertEquals(listOf("c", "ć"), keyFor(LayoutVariant.QWERTY_UZ, "ç").longPress)
        assertEquals(listOf("w"), keyFor(LayoutVariant.ABC_UZ, "v").longPress)
    }

    @Test
    fun wcVariantsDoNotDuplicateCAndW() {
        for (variant in uzVariants.filter { it.hasWc }) {
            // Only the diacritic; `c` has a key of its own here.
            assertTrue("${variant.id} ç", keyFor(variant, "ç").longPress.none { it == "c" })
            assertTrue("${variant.id} ç has ć", keyFor(variant, "ç").longPress.contains("ć"))
            assertTrue("${variant.id} v", keyFor(variant, "v").longPress.none { it == "w" })
        }
    }

    @Test
    fun diacriticLettersKeepTheirBaseLetterVariant() {
        for (variant in uzVariants) {
            assertTrue("${variant.id} ö", keyFor(variant, "ö").longPress.contains("o"))
            assertTrue("${variant.id} ğ", keyFor(variant, "ğ").longPress.contains("g"))
            assertTrue("${variant.id} ş", keyFor(variant, "ş").longPress.contains("s"))
        }
    }

    @Test
    fun theLetterCountShownInTheHostAppIncludesToolbarLetters() {
        // HomeSummaries counts LanguageLayout.letters; qwerty_uz keeps 2 of its 28 up in the toolbar.
        for (variant in uzVariants) {
            val shown = UzAlphabet.layoutFor(variant).letters.count { it != UzAlphabet.TUTUQ }
            assertEquals("${variant.id} letters", if (variant.hasWc) 30 else 28, shown)
        }
    }
}
