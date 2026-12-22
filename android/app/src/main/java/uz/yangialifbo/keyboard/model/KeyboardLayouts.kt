package uz.yangialifbo.keyboard.model

import uz.yangialifbo.keyboard.suggest.SuggestionBar

/** Resolves a [LayerState] into the concrete [KeyboardLayout] to mount. */
object KeyboardLayouts {

    /**
     * @param layer the page requested by the user.
     * @param language the active language; decides the letter rows, the space label and
     *   whether the symbol pages mirror their brackets.
     * @param variant the arrangement chosen in `layout_variant`, Uzbek-new only.
     * @param fieldKind the kind of editor in focus; URL and e-mail fields get a period
     *   instead of the comma on the bottom row.
     * @param numberRowEnabled honours the `number_row_enabled` preference. Every layer
     *   follows it, so the keyboard keeps exactly the same height when the user switches
     *   between letters and symbols. On a tablet ([screen] other than phone) the preference does not
     *   apply: the large layout always has the number row, the medium one never.
     * @param screen the layout family; a tablet gets the pages of [LargeLayouts], without a toolbar.
     *   Right-to-left languages keep the phone layout for now.
     * @param suggestionsEnabled a strip for them is added on top: above a phone's toolbar, above a tablet's keys.
     * @param showGlobe a tablet layout keeps its system-keyboard globe; false swaps it for an empty gap.
     * @param micKey the voice dictation is on: a toolbar gets the microphone key on its right (the clipboard key moves
     *   left while nothing fills the middle), a layout without a toolbar (and a tablet) gets the microphone on a long press of the comma.
     * @param multiLanguage several languages are enabled (the tablet's third row then starts with the
     *   language switch instead of Caps Lock).
     */
    fun of(
        layer: LayerState,
        language: KeyboardLanguage = Languages.DEFAULT,
        variant: LayoutVariant = LayoutVariant.DEFAULT,
        numberRowEnabled: Boolean = false,
        fieldKind: FieldKind = FieldKind.TEXT,
        screen: ScreenClass = ScreenClass.PHONE,
        multiLanguage: Boolean = false,
        showGlobe: Boolean = true,
        suggestions: SuggestionBar = SuggestionBar.EMPTY,
        suggestionsEnabled: Boolean = false,
        banner: String? = null,
        micKey: Boolean = false,
    ): KeyboardLayout {
        val layout = LanguageCatalog.layoutOf(language, variant)
        // A phone's Cyrillic keyboard has no suggestions, so no empty strip over its toolbar.
        val hasStrip = (suggestionsEnabled && !(screen == ScreenClass.PHONE && language.id == "uz_cyrl")) || banner != null
        val strip = when {
            banner != null -> ToolbarBuilder.bannerStrip(banner)
            hasStrip -> ToolbarBuilder.suggestionStrip(suggestions)
            else -> null
        }
        // `qwerty_en` on a phone has nothing of its own in the toolbar: like Gboard, the suggestions share its one row.
        val merged = strip != null && banner == null && screen == ScreenClass.PHONE &&
            language.id == Languages.UZ_NEW.id && variant == LayoutVariant.QWERTY_EN
        // A phone's new-alphabet layouts with nothing for the toolbar's middle: no toolbar and no clipboard,
        // the emoji key goes to the bottom row.
        val plain = screen == ScreenClass.PHONE && language.id == Languages.UZ_NEW.id &&
            variant != LayoutVariant.QWERTY_UZ && variant != LayoutVariant.QWERTY_EN
        if (fieldKind.isPad) {
            val stripHeight = if (merged) 0f else strip?.heightFactor ?: 0f
            val toolbarHeight = if (plain) 0f else ToolbarBuilder.HEIGHT_FACTOR
            return NumberPad.of(fieldKind, language, toolbarHeight + stripHeight)
        }
        val tablet = if (language.isRtl) ScreenClass.PHONE else screen
        val spaceLabel = language.spaceLabel
        val rtl = language.isRtl
        val punctuation = CommonKeys.punctuationKey(fieldKind, language.commaLongPress, language.periodLongPress)
        if (tablet != ScreenClass.PHONE) {
            // A tablet has no toolbar, only the suggestions' strip, on every page so the height stays.
            fun KeyboardLayout.withStrip() = withToolbar(null, strip)
            val numberRow = tablet == ScreenClass.LARGE || numberRowEnabled
            if (layer == LayerState.LETTERS && language.id == "uz_cyrl") {
                return LargeLayouts.cyrillicTablet(spaceLabel, punctuation, multiLanguage, showGlobe).let {
                    if (micKey) it.copy(rows = it.rows.map(CommonKeys::withVoiceComma)) else it
                }.withStrip()
            }
            fun KeyboardLayout.withVoice() =
                if (micKey) copy(rows = rows.map(CommonKeys::withVoiceComma)) else this
            return when (layer) {
                LayerState.LETTERS -> LargeLayouts.letters(
                    layout, tablet, spaceLabel, punctuation, multiLanguage, showGlobe, numberRowEnabled,
                    uzbek = language.id == Languages.UZ_NEW.id,
                )
                LayerState.SYMBOLS1 -> SymbolLayers.page1(spaceLabel, numberRow, rtl, punctuation, tablet, showGlobe)
                LayerState.SYMBOLS2 -> SymbolLayers.page2(spaceLabel, numberRow, rtl, punctuation, tablet, showGlobe)
            }.withVoice().withStrip()
        }
        val toolbar = when {
            plain -> null
            merged -> ToolbarBuilder.withSuggestions(suggestions, micKey)
            // No bar of its own: a result (shortcut, calculation) takes the place of the letters for a moment.
            else -> {
                val result = if (strip == null) ToolbarBuilder.results(suggestions) else null
                if (result != null) ToolbarBuilder.resultRow(result, micKey) else ToolbarBuilder.build(layout, micKey)
            }
        }
        val upper = if (merged) null else strip
        val page = when (layer) {
            LayerState.LETTERS -> LetterLayoutBuilder.build(
                layout = layout,
                numberRow = numberRowEnabled,
                spaceLabel = spaceLabel,
                punctuation = punctuation,
            )
            LayerState.SYMBOLS1 -> SymbolLayers.page1(spaceLabel, numberRowEnabled, rtl, punctuation)
            LayerState.SYMBOLS2 -> SymbolLayers.page2(spaceLabel, numberRowEnabled, rtl, punctuation)
        }
        var keys = if (plain) page.copy(rows = page.rows.dropLast(1) + CommonKeys.withEmojiKey(page.rows.last())) else page
        // No toolbar, so no microphone key: holding the comma dictates (the period key keeps the marks' palette).
        if (plain && micKey) keys = keys.copy(rows = keys.rows.dropLast(1) + CommonKeys.withVoiceComma(keys.rows.last()))
        return keys.withToolbar(toolbar, upper)
    }
}
