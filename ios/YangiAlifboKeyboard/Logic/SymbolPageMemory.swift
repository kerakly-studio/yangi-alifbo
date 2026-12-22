import Foundation

/// Remembers whether anything was typed since the symbol pages were opened, which
/// decides what the space bar does there (the iPhone habit): after at least one
/// symbol the space is typed and the keyboard goes back to the letters; on a page
/// opened and left untouched the space just types a space and the page stays.
///
/// Moving between the two symbol pages keeps the memory; coming from or going back
/// to the letters starts it afresh. Mirrors `SymbolPageMemory.kt`.
struct SymbolPageMemory {

    private var typed = false

    mutating func onLayerChanged(from: LayerState, to: LayerState) {
        if from == .letters || to == .letters { typed = false }
    }

    mutating func onTextTyped(on layer: LayerState) {
        if layer != .letters { typed = true }
    }

    /// `true` when a space or Return on `layer` must also bring the letters back.
    func returnsToLettersAfterSpace(on layer: LayerState) -> Bool {
        layer != .letters && typed
    }

    mutating func reset() {
        typed = false
    }
}
