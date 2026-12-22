package uz.yangialifbo.keyboard.suggest

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uz.yangialifbo.keyboard.adaptive.WordTracker
import uz.yangialifbo.keyboard.ime.InputLogic
import uz.yangialifbo.keyboard.suggest.Suggestion.Kind
import java.lang.reflect.Proxy

/** Replacement, taking it back and picking a suggestion, played through against a fake editor. */
class SuggestionControllerTest {

    private val lexicon = TestLexicon.of(
        words = mapOf(
            "yaxşimisiz" to 4000, "yaxşi" to 5000, "men" to 8000, "ham" to 7000, "uçun" to 9000,
            "bugun" to 3000, "özbek" to 6000, "özi" to 2000, "maʼno" to 800, "choy" to 10, "çoy" to 900, "cash" to 500, "sözlaşuv" to 700,
        ),
        following = mapOf("men" to listOf("uçun", "ham"), "yaxşimisiz" to listOf("men")),
    )

    /** A keyboard in front of an editor that is a plain string, wired as the service wires it. */
    private inner class Keyboard(
        var autoCorrect: Boolean = true,
        var panel: Boolean = true,
        shortcuts: List<Abbreviation> = emptyList(),
    ) {
        var text = ""
        var after = ""
        var selected: String? = null
        val words = ArrayList<String>()
        val kept = HashSet<String>()
        private var now = 0L

        /** The net caret movement the controller reported for its own rewrites. */
        var moved = 0

        private val connection = Proxy.newProxyInstance(
            InputConnection::class.java.classLoader,
            arrayOf(InputConnection::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getTextBeforeCursor" -> text.takeLast(args[0] as Int)
                "getTextAfterCursor" -> after.take(args[0] as Int)
                "getSelectedText" -> selected
                "commitText" -> {
                    text += args[0] as CharSequence
                    true
                }
                "deleteSurroundingText" -> {
                    text = text.dropLast(args[0] as Int)
                    true
                }
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> true
                    Integer.TYPE -> 0
                    else -> null
                }
            }
        } as InputConnection

        val logic = InputLogic(
            object : InputLogic.Host {
                override val inputConnection: InputConnection = connection
                override val editorInfo: EditorInfo? = null
                override val inputType: Int = InputType.TYPE_CLASS_TEXT
                override fun onInputStateChanged() = Unit
                override fun sendKey(keyCode: Int) = Unit
            },
            clock = { now },
        )

        private val tracker = WordTracker(
            object : WordTracker.Listener {
                override fun onWord(word: String) {
                    words += word
                }

                override fun onWordUndone(word: String) {
                    words.removeAt(words.lastIndexOf(word))
                }
            },
            clock = { now },
        )

        private val user = object : UserWords by UserWords.None {
            override fun isKept(spelling: String) = spelling in kept
        }

        val controller = SuggestionController(
            tracker = tracker,
            engine = SuggestionEngine({ lexicon }, user) { typed -> shortcuts.firstOrNull { AbbreviationStore.key(it.shortcut) == AbbreviationStore.key(typed) } },
            logic = logic,
            options = { SuggestionController.Options(panel = panel, autoCorrect = autoCorrect, replacer = true) },
            ownEdit = { moved += it },
            keep = { kept += it },
            show = {},
        )

        init {
            tracker.resync("", "")
        }

        fun type(word: String) {
            for (c in word) {
                when {
                    c == ' ' -> space()
                    SuggestionController.isSeparator(c.toString()) -> controller.onSeparator(c.toString()) { key(c) }
                    else -> {
                        controller.onKey(c.toString()) { key(c) }
                        controller.touched = true
                        controller.onOtherInput()
                    }
                }
            }
        }

        private fun key(c: Char) {
            logic.commitText(c.toString())
            tracker.onText(c.toString())
            now += 1000
        }

        /** [quickly] follows the space before it closely enough to make a period. */
        fun space(quickly: Boolean = false) {
            if (quickly) now -= 900
            controller.onSeparator(" ") {
                val period = logic.commitSpace()
                tracker.onSpace()
                if (period) tracker.endSentence()
            }
            now += if (quickly) 1000 else 100
        }

        fun backspace(times: Int = 1) = repeat(times) {
            if (controller.revertOnBackspace()) return@repeat
            if (controller.onBackspace()) return@repeat
            logic.deleteBackward()
            tracker.onBackspace()
            controller.touched = true
            controller.onOtherInput()
        }

        /** The editor reports [content] as a change we did not expect (the service resyncs, as here). */
        fun reported(content: String) {
            text = content
            val before = controller.trackedWord
            tracker.resync(text, after)
            controller.onExternalChange(before)
        }

        /** The text changes without a key of ours: another field, a tap elsewhere, the app. */
        fun editorHolds(content: String) {
            text = content
            controller.drop()
            controller.onOtherInput()
        }

        val slots: List<String?> get() = controller.bar.slots.map { it?.text }
    }

    @Test
    fun theNewLettersAppearWhileTheWordIsTyped() {
        val k = Keyboard()
        k.type("s")
        assertEquals("s", k.text)
        k.type("h")
        assertEquals("ş", k.text)
        for ((typed, shown) in listOf("choy" to "çoy", "o'zi" to "özi", "g'oz" to "ğoz", "Shu" to "Şu", "SHU" to "ŞU", "Ch" to "Ç", "O'n" to "Ön", "G'" to "Ğ", "ma'no" to "maʼno")) {
            val word = Keyboard()
            word.type(typed)
            assertEquals(typed, shown, word.text)
        }
    }

    @Test
    fun aSpaceDoesNotConvertAgainAndTheWordIsLearnedAsShown() {
        val k = Keyboard()
        k.type("yaxshimisiz")
        assertEquals("yaxşimisiz", k.text)
        assertEquals("yaxshimisiz", k.controller.bar.left!!.text)
        assertEquals("yaxşimisiz", k.controller.bar.middle!!.text)
        assertTrue(k.controller.bar.emphasised)
        // `s` + `h` became `ş`: the caret is where it was after the `s`.
        assertEquals(0, k.moved)
        k.space()
        assertEquals("yaxşimisiz ", k.text)
        assertEquals("men", k.controller.bar.middle!!.text)
        assertEquals(listOf("yaxşimisiz"), k.words)
        // There is no correction to take back: backspace only deletes.
        k.backspace()
        assertEquals("yaxşimisiz", k.text)
    }

    @Test
    fun backspaceTakesOneTypedCharacterBack() {
        val k = Keyboard()
        k.type("ish")
        k.backspace()
        assertEquals("is", k.text)
        k.type("h")
        assertEquals("iş", k.text)
        k.backspace(times = 2)
        assertEquals("i", k.text)
        k.type("o'")
        k.backspace()
        assertEquals("io", k.text)
    }

    @Test
    fun theLeftSlotWritesTheTypedCharactersAndTheWordStaysAsTyped() {
        val k = Keyboard()
        k.type("sho")
        k.controller.pick(0)
        assertEquals("sho", k.text)
        assertEquals(setOf("sho"), k.kept)
        k.type("pping ch")
        assertEquals("shopping ç", k.text)
        val back = Keyboard()
        back.type("sh")
        back.controller.pick(0)
        back.backspace()
        back.type("hop ")
        assertEquals("shop ", back.text)
    }

    @Test
    fun textChangedFromOutsideIsNeverDeleted() {
        for (content in listOf("", "boshqa", "s ", "as")) {
            val k = Keyboard()
            k.type("sh")
            k.text = content
            k.type("a")
            assertEquals(content + "a", k.text)
        }
        val gone = Keyboard()
        gone.type("sh")
        gone.text = "xx"
        gone.backspace()
        assertEquals("x", gone.text)
    }

    @Test
    fun nothingIsRewrittenWhenTheCaretIsInsideAWord() {
        val k = Keyboard()
        k.text = "as"
        k.after = "lar"
        k.type("h")
        assertEquals("ash", k.text)
    }

    @Test
    fun anExistingWordOnlyChangesInItsLastCharacter() {
        val k = Keyboard()
        k.editorHolds("shahar s")
        k.type("h")
        assertEquals("shahar ş", k.text)
        val glued = Keyboard()
        glued.editorHolds("shos")
        glued.type("h")
        assertEquals("shoş", glued.text)
        glued.backspace()
        assertEquals("shos", glued.text)
    }

    @Test
    fun aWordBehindAnAddressMarkIsLeftAlone() {
        for (mark in listOf("@", "#", "www.", "/", "_", "5")) {
            val k = Keyboard()
            k.text = mark
            k.type("shu ")
            assertEquals("${mark}shu ", k.text)
        }
    }

    @Test
    fun anAtSignBehindAWordPutsTheTypedCharactersBack() {
        val k = Keyboard()
        k.type("shox@")
        assertEquals("shox@", k.text)
    }

    @Test
    fun switchedOffNothingChangesWhileTyping() {
        val k = Keyboard(autoCorrect = false)
        k.type("sh o' g' ch")
        assertEquals("sh o' g' ch", k.text)
    }

    @Test
    fun closingAWordChangesNothingMore() {
        val k = Keyboard()
        k.type("shop")
        k.controller.closeWord()
        assertEquals("şop", k.text)
    }

    @Test
    fun closingAnUntouchedWordChangesNothing() {
        val k = Keyboard()
        k.editorHolds("shop")
        k.controller.closeWord()
        assertEquals("shop", k.text)
    }

    @Test
    fun closingWithAutoCorrectOffChangesNothing() {
        val k = Keyboard(autoCorrect = false)
        k.type("shop")
        k.controller.closeWord()
        assertEquals("shop", k.text)
    }

    @Test
    fun closingAShortcutExpandsIt() {
        val k = Keyboard(shortcuts = listOf(Abbreviation("tel", "+998 90 123 45 67")))
        k.type("tel")
        k.controller.closeWord()
        assertEquals("+998 90 123 45 67", k.text)
    }

    @Test
    fun aClosingQuoteStaysAsTyped() {
        val k = Keyboard()
        k.type("ish'?")
        assertEquals("iş'?", k.text)
    }

    @Test
    fun theLexiconGivesAConvertedWordItsCapital() {
        val k = Keyboard()
        k.type("maʼno cash ")
        assertEquals("maʼno caş ", k.text)
    }

    @Test
    fun aMarkStaysAndBackspaceOnlyDeletesIt() {
        val k = Keyboard()
        k.type("yaxshimisiz,")
        k.backspace()
        assertEquals("yaxşimisiz", k.text)
    }

    @Test
    fun switchedOffNothingIsRewrittenButTheNewSpellingStaysOnOffer() {
        val k = Keyboard(autoCorrect = false)
        k.type("yaxshimisiz")
        assertFalse(k.controller.bar.emphasised)
        k.space()
        assertEquals("yaxshimisiz ", k.text)
        assertEquals("yaxşimisiz", k.controller.bar.left!!.text)
        assertEquals(Kind.CORRECTION, k.controller.bar.left!!.kind)
        k.controller.pick(0)
        assertEquals("yaxşimisiz ", k.text)
        assertEquals(listOf("yaxşimisiz"), k.words)
    }

    @Test
    fun doubleSpaceStillMakesAPeriod() {
        val k = Keyboard()
        k.type("yaxshimisiz ")
        k.space(quickly = true)
        assertEquals("yaxşimisiz. ", k.text)
    }

    @Test
    fun everyOldSpellingIsConvertedEvenAKnownWord() {
        val k = Keyboard()
        k.type("cash choy ")
        assertEquals("caş çoy ", k.text)
    }

    @Test
    fun nothingIsRewrittenOverASelection() {
        val k = Keyboard()
        k.type("s")
        k.selected = "abc"
        k.type("h")
        assertEquals("sh", k.text)
    }

    @Test
    fun aPickedCompletionReplacesTheWordAndNextWordsFollow() {
        val k = Keyboard()
        k.type("me")
        assertEquals("men", k.controller.bar.middle!!.text)
        k.controller.pick(1)
        assertEquals("men ", k.text)
        assertEquals(listOf("ham", "uçun", null), k.slots)
        k.controller.pick(1)
        assertEquals("men uçun ", k.text)
        assertEquals(listOf("men", "uçun"), k.words)
    }

    @Test
    fun tappingAnUnchangedSpellingPutsItInWithASpace() {
        val k = Keyboard()
        k.type("bu")
        k.controller.pick(k.slots.indexOf("bu").takeIf { it >= 0 } ?: 1)
        assertTrue(k.text.endsWith(" "))
    }

    @Test
    fun afterAWordAndASpaceTheNextWordsAreOffered() {
        val k = Keyboard()
        k.type("men ")
        assertEquals(listOf("ham", "uçun", null), k.slots)
    }

    @Test
    fun aLongWordDeletedToTheEndLeavesTheBarWorkingForTheNextOne() {
        val k = Keyboard()
        k.type("yaxshimisiz")
        k.backspace(times = 20)
        assertEquals("", k.text)
        k.type("me")
        assertEquals("men", k.controller.bar.middle!!.text)
    }

    @Test
    fun yaxshiAndBackspaceKeepsOfferingTheWord() {
        val k = Keyboard()
        k.type("yaxshi")
        assertEquals("yaxşi", k.controller.bar.middle!!.text)
        k.backspace()
        assertEquals("yaxsh", k.controller.bar.left!!.text)
        k.backspace(times = 5)
        assertTrue(k.controller.bar.isEmpty)
        k.type("yaxshi")
        assertEquals("yaxşi", k.controller.bar.middle!!.text)
    }

    @Test
    fun backspacingOverTheSpaceBringsTheWordsSuggestionsBack() {
        val k = Keyboard(autoCorrect = false)
        k.type("bugun me")
        k.backspace(times = 3)
        assertEquals("bugun", k.text)
        assertEquals("bugun", k.controller.bar.middle!!.text)
    }

    @Test
    fun theBarFollowsTheEditorNotWhatWasTyped() {
        val k = Keyboard()
        k.type("yax")
        k.editorHolds("men ")
        assertEquals(listOf("ham", "uçun", null), k.slots)
        k.editorHolds("bu")
        assertEquals("bugun", k.controller.bar.middle!!.text)
        k.controller.pick(1)
        assertEquals("bugun ", k.text)
        k.editorHolds("")
        assertTrue(k.controller.bar.isEmpty)
    }

    @Test
    fun everyApostropheIsPartOfTheWordAndOZOffersWords() {
        for (mark in "'ʼʻ‘’`") {
            val k = Keyboard()
            k.type("o${mark}")
            assertFalse("$mark after o", k.controller.bar.isEmpty)
            k.type("z")
            assertEquals("$mark", "öz", k.controller.bar.middle!!.text)
            assertEquals("$mark", "özbek", k.controller.bar.right!!.text)
            k.type("bek ")
            assertEquals("$mark", "özbek ", k.text)
        }
    }

    @Test
    fun anApostropheInsideAWordKeepsItsSuggestions() {
        for (mark in "'ʼ’") {
            val k = Keyboard()
            k.type("ma${mark}")
            assertTrue("$mark", "maʼno" in k.slots)
            k.type("n")
            assertTrue("$mark", "maʼno" in k.slots)
            k.backspace(times = 2)
            assertFalse("$mark", k.controller.bar.isEmpty)
        }
    }

    @Test
    fun anApostropheInFrontOfOrBehindAWordDoesNotSilenceTheBar() {
        val front = Keyboard()
        front.type("'bu")
        assertEquals("bugun", front.controller.bar.middle!!.text)

        for (mark in "'ʼ’") {
            val behind = Keyboard()
            behind.type("bugun$mark")
            assertTrue("$mark", "bugun$mark" in behind.slots)
            behind.type(" ")
            assertEquals("bugun$mark ", behind.text)
        }
    }

    @Test
    fun aWordFixedWithBackspaceIsStillConverted() {
        for ((first, deletes, rest) in listOf(Triple("so'zlashiv", 2, "uv "), Triple("so'zlaa", 1, "shuv "), Triple("so'zlashuvv", 1, " "))) {
            val k = Keyboard()
            k.type(first)
            k.backspace(times = deletes)
            k.type(rest)
            assertEquals("$first -$deletes $rest", "sözlaşuv ", k.text)
        }
    }

    @Test
    fun aWordGoesOnBeingConvertedAfterTheEditorReportedABackspaceOddly() {
        val k = Keyboard()
        k.type("so'zlashiv")
        k.backspace(times = 2)
        k.reported("sözlaşiv")
        k.reported("sözlas")
        k.type("huv ")
        assertEquals("sözlaşuv ", k.text)
    }

    @Test
    fun aWordThatWasInTheEditorIsNotConvertedByASeparator() {
        val k = Keyboard()
        k.type("bu")
        k.backspace()
        k.reported("so'zlashuv")
        k.space()
        assertEquals("so'zlashuv ", k.text)
    }

    @Test
    fun withTheBarOffAShortcutTypedNowIsOnTheBarForTheToolbar() {
        val k = Keyboard(panel = false, shortcuts = listOf(Abbreviation("salam", "Assalomu alaykum")))
        k.type("sal")
        assertTrue(k.controller.bar.isEmpty)
        k.type("am")
        assertEquals(Suggestion("Assalomu alaykum", Kind.ABBREVIATION), k.controller.bar.middle)
        k.type("x")
        assertTrue(k.controller.bar.isEmpty)
    }

    @Test
    fun withTheBarOffOrdinaryWordsAddNothingToTheBar() {
        val k = Keyboard(panel = false, shortcuts = listOf(Abbreviation("salam", "Assalomu alaykum")))
        k.type("yaxs")
        assertTrue(k.controller.bar.isEmpty)
    }

    // region calculator

    @Test
    fun anEqualsSignAfterACalculationOffersTheLineAndTheResult() {
        val k = Keyboard()
        k.type("54-34")
        assertTrue(k.controller.bar.isEmpty || k.controller.bar.middle?.kind != Kind.CALCULATOR)
        k.type("=")
        val bar = k.controller.bar
        assertEquals(Suggestion("54-34=", Kind.SOURCE), bar.left)
        assertEquals(Suggestion("54-34=20", Kind.CALCULATOR), bar.middle)
        assertEquals(Suggestion("20", Kind.CALCULATOR), bar.right)
        assertTrue(bar.emphasised)
        assertEquals("54-34=", k.text)
    }

    @Test
    fun theSameBarComesWithTheBarOffForTheToolbar() {
        val k = Keyboard(panel = false)
        k.type("2,5+1=")
        assertEquals(Suggestion("2,5+1=3,5", Kind.CALCULATOR), k.controller.bar.middle)
        assertEquals(Suggestion("3,5", Kind.CALCULATOR), k.controller.bar.right)
    }

    @Test
    fun tappingTheMiddleWritesTheLineAndTheRightWritesTheResult() {
        val middle = Keyboard()
        middle.type("Hisob: 54-34=")
        middle.controller.pick(1)
        assertEquals("Hisob: 54-34=20", middle.text)
        assertTrue(middle.controller.bar.middle?.kind != Kind.CALCULATOR)

        val right = Keyboard()
        right.type("Hisob: 54-34=")
        right.controller.pick(2)
        assertEquals("Hisob: 20", right.text)
    }

    @Test
    fun withSpacesTheLineKeepsThemAndGetsOneBeforeTheResult() {
        val k = Keyboard(panel = false)
        k.type("54 - 34 =")
        assertEquals("54 - 34 = 20", k.controller.bar.middle?.text)
        k.controller.pick(1)
        assertEquals("54 - 34 = 20", k.text)
    }

    @Test
    fun aSpaceCloseTheBarAndWritesNoResult() {
        val k = Keyboard()
        k.type("54-34= ")
        assertEquals("54-34= ", k.text)
        assertTrue(k.controller.bar.middle?.kind != Kind.CALCULATOR)
    }

    @Test
    fun theLeftSlotClosesTheBarUntilTheTextChanges() {
        val k = Keyboard()
        k.type("54-34=")
        k.controller.pick(0)
        assertEquals("54-34=", k.text)
        assertTrue(k.controller.bar.middle?.kind != Kind.CALCULATOR)
        k.controller.refresh()
        assertTrue(k.controller.bar.middle?.kind != Kind.CALCULATOR)
        // Another letter, then back to a calculation: on offer again.
        k.type("x")
        k.backspace()
        k.controller.refresh()
        assertEquals(Kind.CALCULATOR, k.controller.bar.middle?.kind)
    }

    @Test
    fun anythingThatIsNoCalculationShowsNothing() {
        for (text in listOf("5=", "5/0=", "a+b=", "5+=", "salom=", "x2+3=")) {
            val k = Keyboard()
            k.type(text)
            assertTrue("$text: ${k.controller.bar}", k.controller.bar.middle?.kind != Kind.CALCULATOR)
        }
    }

    @Test
    fun nothingIsOfferedOverASelectionOrWithTheCalculatorOff() {
        val k = Keyboard()
        k.type("5+3=")
        k.selected = "3="
        k.controller.refresh()
        assertTrue(k.controller.bar.middle?.kind != Kind.CALCULATOR)
    }

    // endregion

    private val salam = listOf(Abbreviation("salam", "Assalomu alaykum"), Abbreviation("shk", "Shahar kengashi"))

    @Test
    fun aShortcutIsReplacedBySpaceAndShownInBold() {
        val k = Keyboard(shortcuts = salam)
        k.type("salam")
        assertEquals("Assalomu alaykum", k.controller.bar.middle!!.text)
        assertEquals(Kind.ABBREVIATION, k.controller.bar.middle!!.kind)
        assertTrue(k.controller.bar.emphasised)
        k.space()
        assertEquals("Assalomu alaykum ", k.text)
    }

    @Test
    fun aShortcutWorksWithEveryOtherSwitchOff() {
        val k = Keyboard(autoCorrect = false, panel = false, shortcuts = salam)
        k.type("salam,")
        assertEquals("Assalomu alaykum,", k.text)
    }

    @Test
    fun aShortcutIsFoundByTheTypedCharactersAndTakenBackAsTyped() {
        val k = Keyboard(shortcuts = salam)
        k.type("shk")
        assertEquals("şk", k.text)
        assertEquals("Shahar kengashi", k.controller.bar.middle!!.text)
        k.space()
        assertEquals("Shahar kengashi ", k.text)
        k.backspace()
        assertEquals("shk", k.text)
        k.space()
        assertEquals("shk ", k.text)
        assertTrue(k.kept.isEmpty())
    }

    @Test
    fun aLeadingCapitalOnlyCapitalisesTheFirstLetter() {
        val k = Keyboard(shortcuts = listOf(Abbreviation("tel", "mening telefonim: IBM")))
        k.type("Tel ")
        assertEquals("Mening telefonim: IBM ", k.text)
        val all = Keyboard(shortcuts = listOf(Abbreviation("tel", "mening telefonim")))
        all.type("TEL ")
        assertEquals("Mening telefonim ", all.text)
        val plain = Keyboard(shortcuts = listOf(Abbreviation("tel", "mening telefonim")))
        plain.type("tel ")
        assertEquals("mening telefonim ", plain.text)
    }

    @Test
    fun backspaceBringsTheShortcutBackAndWritesNothingDown() {
        val k = Keyboard(shortcuts = salam)
        k.type("salam ")
        k.backspace()
        assertEquals("salam", k.text)
        assertTrue(k.kept.isEmpty())
        assertTrue(k.words.isEmpty())
        // Refused once, it stays as typed at the next space.
        k.space()
        assertEquals("salam ", k.text)
    }

    @Test
    fun aShortcutIsNotLearnedAsAWord() {
        val k = Keyboard(shortcuts = salam)
        k.type("salam ")
        assertTrue(k.words.isEmpty())
    }

    @Test
    fun withoutShortcutsNothingChanges() {
        val k = Keyboard()
        k.type("salam ")
        assertEquals("salam ", k.text)
    }
}
