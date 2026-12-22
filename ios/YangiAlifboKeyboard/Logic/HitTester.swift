import CoreGraphics
import Foundation

/// Which key a touch landed on.
struct HitTarget: Equatable {
    /// Index into `KeyboardLayout.rows`.
    let row: Int
    /// Index into that row's keys.
    let index: Int
}

/// Pure hit testing for the keyboard surface (spec §4).
///
/// Every point of the key area belongs to a key, like an invisible key: the gaps
/// between caps, the seams between rows, the indent of the second row and the side
/// padding all go to the nearest cap. The one exception is the toolbar, where empty
/// space does nothing.
///
/// Free of UIKit and of any state beyond the frames it was built with, so the rules —
/// the only thing standing between the user and a mistyped letter — are covered by
/// XCTest on a Mac.
///
/// Rules:
/// 1. A touch above the gap that separates the toolbar from the key rows belongs to the
///    toolbar: it hits the toolbar key whose reach (half its own width to each side)
///    contains it, otherwise nothing.
/// 2. Below that line the key row nearest to the touch (vertically) is chosen, so the
///    seam between two rows is split down the middle and the space above the first and
///    below the last row belongs to those rows.
/// 3. Inside the row the touch picks the key by the boundaries between the caps; the
///    outermost caps own everything out to the edges of the view.
/// 4. `verticalShift` / `horizontalShift` (see `TouchTuning`) move the touch point and
///    the boundaries; both are `0` for a plain nearest-key result.
struct HitTester {

    /// One row as the hit tester sees it.
    struct Row {
        /// Cap frames, in key order.
        let frames: [CGRect]
        /// `false` for blanks (spacers): never hit, not counted as the row's edge.
        let touchable: [Bool]
        /// The toolbar: empty space does nothing.
        let isToolbar: Bool

        init(frames: [CGRect], touchable: [Bool]? = nil, isToolbar: Bool = false) {
            self.frames = frames
            self.touchable = touchable ?? Array(repeating: true, count: frames.count)
            self.isToolbar = isToolbar
        }
    }

    /// The key boundaries of one letter row, for the zone overlay.
    struct Zones: Equatable {
        let row: Int
        /// Vertical extent of the row's zone (rows meet in the middle of the seam).
        let minY: CGFloat
        let maxY: CGFloat
        /// Touchable key indices in order, and the x between neighbours.
        let keys: [Int]
        let boundaries: [CGFloat]
    }

    private let rows: [Row]
    private let viewWidth: CGFloat
    private let verticalShift: CGFloat
    private let toolbarSlop: CGFloat
    /// The keyboard may be a plate narrower than the view (an iPad, `LargeScreen`): touches beside it find nothing.
    private let plateLeft: CGFloat
    private let plateRight: CGFloat
    private let plateConstrained: Bool
    /// Mean width of a letter key, the unit of `edgeSlop`.
    private let referenceWidth: CGFloat
    private let edgeSlop: CGFloat

    /// Letter rows (non-toolbar, with at least one touchable key), top to bottom.
    private let letterRows: [LetterRow]
    private let toolbarRows: [Int]
    /// Touches above this y belong to the toolbar; `-infinity` when there is no toolbar.
    private let toolbarLimit: CGFloat
    /// Height used to turn the vertical shift fraction into points.
    private let referenceHeight: CGFloat

    private struct LetterRow {
        let row: Int
        let keys: [Int]
        let boundaries: [CGFloat]
        let minY: CGFloat
        let maxY: CGFloat
    }

    /// - Parameters:
    ///   - rows: the rows, top to bottom, mirroring the layout.
    ///   - viewWidth: width of the keyboard view.
    ///   - horizontalShift: fraction of a key width the boundaries move away from the
    ///     middle of the keyboard (`TouchTuning.horizontalShift`).
    ///   - verticalShift: fraction of a row height the touch point is moved up, i.e. the
    ///     zones move down (`TouchTuning.verticalShift`).
    ///   - centerRamp: distance from the middle (fraction of the half width) over which
    ///     the shift grows from zero to its maximum, so the middle boundary stays put.
    ///   - toolbarSlop: how far below a toolbar that has no key rows under it a touch
    ///     still counts.
    init(rows: [Row],
         viewWidth: CGFloat,
         horizontalShift: CGFloat = 0,
         verticalShift: CGFloat = 0,
         centerRamp: CGFloat = 0.2,
         toolbarSlop: CGFloat = 4,
         plateLeft: CGFloat = 0,
         plateRight: CGFloat? = nil,
         edgeSlop: CGFloat = TouchTuning.edgeSlop) {
        self.rows = rows
        self.viewWidth = viewWidth
        self.verticalShift = verticalShift
        self.toolbarSlop = toolbarSlop
        let right = plateRight ?? viewWidth
        self.plateLeft = plateLeft
        self.plateRight = right
        self.plateConstrained = plateLeft > 0 || right < viewWidth
        self.edgeSlop = edgeSlop

        var letters: [LetterRow] = []
        var toolbars: [Int] = []
        for (rowIndex, row) in rows.enumerated() {
            if row.isToolbar {
                toolbars.append(rowIndex)
                continue
            }
            let keys = row.touchable.indices.filter { row.touchable[$0] && row.frames.indices.contains($0) }
            guard !keys.isEmpty else { continue }
            let frames = keys.map { row.frames[$0] }
            let boundaries = HitTester.boundaries(of: frames,
                                                  viewWidth: right - plateLeft,
                                                  horizontalShift: horizontalShift,
                                                  centerRamp: centerRamp,
                                                  originX: plateLeft)
            letters.append(LetterRow(row: rowIndex,
                                     keys: keys,
                                     boundaries: boundaries,
                                     minY: frames.map { $0.minY }.min() ?? 0,
                                     maxY: frames.map { $0.maxY }.max() ?? 0))
        }
        letterRows = letters
        toolbarRows = toolbars
        var widthSum: CGFloat = 0
        var widthCount = 0
        for row in letters {
            for index in row.keys {
                widthSum += rows[row.row].frames[index].width
                widthCount += 1
            }
        }
        referenceWidth = widthCount == 0 ? 0 : widthSum / CGFloat(widthCount)

        let toolbarBottom = toolbars.compactMap { index in rows[index].frames.map { $0.maxY }.max() }.max()
        if let toolbarBottom, let firstTop = letters.map({ $0.minY }).min() {
            toolbarLimit = (toolbarBottom + firstTop) / 2
        } else if let toolbarBottom {
            toolbarLimit = toolbarBottom + toolbarSlop
        } else {
            toolbarLimit = -.infinity
        }
        let heights = letters.map { $0.maxY - $0.minY }
        referenceHeight = heights.isEmpty ? 0 : heights.reduce(0, +) / CGFloat(heights.count)
    }

    func target(at point: CGPoint) -> HitTarget? {
        if plateConstrained {
            let slop = edgeSlop * referenceWidth
            if point.x < plateLeft - slop || point.x > plateRight + slop { return nil }
        }
        if !toolbarRows.isEmpty, point.y < toolbarLimit || letterRows.isEmpty {
            return toolbarTarget(at: point)
        }
        guard !letterRows.isEmpty else { return nil }

        let y = point.y - verticalShift * referenceHeight
        var best = letterRows[0]
        var bestDistance = CGFloat.greatestFiniteMagnitude
        for row in letterRows {
            let distance = max(row.minY - y, 0, y - row.maxY)
            if distance < bestDistance {
                bestDistance = distance
                best = row
            }
        }
        var position = 0
        for boundary in best.boundaries where point.x >= boundary {
            position += 1
        }
        return HitTarget(row: best.row, index: best.keys[position])
    }

    /// The letter rows' zones, for the debug overlay.
    var zones: [Zones] {
        letterRows.enumerated().map { offset, row in
            let top = offset == 0 ? toolbarLimit : (letterRows[offset - 1].maxY + row.minY) / 2
            let bottom = offset == letterRows.count - 1
                ? CGFloat.infinity
                : (row.maxY + letterRows[offset + 1].minY) / 2
            return Zones(row: row.row, minY: top + verticalShift * referenceHeight,
                         maxY: bottom + verticalShift * referenceHeight,
                         keys: row.keys, boundaries: row.boundaries)
        }
    }

    // MARK: - Toolbar

    /// A toolbar key reaches at most half its own width past each side; between keys
    /// there is nothing to hit.
    private func toolbarTarget(at point: CGPoint) -> HitTarget? {
        var best: HitTarget?
        var bestScore = CGFloat.greatestFiniteMagnitude
        for rowIndex in toolbarRows {
            let row = rows[rowIndex]
            for (index, frame) in row.frames.enumerated() where row.touchable[index] {
                let reach = frame.width / 2
                let minX = max(frame.minX - reach, plateLeft)
                let maxX = viewWidth > 0 ? min(frame.maxX + reach, plateRight) : frame.maxX + reach
                guard point.x >= minX, point.x <= maxX, point.y <= toolbarLimit else { continue }
                let dx = point.x - frame.midX
                if dx * dx < bestScore {
                    bestScore = dx * dx
                    best = HitTarget(row: rowIndex, index: index)
                }
            }
        }
        return best
    }

    // MARK: - Boundaries

    /// x of the boundary between each pair of neighbouring caps, with the shift applied.
    /// `viewWidth` is the width of the keyboard and `originX` where it starts, so a centred plate is
    /// measured against its own middle and edges.
    ///
    /// The shift moves a boundary away from the middle of the keyboard: left of it
    /// further left, right of it further right, so a key near the middle reaches over
    /// into the key beside it on the outside (the thumb falls short of it). It grows
    /// from zero at the middle over `centerRamp`, then fades towards the edges.
    static func boundaries(of frames: [CGRect],
                           viewWidth: CGFloat,
                           horizontalShift: CGFloat,
                           centerRamp: CGFloat,
                           originX: CGFloat = 0) -> [CGFloat] {
        guard frames.count > 1 else { return [] }
        let center = originX + viewWidth / 2
        var result: [CGFloat] = []
        for index in 0..<(frames.count - 1) {
            let left = frames[index]
            let right = frames[index + 1]
            let middle = (left.maxX + right.minX) / 2
            var boundary = middle
            if horizontalShift != 0, viewWidth > 0, middle != center {
                let u = min(abs(middle - center) / (viewWidth / 2), 1)
                let ramp = centerRamp > 0 ? min(u / centerRamp, 1) : 1
                let amount = horizontalShift * min(left.width, right.width) * ramp * (1 - u)
                boundary += middle < center ? -amount : amount
            }
            // Boundaries never cross, however large the shift.
            if let previous = result.last { boundary = max(boundary, previous) }
            result.append(boundary)
        }
        return result
    }
}
