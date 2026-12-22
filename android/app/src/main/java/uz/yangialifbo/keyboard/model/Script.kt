package uz.yangialifbo.keyboard.model

/**
 * The writing system a language's rows are drawn in. Used to group the catalogue in the
 * host app and to decide which symbol page a layer needs (brackets mirror in RTL).
 */
enum class Script {
    LATIN,
    CYRILLIC,
    ARABIC,
    HEBREW,
    GREEK,
    GEORGIAN,
    ARMENIAN,
    HANGUL,
}
