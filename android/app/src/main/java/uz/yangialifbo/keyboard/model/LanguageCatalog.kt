package uz.yangialifbo.keyboard.model

/**
 * Resolves a [KeyboardLanguage] to the rows it types. Only `uz_new` needs the variant;
 * every other language carries its own layout in the catalogue.
 */
object LanguageCatalog {

    fun layoutOf(
        language: KeyboardLanguage,
        variant: LayoutVariant = LayoutVariant.DEFAULT,
    ): LanguageLayout = language.layout ?: UzAlphabet.layoutFor(variant)
}
