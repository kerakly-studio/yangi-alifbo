import Foundation

/// The eight keyboards the user can pick from (LAYOUT_SPEC.md §2).
///
/// Raw values are exactly the `layout_variant` preference values and are
/// identical on Android, so the two platforms stay in sync. The declaration order
/// is the order of the picker, the same on Android.
enum LayoutVariant: String, CaseIterable, Identifiable, Equatable {

    /// QWERTY order, Uzbek alphabet only (28 letters). The default (spec §5).
    case qwertyUz = "qwerty_uz"
    /// "Inglizcha (QWERTY)": plain English order, exactly the system rows; the new letters are long
    /// presses on `s c g o`, and the suggestions rewrite `sh ch o' g'`.
    case qwertyEn = "qwerty_en"
    /// Gboard order with `w→ş`, `c→ç`, `oʻ→ö`, `gʻ→ğ`.
    case classicUz = "classic_uz"
    /// Alphabetical order, W and C present.
    case alphabetWc = "alphabet_wc"
    /// QWERTY order, W and C present.
    case qwertyWc = "qwerty_wc"
    /// Alphabetical order, Uzbek alphabet only (28 letters).
    case alphabetUz = "alphabet_uz"
    /// Pure alphabetical order, no QWERTY influence — easiest to learn.
    case abcUz = "abc_uz"
    /// Pure alphabetical order with W and C (30 letters).
    case abcWc = "abc_wc"

    var id: String { rawValue }

    /// `true` when W and C are real keys on this layout.
    ///
    /// Drives the long-press rule of spec §2: on a layout *without* them, `Ç`
    /// offers `c` and `V` offers `w`, so `www.` and e-mail addresses stay
    /// typeable.
    var hasWC: Bool {
        switch self {
        case .alphabetWc, .qwertyWc, .abcWc, .qwertyEn:
            return true
        case .classicUz, .alphabetUz, .qwertyUz, .abcUz:
            return false
        }
    }

    // Localisation keys for the host app's picker.
    var titleKey: String { "layout.\(rawValue).title" }
    var subtitleKey: String { "layout.\(rawValue).subtitle" }
}
