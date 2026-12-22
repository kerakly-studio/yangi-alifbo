import CoreGraphics
import Foundation

/// The number pad shown instead of the letters in number, decimal and phone fields,
/// laid out as on Gboard (mirrors `NumberPad.kt`): three columns of digits and a
/// fourth column of actions.
///
///     Number, decimal:        Phone:
///     1  2  3  -              1    2ABC 3DEF  -
///     4  5  6  ␣              4GHI 5JKL 6MNO  ␣
///     7  8  9  ⌫              7PQRS 8TUV 9WXYZ ⌫
///     ,  0  .  ⏎              *#   0+    .    ⏎
///
/// Number and decimal fields get the same pad, as on Gboard. The toolbar row stays as
/// an empty strip and the four rows are letter rows, so the pad is exactly as tall as
/// the letter keyboard.
enum NumberPad {

    /// Four pad rows take the place of the four letter rows.
    static let rowFactor: CGFloat = 1

    /// Small letters drawn in the corner of the phone digits, as on a phone dial.
    static let dialLetters: [String: String] = [
        "2": "ABC", "3": "DEF", "4": "GHI", "5": "JKL",
        "6": "MNO", "7": "PQRS", "8": "TUV", "9": "WXYZ",
    ]

    static func make(kind: FieldKind,
                     language: KeyboardLanguage,
                     returnKeyTitle: String,
                     returnKeyAccent: Bool) -> KeyboardLayout {
        precondition(kind.isPad, "\(kind) has no number pad")
        let phone = kind == .phone
        func digit(_ c: String, hint: String? = nil, longPress: [String] = []) -> Key {
            Key(label: c, output: c, kind: .period, hint: hint, longPress: longPress)
        }
        func dialDigit(_ c: String) -> Key { digit(c, hint: phone ? dialLetters[c] : nil) }
        func row(_ keys: [Key]) -> KeyRow { KeyRow(keys, heightFactor: rowFactor) }
        let backspace = Key(label: "backspace", output: nil, kind: .backspace)
        // A plain space typed as text, so the double-space period never fires in a number.
        let space = Key(label: "␣", output: " ", kind: .period)
        let enter = Key(label: returnKeyTitle, output: "\n", kind: .enter, accent: returnKeyAccent)
        let actions = [Key.symbol("-"), space, backspace]

        // An empty strip where the toolbar is: nothing is drawn or touched in it.
        var rows: [KeyRow] = [KeyRow([Key.spacer(1)], isToolbar: true)]
        for (index, digits) in ["123", "456", "789"].enumerated() {
            rows.append(row(digits.map { dialDigit(String($0)) } + [actions[index]]))
        }
        if phone {
            rows.append(row([
                Key(label: "* #", output: "*", kind: .period, longPress: ["*", "#"]),
                digit("0", hint: "+", longPress: ["0", "+"]),
                Key.symbol("."),
                enter,
            ]))
        } else {
            rows.append(row([Key.symbol(","), digit("0"), Key.symbol("."), enter]))
        }
        return KeyboardLayout(rows: rows, layer: .letters)
    }
}
