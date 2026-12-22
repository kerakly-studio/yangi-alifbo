package uz.yangialifbo.keyboard.ime

/**
 * Keeps the system's input method subtype in step with our own language (IPAD_PLAN.md, section 10).
 * The source of truth is our preferences: the subtype is a mirror of it, so the system's language
 * switcher (the keyboard button of the navigation bar, Ctrl+Space) cycles `uz-Latn` and `uz-Cyrl`, and
 * our language key moves the system's subtype too. Only the two Uzbek languages have a subtype; the
 * other languages leave the subtype alone.
 *
 * Both directions are pure functions that answer "is there anything to do?": a change made by one
 * side comes back as a notification from the other, and the answer is then `null`, which ends the loop.
 */
object SubtypeSync {

    const val LATIN_EXTRA = "lang=uz_new"
    const val CYRILLIC_EXTRA = "lang=uz_cyrl"

    private val EXTRA_OF_LANGUAGE = mapOf("uz_new" to LATIN_EXTRA, "uz_cyrl" to CYRILLIC_EXTRA)
    private val LANGUAGE_OF_EXTRA = EXTRA_OF_LANGUAGE.entries.associate { (id, extra) -> extra to id }

    /** The language a subtype's extra value stands for, or null for a subtype that is not ours. */
    fun languageIdFor(extraValue: String?): String? = LANGUAGE_OF_EXTRA[extraValue]

    /** The extra value of the subtype that mirrors [languageId], or null when the language has none. */
    fun extraFor(languageId: String): String? = EXTRA_OF_LANGUAGE[languageId]

    /**
     * The system changed its subtype to [extraValue]: the language to switch to, or null when nothing
     * is to be done (not our subtype, the language is not enabled, or it is the language already shown).
     */
    fun adopt(extraValue: String?, activeId: String, enabledIds: List<String>): String? {
        val id = languageIdFor(extraValue) ?: return null
        if (id == activeId || id !in enabledIds) return null
        return id
    }

    /**
     * Our language changed to [activeId] while the system's subtype is [currentExtra]: the extra value
     * of the subtype to switch to, or null when the language has no subtype or the system already shows it.
     */
    fun push(activeId: String, currentExtra: String?): String? {
        val wanted = extraFor(activeId) ?: return null
        return wanted.takeIf { it != currentExtra }
    }
}

/** Whether the system's language switcher will offer both Uzbek languages. */
object SubtypeVisibility {
    /** True when the explicitly enabled subtypes ([enabledExtras], their extra values) include both of ours. */
    fun bothEnabled(enabledExtras: Collection<String?>): Boolean =
        SubtypeSync.LATIN_EXTRA in enabledExtras && SubtypeSync.CYRILLIC_EXTRA in enabledExtras
}
