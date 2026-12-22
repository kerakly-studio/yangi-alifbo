package uz.yangialifbo.keyboard.suggest

import uz.yangialifbo.keyboard.adaptive.WordRules
import uz.yangialifbo.keyboard.adaptive.WordTracker
import uz.yangialifbo.keyboard.ime.InputLogic
import uz.yangialifbo.keyboard.model.Key.Companion.UZ_LOCALE
import uz.yangialifbo.keyboard.model.ShiftState

/**
 * Between the keyboard and the [SuggestionEngine]: decides what the bar shows, writes the new
 * alphabet into the word as it is typed, replaces a shortcut when a separator closes the word,
 * takes that back on the next backspace, and puts a tapped suggestion into the text. What the bar offers is read from the editor every time; the
 * [WordTracker] follows the word for learning. Edits go through [InputLogic], which first checks the editor holds what is expected.
 * Holds no Android view, so it is unit-tested against a fake editor.
 */
class SuggestionController(
    private val tracker: WordTracker,
    private val engine: SuggestionEngine,
    private val logic: InputLogic,
    private val options: () -> Options,
    /** The caret moved by this many characters through an edit of ours. */
    private val ownEdit: (Int) -> Unit,
    /** The user took the correction of this spelling back. */
    private val keep: (String) -> Unit,
    private val show: (SuggestionBar) -> Unit,
) {

    /** @param panel the bar is shown. @param autoCorrect the word is rewritten into new letters as it is typed. @param replacer a separator may replace a shortcut; independent of the other two. */
    data class Options(val panel: Boolean, val autoCorrect: Boolean, val replacer: Boolean = true, val calculator: Boolean = true)

    /** A word and its other spelling: [typed] by the user, [other] made of it, [separator] behind. */
    private data class Swap(val typed: String, val other: String, val separator: String)

    /**
     * The word being typed, kept in memory only. [raw] is what the keys said and [shown] what stands in
     * the editor for it. [head] is text of the same word that was in the editor already: it is never
     * rewritten. [verbatim] means the user asked for this word as typed.
     */
    private data class LiveWord(val head: String, val raw: String, val shown: String, val verbatim: Boolean = false) {
        val rawWord: String get() = head + raw
        val shownWord: String get() = head + shown
        val converted: Boolean get() = raw != shown
    }

    private var live: LiveWord? = null

    /** The shortcut the last separator replaced, while nothing else has happened since. */
    private var applied: Swap? = null

    /** The calculation the user closed the bar of with its left slot: hidden until the text in front of the caret changes. */
    private var dismissed: String? = null

    /** With the automatic correction off: the new spelling still on offer behind the space. */
    private var offered: Swap? = null

    /** Reads the word at the caret out of the editor's text; follows nothing between two reads. */
    private val editor = WordTracker(
        object : WordTracker.Listener {
            override fun onWord(word: String) = Unit
            override fun onWordUndone(word: String) = Unit
        },
    )

    /**
     * The word at the caret got a key of ours (a letter, an apostrophe, a backspace) since the last
     * separator and since the caret was moved elsewhere. Only such a word has its shortcut replaced
     * when it is closed without a separator, see [closeWord].
     */
    var touched = false

    /** The word the tracker follows now, as typed; null when unknown. */
    val trackedWord: String? get() = tracker.typed

    /**
     * The editor reported a change we did not expect. [before] was the tracked word then; it stays
     * ours when the word read now is still the same one, an edit or two ahead or behind.
     */
    fun onExternalChange(before: String?) {
        touched = touched && isSameWord(before, tracker.typed)
        drop()
        onOtherInput()
    }

    /**
     * The word being typed is no longer ours to rewrite: the caret or the field changed, or the text
     * did by some other way than a letter or a backspace.
     */
    fun drop() {
        live = null
    }

    /**
     * A key that is no separator: [type] writes [text] as usual. When the new letters ask for another
     * spelling of the word, that spelling is written instead and [type] is not called.
     */
    fun onKey(text: String, type: () -> Unit) {
        if (!options().autoCorrect) {
            drop()
            type()
            return
        }
        if (!isWordText(text)) {
            // An at sign, a slash or an underscore makes the word part of an address: as typed.
            if (text.length == 1 && text[0] in ADDRESS_JOINERS) restoreRaw()
            drop()
            type()
            return
        }
        val word = live
        // The editor no longer holds what we wrote: nothing in it is touched.
        if (word != null && !logic.isWholeWord(word.shownWord)) {
            drop()
            type()
            return
        }
        val current = word ?: adopt(text)
        if (current == null) {
            type()
            return
        }
        val raw = current.raw + text
        val shown = spell(current.head, raw, current.verbatim)
        if (shown == current.shown + text) {
            type()
        } else {
            logic.batch { rewrite(current, shown) }
            logic.dropShift()
        }
        live = current.copy(raw = raw, shown = shown).takeIf { it.shownWord.length <= WordTracker.MAX_TRACKED }
    }

    /**
     * Backspace inside the word being typed takes one typed character back and spells the rest again.
     * False when a plain deletion does the same, and backspace then deletes as usual.
     */
    fun onBackspace(): Boolean {
        val word = live ?: return false
        if (!options().autoCorrect || !logic.isWholeWord(word.shownWord)) {
            drop()
            return false
        }
        val raw = word.raw.dropLast(1)
        val shown = spell(word.head, raw, word.verbatim)
        live = word.copy(raw = raw, shown = shown).takeIf { raw.isNotEmpty() }
        if (word.shown.isNotEmpty() && shown == word.shown.dropLast(1)) return false
        logic.batch { rewrite(word, shown) }
        logic.refreshAutoCapitalize()
        refresh()
        return true
    }

    /**
     * A word starts at the caret, or one that stands there already goes on. Of the latter only the last
     * character may still change (`s` + `h`); what is in front of it is left as it is.
     */
    private fun adopt(text: String): LiveWord? {
        readEditor()
        val found = editor.typed ?: return null
        if (!logic.isWholeWord(found)) return null
        // An apostrophe that starts a word is a quote.
        if (found.isEmpty() && WordRules.isApostrophe(text[0].code)) return null
        val tail = found.takeLast(1)
        return LiveWord(found.dropLast(1), tail, tail)
    }

    private fun spell(head: String, raw: String, verbatim: Boolean): String = when {
        verbatim -> raw
        // The capital the lexicon gives belongs to a whole word, not to its tail.
        head.isEmpty() -> engine.live(raw)
        else -> UzTransliterator.convert(raw)
    }

    /** Writes [shown] where [word] shows its spelling now; the caller has checked the editor. */
    private fun rewrite(word: LiveWord, shown: String) {
        val same = word.shown.commonPrefixWith(shown).length
        logic.replaceBeforeCursor(word.shown.length - same, shown.substring(same))
        tracker.replace(word.head + shown)
        ownEdit(shown.length - word.shown.length)
    }

    /** Puts the typed characters back and leaves the word alone from now on. */
    private fun restoreRaw() {
        val word = live ?: return
        if (!word.converted || !logic.isWholeWord(word.shownWord)) return
        logic.batch { rewrite(word, word.raw) }
        live = word.copy(shown = word.raw, verbatim = true)
    }

    /** A correction just taken back: the separator that comes right after keeps this spelling, once. */
    private var skipOnce: String? = null

    /** What is on the bar now. */
    var bar: SuggestionBar = SuggestionBar.EMPTY
        private set

    /** A separator is typed: [type] does that. A shortcut in front of it is replaced first. */
    fun onSeparator(separator: String, type: () -> Unit) {
        applied = null
        offered = null
        val options = options()
        touched = false
        // The word is read from the editor itself: however it got there (backspace, a jump, the
        // editor), its end is what counts.
        readEditor()
        var typed = editor.typed.takeIf { !it.isNullOrEmpty() }
        if (typed != null && typed == skipOnce) typed = null
        skipOnce = null
        // A shortcut is looked up by the keys that were pressed (`shk`), then by what they show.
        val pressed = live?.takeIf { it.shownWord == typed }?.rawWord ?: typed
        drop()
        val shortcut = if (options.replacer && typed != null && pressed != null) {
            shortcutFor(pressed) ?: shortcutFor(typed)
        } else {
            null
        }
        logic.batch {
            var replaced = false
            if (shortcut != null && typed != null && logic.isWholeWord(typed)) {
                logic.replaceBeforeCursor(typed.length, shortcut)
                // A shortcut's text is no word the user typed: nothing of it is learned.
                tracker.invalidate()
                ownEdit(shortcut.length - typed.length)
                replaced = true
            }
            type()
            if (replaced && typed != null && pressed != null && shortcut != null) {
                applied = Swap(pressed, shortcut, separator)
            } else if (typed != null && shortcut == null && !options.autoCorrect && separator == SPACE) {
                engine.correction(typed)?.let { offered = Swap(typed, it, separator) }
            }
        }
        refresh()
    }

    private fun shortcutFor(word: String): String? =
        engine.resolve(word, alphabet = false)?.takeIf { it.kind == Suggestion.Kind.ABBREVIATION }?.insert

    /**
     * The word is closed without a separator: the keyboard hides, the field loses focus, or Enter.
     * Only a word the user typed ([touched]) is replaced, so opening and closing a field with old
     * text changes nothing.
     */
    fun closeWord() {
        if (!touched) return
        onSeparator("") { }
    }

    /** Something was typed, deleted or changed: what could be taken back no longer can. */
    fun onOtherInput() {
        applied = null
        offered = null
        skipOnce = null
        refresh()
    }

    /**
     * Backspace right after a shortcut was replaced: the typed spelling comes back. Behind a space the
     * space goes too, so the word is open again; a punctuation mark stays. False when there is
     * nothing to take back, and backspace then deletes as usual.
     */
    fun revertOnBackspace(): Boolean {
        val swap = applied ?: return false
        applied = null
        if (!logic.endsWith(swap.other + swap.separator)) return false
        val behind = if (swap.separator == SPACE) "" else swap.separator
        takeBack(swap, behind)
        refresh()
        return true
    }

    /** A tap on slot [slot] of the bar. */
    fun pick(slot: Int) {
        val suggestion = bar.slots.getOrNull(slot) ?: return
        if (suggestion.kind == Suggestion.Kind.CALCULATOR || suggestion.kind == Suggestion.Kind.SOURCE) {
            pickCalculation(slot)
            refresh()
            return
        }
        val word = live
        // The left slot of a converted word: the keys as pressed, and the word stays open.
        if (suggestion.kind == Suggestion.Kind.TYPED && word != null && word.converted) {
            keep(Lexicon.key(word.rawWord))
            restoreRaw()
            refresh()
            return
        }
        drop()
        val swap = applied
        val offer = offered
        applied = null
        offered = null
        touched = false
        when {
            suggestion.kind == Suggestion.Kind.REVERT && swap != null -> {
                if (logic.endsWith(swap.other + swap.separator)) takeBack(swap, swap.separator)
            }
            suggestion.kind == Suggestion.Kind.CORRECTION && offer != null -> {
                if (logic.endsWith(offer.typed + offer.separator)) {
                    logic.replaceBeforeCursor(offer.typed.length + offer.separator.length, offer.other + offer.separator)
                    tracker.revert(offer.other)
                    feed(offer.separator)
                    ownEdit(offer.other.length - offer.typed.length)
                    logic.refreshAutoCapitalize()
                }
            }
            else -> insert(suggestion)
        }
        refresh()
    }

    /** Puts the original spelling of [swap] back, followed by [behind], and remembers the refusal. */
    private fun takeBack(swap: Swap, behind: String) {
        // Taking a shortcut back says nothing about the spelling of a word: it is not remembered.
        logic.replaceBeforeCursor(swap.other.length + swap.separator.length, swap.typed + behind)
        // The word is open again, and as typed: more letters must not convert it.
        live = if (behind.isEmpty()) LiveWord("", swap.typed, swap.typed, verbatim = true) else null
        // The next separator straight after leaves this spelling as it is; any other key forgets that.
        skipOnce = swap.typed
        tracker.invalidate()
        feed(behind)
        ownEdit(swap.typed.length + behind.length - swap.other.length - swap.separator.length)
        logic.refreshAutoCapitalize()
    }

    /** A completion or a next word: it replaces the current word, and a space follows. */
    private fun insert(suggestion: Suggestion) {
        val around = readEditor() ?: return
        val current = editor.typed ?: return
        if (current.isNotEmpty() && !logic.isWholeWord(current)) return
        // The tracker lost the word (a jump, a long deletion): it picks it up from the editor too.
        if (tracker.typed != current) tracker.resync(around.first, around.second)
        // Tapping the spelling as typed says: this is what I mean.
        if (suggestion.kind == Suggestion.Kind.TYPED && engine.resolve(current)?.kind == Suggestion.Kind.CORRECTION) keep(Lexicon.key(current))
        logic.replaceBeforeCursor(current.length, suggestion.text + SPACE)
        tracker.replace(suggestion.text)
        tracker.onSpace()
        ownEdit(suggestion.text.length + SPACE.length - current.length)
        logic.consumeShift()
    }

    /** Reads [editor] again; the text it was read from, or null when there is none to read. */
    private fun readEditor(): Pair<CharSequence, CharSequence>? {
        val around = logic.aroundCaret(WordTracker.MAX_TRACKED + 1)
        if (around == null) editor.invalidate() else editor.resync(around.first, around.second)
        return around
    }

    private fun feed(text: String) {
        if (text == SPACE) tracker.onSpace() else if (text.isNotEmpty()) tracker.onText(text)
    }

    /** Computes the bar again and shows it. */
    fun refresh() {
        bar = compute()
        show(bar)
    }

    private fun compute(): SuggestionBar {
        val options = options()
        if (!options.panel) return shortcutOnly(options)
        readEditor()
        val typed = editor.typed
        applied?.let { swap ->
            val next = if (typed == "") following() else emptyList()
            return SuggestionBar(Suggestion(swap.typed, Suggestion.Kind.REVERT), next.getOrNull(0), next.getOrNull(1))
        }
        calculatorBar()?.let { return it }
        if (typed == null) return SuggestionBar.EMPTY
        if (typed.isNotEmpty()) {
            val word = live?.takeIf { it.shownWord == typed && it.converted && options.autoCorrect }
                ?: return engine.forTyped(typed, autoCorrect = false)
            val bar = engine.forTyped(word.rawWord, autoCorrect = true)
            if (!bar.isEmpty) return bar
            return SuggestionBar(
                left = Suggestion(word.rawWord, Suggestion.Kind.TYPED),
                middle = Suggestion(word.shownWord, Suggestion.Kind.CORRECTION),
                emphasised = true,
            )
        }
        offered?.let { swap ->
            val next = following()
            return SuggestionBar(Suggestion(swap.other, Suggestion.Kind.CORRECTION), next.getOrNull(0), next.getOrNull(1))
        }
        return SuggestionBar.ofRanked(following())
    }

    /**
     * With the bar off: only a shortcut that is typed now is shown, and only where the toolbar has room for
     * it (the layout decides; see ToolbarBuilder.results). Nothing is read from the editor when there is none.
     */
    private fun shortcutOnly(options: Options): SuggestionBar {
        if (applied != null) return SuggestionBar.EMPTY
        calculatorBar()?.let { return it }
        if (!options.replacer) return SuggestionBar.EMPTY
        readEditor()
        val typed = editor.typed?.takeIf { it.isNotEmpty() } ?: return SuggestionBar.EMPTY
        val pressed = live?.takeIf { it.shownWord == typed }?.rawWord ?: typed
        return engine.shortcutBar(pressed) ?: SuggestionBar.EMPTY
    }

    /** A calculation that ends in `=` in front of the caret and is not dismissed: `54-34=`, `54-34=20`, `20`. */
    private fun calculation(): Resolution? {
        if (!options().calculator) {
            dismissed = null
            return null
        }
        val around = logic.aroundCaret(CALCULATION_WINDOW)
        val found = around?.takeIf { it.second.firstOrNull()?.isLetterOrDigit() != true }
            ?.let { engine.offer(it.first.toString()) }
        if (found == null) {
            dismissed = null
            return null
        }
        return found.takeUnless { it.source == dismissed }
    }

    private fun calculatorBar(): SuggestionBar? {
        val found = calculation() ?: return null
        return SuggestionBar(
            left = Suggestion(found.source.orEmpty(), Suggestion.Kind.SOURCE),
            middle = Suggestion(found.display, Suggestion.Kind.CALCULATOR),
            right = found.alternative?.let { Suggestion(it, Suggestion.Kind.CALCULATOR) },
            emphasised = true,
        )
    }

    /** A tap on the calculation's bar: the left slot only closes it, the others write the text in. */
    private fun pickCalculation(slot: Int) {
        val found = calculation() ?: return
        val text = when (slot) {
            1 -> found.insert
            2 -> found.alternative
            else -> null
        }
        if (text == null) {
            dismissed = found.source
            return
        }
        logic.replaceBeforeCursor(found.replaces, text)
        tracker.invalidate()
        ownEdit(text.length - found.replaces)
        logic.refreshAutoCapitalize()
    }

    /** The next words, in the case the keyboard is in. */
    private fun following(): List<Suggestion> {
        val previous = editor.previous ?: return emptyList()
        return engine.nextWords(previous).map {
            val word = when (logic.shiftState) {
                ShiftState.CAPS_LOCKED -> it.uppercase(UZ_LOCALE)
                ShiftState.SHIFTED -> SuggestionEngine.capitalised(it)
                ShiftState.OFF -> it
            }
            Suggestion(word, Suggestion.Kind.WORD)
        }
    }

    companion object {
        private const val SPACE = " "

        /** How far in front of the caret a calculation is looked for. */
        private const val CALCULATION_WINDOW = 80

        /** Typed right behind a word, these make it part of an address. */
        private const val ADDRESS_JOINERS = "@/\\_"

        /** One letter or apostrophe: what a word is typed with. */
        private fun isWordText(text: String): Boolean =
            text.length == 1 && (text[0].isLetter() || WordRules.isApostrophe(text[0].code))

        /** The marks that close a word like a space does. */
        private const val SEPARATORS = ".,!?:;)]}\"»”…"

        /** True when typing [text] ends the word in front of it. */
        fun isSeparator(text: String): Boolean = text.length == 1 && text[0] in SEPARATORS

        /** True when [after] is still the word that was being edited as [before]. */
        fun isSameWord(before: String?, after: String?): Boolean {
            if (before.isNullOrEmpty() || after.isNullOrEmpty()) return false
            return before.startsWith(after) || after.startsWith(before)
        }
    }
}
