package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.KeyboardLanguage

/**
 * Rotation order of the globe key. Pure arithmetic so the wrap-around and the
 * single-language case are unit tested rather than discovered on a device.
 */
object LanguageSwitcher {

    /**
     * The language after [current] in [enabled], wrapping at the end.
     *
     * Returns `null` when there is nothing to rotate to — one enabled language, or an
     * empty list — which is the caller's cue to hand over to the next system keyboard.
     */
    fun next(enabled: List<KeyboardLanguage>, current: KeyboardLanguage): KeyboardLanguage? {
        if (enabled.size < 2) return null
        val index = enabled.indexOf(current)
        if (index < 0) return enabled.first()
        return enabled[(index + 1) % enabled.size]
    }
}
