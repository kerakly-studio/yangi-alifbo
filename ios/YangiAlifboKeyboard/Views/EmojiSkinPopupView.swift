import UIKit

/// The row of six forms (plain, then five skin tones) offered on a long press.
/// The finger that opened it slides to choose; a finger that never slid leaves it open
/// and a tap picks.
final class EmojiSkinPopupView: UIView {

    static let cellWidth: CGFloat = 44
    static let cellHeight: CGFloat = 48
    static let inset: CGFloat = 4

    var onTap: ((Int) -> Void)?

    private let forms: [String]
    private let highlight = UIView()
    private var labels: [UILabel] = []
    private(set) var selected = 0

    init(forms: [String], initial: Int, theme: KeyboardTheme) {
        self.forms = forms
        super.init(frame: .zero)
        backgroundColor = theme.popupBackground
        layer.cornerRadius = 12
        layer.cornerCurve = .continuous
        layer.shadowColor = theme.shadow.cgColor
        layer.shadowOpacity = 1
        layer.shadowRadius = 6
        layer.shadowOffset = CGSize(width: 0, height: 2)
        highlight.backgroundColor = theme.popupSelection.withAlphaComponent(0.35)
        highlight.layer.cornerRadius = 10
        highlight.layer.cornerCurve = .continuous
        addSubview(highlight)
        for form in forms {
            let label = UILabel()
            label.text = form
            label.font = .systemFont(ofSize: 28)
            label.textAlignment = .center
            labels.append(label)
            addSubview(label)
        }
        setSelected(initial)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    var preferredSize: CGSize {
        CGSize(width: Self.cellWidth * CGFloat(forms.count) + Self.inset * 2,
               height: Self.cellHeight + Self.inset * 2)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        for (index, label) in labels.enumerated() {
            label.frame = cellFrame(index)
        }
        highlight.frame = cellFrame(selected)
    }

    private func cellFrame(_ index: Int) -> CGRect {
        CGRect(x: Self.inset + CGFloat(index) * Self.cellWidth, y: Self.inset,
               width: Self.cellWidth, height: Self.cellHeight)
    }

    /// The form under `x` (in this view's coordinates), clamped to the row.
    func index(atX x: CGFloat) -> Int {
        let raw = Int(((x - Self.inset) / Self.cellWidth).rounded(.down))
        return min(max(raw, 0), forms.count - 1)
    }

    func setSelected(_ index: Int) {
        selected = index
        highlight.frame = cellFrame(index)
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        guard let touch = touches.first else { return }
        let point = touch.location(in: self)
        if bounds.contains(point) { onTap?(index(atX: point.x)) }
    }
}
