import UIKit

/// Long-press variants popup (spec 2, Gboard style: slide to pick a variant).
///
/// A `PaletteGrid` of equal cells. One plain row for the usual two to six
/// variants, wrapped for the emoji palette; the comma key's two-row palette is
/// bottom aligned with narrow cells. The cell of the key's `longPressAnchor` sits
/// right above the key, so a finger that never moves types that entry.
final class KeyPopupView: UIView {

    let options: [String]
    let grid: PaletteGrid
    /// -1 while nothing is selected (a pinned palette that was just opened).
    private(set) var selectedIndex: Int
    private var itemViews: [UILabel] = []
    private let selectionView = UIView()
    private let theme: KeyboardTheme

    /// Size this popup wants; the owner positions it with this.
    var preferredSize: CGSize { grid.size }

    /// - Parameters:
    ///   - key: the pressed key; its columns and cell scale shape the grid.
    ///   - keyFrame: the key's frame, which sizes the cells.
    ///   - shift: spec §2, with shift or caps lock the variants are shown
    ///     upper-case too (`C`, `W`). The stored `options` stay lower-case; the
    ///     controller upper-cases the text it inserts.
    init(options: [String],
         key: Key,
         keyFrame: CGRect,
         theme: KeyboardTheme,
         shift: ShiftState,
         maxWidth: CGFloat) {
        self.options = options
        self.theme = theme

        let padding = Metrics.Popup.padding
        let bottomAligned = key.longPressColumns > 0
        let cellWidth: CGFloat
        if key.longPressCellScale != 1 {
            // Relative to a one-unit key, not to this key (the comma is 1.25 wide).
            cellWidth = (keyFrame.width / key.weight * key.longPressCellScale).rounded()
        } else {
            cellWidth = max(keyFrame.width, Metrics.Popup.itemWidth)
        }
        let fit = max(Int((maxWidth - padding * 2) / cellWidth), 1)
        let columns = bottomAligned
            ? key.longPressColumns
            : max(min(options.count, Metrics.Popup.maxColumns, fit), 1)
        grid = PaletteGrid(count: options.count,
                           columns: columns,
                           cellWidth: cellWidth,
                           cellHeight: Metrics.Popup.itemHeight,
                           padding: padding,
                           bottomAligned: bottomAligned)
        selectedIndex = -1

        super.init(frame: CGRect(origin: .zero, size: grid.size))

        isUserInteractionEnabled = false
        backgroundColor = theme.popupBackground
        layer.cornerRadius = Metrics.Popup.cornerRadius
        layer.cornerCurve = .continuous
        layer.shadowColor = theme.shadow.cgColor
        layer.shadowOffset = CGSize(width: 0, height: 2)
        layer.shadowRadius = 6
        layer.shadowOpacity = 1

        selectionView.backgroundColor = theme.popupSelection
        selectionView.layer.cornerRadius = Metrics.Layout.keyCornerRadius
        selectionView.layer.cornerCurve = .continuous
        addSubview(selectionView)

        for (index, option) in options.enumerated() {
            let label = UILabel(frame: grid.frameOfCell(index))
            label.text = shift.isUppercase ? option.uppercased() : option
            label.textAlignment = .center
            label.font = .systemFont(ofSize: Metrics.Typography.popupLetter)
            label.textColor = theme.text
            label.adjustsFontSizeToFitWidth = true
            label.minimumScaleFactor = 0.6
            addSubview(label)
            itemViews.append(label)
        }

        updateSelectionAppearance()
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    var selectedOption: String? {
        options.indices.contains(selectedIndex) ? options[selectedIndex] : nil
    }

    /// Selects the entry above a finger at `x` (popup coordinates) as the popup
    /// opens, instead of blindly the first one: a popup pushed away from the
    /// screen edge has other entries over the finger.
    func selectInitial(atX x: CGFloat) {
        setSelected(grid.initialIndex(atX: x))
    }

    func clearSelection() {
        setSelected(-1)
    }

    /// Moves the highlight to the cell nearest to `point` (popup coordinates).
    func updateSelection(at point: CGPoint) {
        let index = grid.nearestIndex(x: point.x, y: point.y)
        if index >= 0 { setSelected(index) }
    }

    /// The entry exactly under `point` (popup coordinates), -1 on padding.
    func exactIndex(at point: CGPoint) -> Int {
        grid.indexAt(x: point.x, y: point.y)
    }

    func setSelected(_ index: Int) {
        guard index != selectedIndex else { return }
        selectedIndex = index
        updateSelectionAppearance()
    }

    private func updateSelectionAppearance() {
        let hasSelection = options.indices.contains(selectedIndex)
        selectionView.isHidden = !hasSelection
        if hasSelection {
            selectionView.frame = grid.frameOfCell(selectedIndex).insetBy(dx: 2, dy: 2)
        }
        for (index, label) in itemViews.enumerated() {
            label.textColor = index == selectedIndex ? theme.accentText : theme.text
        }
    }

    /// Frame for a popup anchored over `keyFrame`: the anchor cell above the key,
    /// kept inside `container`. A key near the top (the first row sits under the
    /// toolbar) cannot always fit the popup above: a small overlap with the key is
    /// accepted, otherwise the popup opens below it.
    func preferredFrame(over keyFrame: CGRect, in container: CGRect, anchorIndex: Int) -> CGRect {
        let size = preferredSize
        var originY = keyFrame.minY - size.height - Metrics.Popup.verticalGap
        if originY < container.minY {
            if size.height <= keyFrame.minY - container.minY {
                // First row: the toolbar above is tall enough, so the popup sits in it,
                // right on top of the key like on every other row.
                originY = keyFrame.minY - size.height
            } else {
                originY = keyFrame.maxY + Metrics.Popup.verticalGap
                if originY + size.height > container.maxY {
                    originY = max(container.minY, container.maxY - size.height)
                }
            }
        }
        let originX = grid.originX(keyCenterX: keyFrame.midX,
                                   anchorIndex: anchorIndex,
                                   containerWidth: container.width) + container.minX
        return CGRect(origin: CGPoint(x: originX, y: originY), size: size)
    }
}
