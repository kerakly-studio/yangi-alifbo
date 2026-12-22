package uz.yangialifbo.keyboard.model

import uz.yangialifbo.keyboard.R
import uz.yangialifbo.keyboard.model.languages.CyrillicLanguages
import uz.yangialifbo.keyboard.model.languages.LatinLanguages
import uz.yangialifbo.keyboard.model.languages.OtherScriptLanguages
import uz.yangialifbo.keyboard.model.languages.RtlLanguages

/**
 * The language catalogue: the one list the whole app reads. A new language is a row in
 * one of the script files — nothing here or in the keyboard needs editing.
 */
object Languages {

    /** The new Uzbek alphabet, whose rows come from the seven [LayoutVariant]s. */
    val UZ_NEW = KeyboardLanguage(
        id = "uz_new",
        nativeName = "Oʻzbekcha",
        titleRes = R.string.language_uz_new,
        spaceLabel = "UZ",
        script = Script.LATIN,
        hasVariants = true,
    )

    /** Every language the keyboard can mount, the default first. */
    val ALL: List<KeyboardLanguage> =
        listOf(UZ_NEW) + LatinLanguages.ALL + CyrillicLanguages.ALL +
            RtlLanguages.ALL + OtherScriptLanguages.ALL

    /** The language a fresh install starts with. */
    val DEFAULT: KeyboardLanguage = UZ_NEW

    /**
     * The languages a fresh install enables: both Uzbek scripts at once, so the globe
     * key already has somewhere useful to go before the user visits settings.
     */
    val DEFAULT_ENABLED: List<KeyboardLanguage> by lazy { listOf(UZ_NEW, byId("uz_cyrl")) }

    private const val SEPARATOR = ","

    private val BY_ID: Map<String, KeyboardLanguage> = ALL.associateBy { it.id }

    /** Resolves a stored id, falling back to [DEFAULT]. */
    fun byId(id: String?): KeyboardLanguage = BY_ID[id?.trim()] ?: DEFAULT

    /**
     * Parses the ordered `enabled_languages` list. Unknown ids are dropped and the
     * result never ends up empty — a keyboard with no language cannot type.
     */
    fun parseList(value: String?): List<KeyboardLanguage> {
        val parsed = value.orEmpty()
            .split(SEPARATOR)
            .mapNotNull { BY_ID[it.trim()] }
            .distinct()
        return parsed.ifEmpty { DEFAULT_ENABLED }
    }

    /** Serialises an ordered list back into the preference value. */
    fun joinList(languages: List<KeyboardLanguage>): String =
        languages.distinct().ifEmpty { DEFAULT_ENABLED }.joinToString(SEPARATOR) { it.id }
}
