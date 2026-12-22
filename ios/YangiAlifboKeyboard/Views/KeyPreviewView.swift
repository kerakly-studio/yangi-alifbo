import UIKit

/// Spec 3.8 — the little bubble that pops above a character key while it is
/// pressed. Rows 1–3 and the punctuation caps show it; functional keys do not.
final class KeyPreviewView: UIView {

    private let label = UILabel()

    init(theme: KeyboardTheme) {
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        backgroundColor = theme.popupBackground
        layer.cornerRadius = Metrics.Popup.cornerRadius
        layer.cornerCurve = .continuous
        layer.shadowColor = theme.shadow.cgColor
        layer.shadowOffset = CGSize(width: 0, height: 2)
        layer.shadowRadius = 4
        layer.shadowOpacity = 1

        label.textAlignment = .center
        label.textColor = theme.text
        label.font = .systemFont(ofSize: Metrics.Typography.previewLetter)
        label.adjustsFontSizeToFitWidth = true
        label.minimumScaleFactor = 0.5
        addSubview(label)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    var text: String? {
        get { label.text }
        set { label.text = newValue }
    }

    func apply(theme: KeyboardTheme) {
        backgroundColor = theme.popupBackground
        label.textColor = theme.text
        layer.shadowColor = theme.shadow.cgColor
    }

    /// Frame for a bubble sitting above `keyFrame`, clamped into `bounds`.
    static func preferredFrame(above keyFrame: CGRect, in container: CGRect) -> CGRect {
        let width = keyFrame.width + Metrics.Preview.extraWidth
        var height = keyFrame.height + Metrics.Preview.extraHeight
        var originY = keyFrame.minY - height - Metrics.Preview.verticalGap
        if originY < container.minY {
            // First row: the toolbar above is the only room. Use all of it, a little
            // lower than the other rows' bubble, instead of covering the key.
            let gap: CGFloat = 2
            height = max(keyFrame.minY - container.minY - gap, keyFrame.height * 0.7)
            originY = keyFrame.minY - gap - height
        }
        var originX = keyFrame.midX - width / 2
        originX = min(max(originX, container.minX), container.maxX - width)
        return CGRect(x: originX, y: originY, width: width, height: height)
    }

    /// Frame for a bubble hanging below `keyFrame`, for the toolbar.
    static func preferredFrame(below keyFrame: CGRect, in container: CGRect) -> CGRect {
        let width = keyFrame.width + Metrics.Preview.extraWidth
        let height = keyFrame.height + Metrics.Preview.extraHeight
        let originY = keyFrame.maxY + Metrics.Preview.verticalGap
        var originX = keyFrame.midX - width / 2
        originX = min(max(originX, container.minX), container.maxX - width)
        return CGRect(x: originX, y: originY, width: width, height: height)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        label.frame = bounds
    }
}
