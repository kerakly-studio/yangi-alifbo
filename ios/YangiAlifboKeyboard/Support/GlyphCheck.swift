import CoreText
import Foundation

/// Asks the system font machinery whether a whole emoji sequence is drawn as one picture.
///
/// A supported emoji (a flag, a family, a toned hand) shapes to a single glyph of Apple
/// Color Emoji. A sequence this iOS does not know falls apart into several glyphs, or into
/// the "last resort" box, so either shows up here.
enum GlyphCheck {
    private static let emojiFont = CTFontCreateWithName("AppleColorEmoji" as CFString, 20, nil)

    static func canDraw(_ text: String) -> Bool {
        let attributed = NSAttributedString(string: text, attributes: [.font: emojiFont])
        let line = CTLineCreateWithAttributedString(attributed)
        guard CTLineGetGlyphCount(line) == 1,
              let runs = CTLineGetGlyphRuns(line) as? [CTRun], runs.count == 1 else { return false }
        let attributes = CTRunGetAttributes(runs[0]) as NSDictionary
        guard let raw = attributes[kCTFontAttributeName as String] else { return false }
        let font = raw as! CTFont // the key always holds a CTFont
        return (CTFontCopyPostScriptName(font) as String).contains("Emoji")
    }
}
