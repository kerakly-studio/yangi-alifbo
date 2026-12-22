import UIKit

/// What the focused editor expects (mirrors `FieldKind.kt`): a URL or an e-mail field
/// needs a period under the thumb, and number, decimal and phone fields get a number
/// pad instead of the letters.
enum FieldKind: Equatable {
    case text
    case url
    case email
    case number
    case decimal
    case phone

    /// True when the keyboard is replaced by the number pad.
    var isPad: Bool {
        switch self {
        case .number, .decimal, .phone: return true
        case .text, .url, .email: return false
        }
    }

    /// - Parameter keyboardType: the field's `UIKeyboardType`. The Safari address
    ///   bar asks for `.webSearch`, which has the same needs as a URL field.
    static func of(keyboardType: UIKeyboardType) -> FieldKind {
        switch keyboardType {
        case .URL, .webSearch:
            return .url
        case .emailAddress:
            return .email
        case .numberPad, .asciiCapableNumberPad:
            return .number
        case .decimalPad:
            return .decimal
        case .phonePad:
            return .phone
        default:
            return .text
        }
    }
}
