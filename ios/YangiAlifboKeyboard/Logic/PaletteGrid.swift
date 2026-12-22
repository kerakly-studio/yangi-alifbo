import CoreGraphics
import Foundation

/// Geometry of the long-press palette: a grid of equal cells inside a padded
/// surface (mirrors `PaletteGrid.kt`). Pure arithmetic, so "which entry is under
/// the finger" can be tested without UIKit.
///
/// Entries are numbered in reading order, top row first. Two fillings:
/// - **plain** (default): every row is full from the left, the last may be short;
/// - **bottom aligned**: every row but the top one is full and the top row holds
///   the remainder, pushed to the right (`: ; -` above `! ? . ʼ`). The row nearest
///   the key is always complete, which is where the anchor entry sits.
struct PaletteGrid: Equatable {
    let count: Int
    let columns: Int
    let cellWidth: CGFloat
    let cellHeight: CGFloat
    let padding: CGFloat
    var bottomAligned = false

    var rows: Int { columns <= 0 ? 0 : (count + columns - 1) / columns }

    var size: CGSize {
        CGSize(width: CGFloat(columns) * cellWidth + padding * 2,
               height: CGFloat(rows) * cellHeight + padding * 2)
    }

    /// Entries in the top row of a bottom-aligned grid (1...columns).
    private var topCount: Int {
        !bottomAligned || count <= 0 ? columns : count - (rows - 1) * columns
    }

    private var topStart: Int { columns - topCount }

    /// Entry in the cell at (`row`, `column`), or -1 for a cell with no entry.
    func indexAtCell(row: Int, column: Int) -> Int {
        guard row >= 0, row < rows, column >= 0, column < columns else { return -1 }
        if !bottomAligned {
            let index = row * columns + column
            return index < count ? index : -1
        }
        if row == 0 {
            let offset = column - topStart
            return offset >= 0 && offset < topCount ? offset : -1
        }
        let index = topCount + (row - 1) * columns + column
        return index < count ? index : -1
    }

    /// Row and column of the cell that holds `index`.
    func cellOf(_ index: Int) -> (row: Int, column: Int) {
        guard columns > 0 else { return (0, 0) }
        if !bottomAligned { return (index / columns, index % columns) }
        if index < topCount { return (0, topStart + index) }
        let rest = index - topCount
        return (1 + rest / columns, rest % columns)
    }

    /// Frame of the cell that holds `index`, in the palette's own coordinates.
    func frameOfCell(_ index: Int) -> CGRect {
        let cell = cellOf(index)
        return CGRect(x: padding + CGFloat(cell.column) * cellWidth,
                      y: padding + CGFloat(cell.row) * cellHeight,
                      width: cellWidth,
                      height: cellHeight)
    }

    /// Entry under (`x`, `y`) in the palette's coordinates, -1 outside every cell.
    func indexAt(x: CGFloat, y: CGFloat) -> Int {
        let localX = x - padding
        let localY = y - padding
        guard localX >= 0, localY >= 0, cellWidth > 0, cellHeight > 0 else { return -1 }
        return indexAtCell(row: Int(localY / cellHeight), column: Int(localX / cellWidth))
    }

    /// Left edge of the palette so that the cell of `anchorIndex` sits right above a
    /// key centred at `keyCenterX`, pushed inwards to stay inside `containerWidth`.
    /// Pushing moves the whole palette; the order of the entries never changes.
    func originX(keyCenterX: CGFloat, anchorIndex: Int, containerWidth: CGFloat) -> CGFloat {
        let width = size.width
        let index = min(max(anchorIndex, 0), max(count - 1, 0))
        let column = count <= 0 ? 0 : cellOf(index).column
        let anchorCenter = padding + CGFloat(column) * cellWidth + cellWidth / 2
        return min(max(keyCenterX - anchorCenter, 0), max(0, containerWidth - width))
    }

    /// The entry above a finger at `x` (palette coordinates) the moment the palette
    /// opens: the column under the finger in the row nearest the key (the bottom
    /// row of a bottom-aligned grid, the first row otherwise); -1 for an empty grid.
    func initialIndex(atX x: CGFloat) -> Int {
        guard count > 0, columns > 0, cellWidth > 0 else { return -1 }
        let column = min(max(Int((x - padding) / cellWidth), 0), columns - 1)
        if !bottomAligned { return min(column, count - 1) }
        return indexAtCell(row: rows - 1, column: column)
    }

    /// Like `indexAt`, but a touch outside the grid snaps to the nearest cell.
    func nearestIndex(x: CGFloat, y: CGFloat) -> Int {
        guard count > 0, columns > 0, cellWidth > 0, cellHeight > 0 else { return -1 }
        let column = min(max(Int((x - padding) / cellWidth), 0), columns - 1)
        let row = min(max(Int((y - padding) / cellHeight), 0), rows - 1)
        return indexAtCell(row: row, column: column)
    }
}
