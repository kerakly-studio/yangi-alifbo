package uz.yangialifbo.keyboard.ime

import uz.yangialifbo.keyboard.model.LayerState

/**
 * Remembers whether anything was typed since the symbol pages were opened, which decides
 * what the space bar does there (the iPhone habit): after at least one symbol the space
 * is typed and the keyboard goes back to the letters; on a page opened and left
 * untouched the space just types a space and the page stays.
 *
 * Moving between the two symbol pages keeps the memory; coming from or going back to
 * the letters starts it afresh. Pure state, unit tested.
 */
class SymbolPageMemory {

    private var typed = false

    /** The mounted page changed from [from] to [to]. */
    fun onLayerChanged(from: LayerState, to: LayerState) {
        if (from == LayerState.LETTERS || to == LayerState.LETTERS) typed = false
    }

    /** Text was typed while [layer] was mounted. */
    fun onTextTyped(layer: LayerState) {
        if (layer != LayerState.LETTERS) typed = true
    }

    /** True when a space or Enter on [layer] must also bring the letters back. */
    fun returnsToLettersAfterSpace(layer: LayerState): Boolean = layer != LayerState.LETTERS && typed

    /** A new editor: forget the old visit. */
    fun reset() {
        typed = false
    }
}
