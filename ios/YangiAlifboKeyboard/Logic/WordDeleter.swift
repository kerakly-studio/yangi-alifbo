import Foundation

/// How many characters a "delete word" gesture has to remove (spec 3.2).
///
/// Pure helper so the rule can be unit tested without a text document proxy.
enum WordDeleter {

    /// Counts the trailing whitespace plus the word before it.
    ///
    /// * `"salom dunyo"`  → 5 (`dunyo`)
    /// * `"salom dunyo "` → 6 (`dunyo` + the space)
    /// * `""`             → 0
    static func deleteCount(before context: String?) -> Int {
        guard let context, !context.isEmpty else { return 0 }
        let characters = Array(context)
        var index = characters.count - 1
        var count = 0
        while index >= 0, characters[index].isWhitespace,
              count < Metrics.Gesture.maxWordDeleteLength {
            index -= 1
            count += 1
        }
        while index >= 0, !characters[index].isWhitespace,
              count < Metrics.Gesture.maxWordDeleteLength {
            index -= 1
            count += 1
        }
        return count
    }
}
