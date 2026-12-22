import Foundation

/// Long-press tables for the non-Uzbek-Latin languages (spec §5a).
///
/// `uz_new` keeps its own table in `UzAlphabet`, because its rules (the W/C
/// substitution) depend on the chosen `layout_variant`.
enum LanguageVariants {

    /// Spec §5a — `Е→Ё`, `Ь→Ъ`, `И→Й`.
    static let russian: [String: [String]] = [
        "е": ["ё"],
        "ь": ["ъ"],
        "и": ["й"]
    ]

    /// Uzbek Cyrillic: the same as Russian.
    static let uzbekCyrillic: [String: [String]] = russian

    /// Spec §5a — diacritic variants (`a→à á â ä`, `e→è é ê ë`, `o→ò ó ô ö`, …).
    static let english: [String: [String]] = [
        "a": ["à", "á", "â", "ä"],
        "e": ["è", "é", "ê", "ë"],
        "i": ["ì", "í", "î", "ï"],
        "o": ["ò", "ó", "ô", "ö"],
        "u": ["ù", "ú", "û", "ü"],
        "c": ["ç"],
        "n": ["ñ"],
        "s": ["ś"],
        "y": ["ÿ"],
        "z": ["ž"]
    ]

    /// Spec §5a — Karakalpak letters that have no key of their own.
    static let karakalpak: [String: [String]] = [
        "a": ["á"],
        "g": ["ǵ"],
        "n": ["ń"],
        "o": ["ó"],
        "u": ["ú"],
        "i": ["ı"]
    ]
}
