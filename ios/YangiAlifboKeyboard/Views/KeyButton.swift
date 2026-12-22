import UIKit

/// A single key cap view.
///
/// Intentionally **not** a `UIControl`: all touch handling lives in
/// `KeyboardView` (see `KeyboardView+Touches.swift`). A keyboard needs one
/// owner of the touch sequence so that a finger can slide from one cap into a
/// long-press popup and back; per-key controls cannot express that.
/// `KeyButton` is therefore a passive, cheap renderer.
final class KeyButton: UIView {

    let key: Key

    private let titleLabel = UILabel()
    private let hintLabel = UILabel()
    /// The upper symbol of a two-symbol key (iPad): drawn over `titleLabel`, which then holds the lower one.
    private let topLabel = UILabel()
    private var twoSymbol: (top: String, upper: Bool)?
    /// How far along a flick on this key is, 0 to 1 (`FlickDetector.progress`): the symbol the flick types slides to the
    /// middle of the key and grows while the other one fades away. Follows the finger, so dragging back plays it in reverse.
    private(set) var flickProgress: CGFloat = 0
    private let iconView = UIImageView()
    /// The screen class decides where a function key keeps its glyph: on an iPad it sits in the bottom corner nearest
    /// the edge of the keyboard, like the system's (`KeySizing.cornerInset`), instead of the middle.
    var screenClass: ScreenClass = .phone {
        didSet { if screenClass != oldValue { setNeedsLayout() } }
    }

    private var theme: KeyboardTheme
    private var isPressed = false
    /// Held down by something else, e.g. the toolbar key of an open panel.
    private var isLatched = false
    /// The font size `KeyCapPresenter` designed for this cap, before any
    /// width-fitting shrink. Recomputing from this (not from the label's
    /// current font) on every layout pass means a rotation that makes the key
    /// wider can grow the text back, instead of only ever shrinking it.
    private var designedFontSize: CGFloat = Metrics.Typography.functional

    init(key: Key, theme: KeyboardTheme, cap: KeyCap) {
        self.key = key
        self.theme = theme
        super.init(frame: .zero)

        isUserInteractionEnabled = false
        layer.cornerRadius = Metrics.Layout.keyCornerRadius
        layer.cornerCurve = .continuous
        layer.shadowOffset = CGSize(width: 0, height: 1)
        layer.shadowRadius = 0
        layer.shadowOpacity = 1

        titleLabel.textAlignment = .center
        titleLabel.adjustsFontSizeToFitWidth = true
        titleLabel.minimumScaleFactor = 0.6
        // v1.3 fix: if even the measured, shrunk Enter font (see
        // `fitEnterTitle`) and this label's own further auto-shrink still
        // cannot fit, clip quietly instead of cutting the word with "…" —
        // a clipped cap reads better than a half-truncated action name, and
        // the label's frame never exceeds this view's own bounds, so it can
        // never spill into the neighbouring key either way.
        titleLabel.lineBreakMode = .byClipping
        titleLabel.isUserInteractionEnabled = false

        hintLabel.textAlignment = .right
        hintLabel.font = .systemFont(ofSize: Metrics.Typography.hint, weight: .medium)
        hintLabel.isUserInteractionEnabled = false

        iconView.contentMode = .scaleAspectFit
        iconView.isUserInteractionEnabled = false

        topLabel.textAlignment = .center
        topLabel.isUserInteractionEnabled = false
        topLabel.isHidden = true

        addSubview(titleLabel)
        addSubview(topLabel)
        addSubview(hintLabel)
        addSubview(iconView)

        isAccessibilityElement = true
        accessibilityTraits = .keyboardKey

        apply(cap: cap, theme: theme)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    // MARK: - Content

    func apply(cap: KeyCap, theme: KeyboardTheme) {
        self.theme = theme
        titleLabel.text = cap.text
        designedFontSize = cap.fontSize
        titleLabel.font = .systemFont(ofSize: cap.fontSize, weight: cap.fontWeight)
        titleLabel.isHidden = cap.text == nil
        hintLabel.font = .systemFont(ofSize: cap.hintFontSize, weight: .medium)
        hintLabel.text = cap.hint
        hintLabel.isHidden = cap.hint == nil
        iconView.image = cap.icon
        iconView.isHidden = cap.icon == nil
        accessibilityLabel = cap.accessibilityLabel
        twoSymbol = cap.top.map { ($0, cap.upperSymbols) }
        if let (top, upper) = twoSymbol, let bottom = cap.text {
            // The symbol a tap types is the large one; the other is the small one. A mark (the tutuq belgisi, a
            // quote) is a tiny glyph high in its box, so it is drawn larger and bold, in line with the letters.
            topLabel.attributedText = nil
            topLabel.font = KeyButton.symbolFont(top, size: cap.fontSize)
            titleLabel.font = KeyButton.symbolFont(bottom, size: cap.fontSize)
            titleLabel.adjustsFontSizeToFitWidth = false
            topLabel.text = top
            topLabel.isHidden = false
        } else {
            topLabel.isHidden = true
            titleLabel.adjustsFontSizeToFitWidth = true
        }
        applyColors()
        setNeedsLayout()
    }

    private static func symbolFont(_ glyph: String, size: CGFloat) -> UIFont {
        // A mark is larger but keeps the regular weight: the bold system font draws the tutuq belgisi as a
        // blunt bar.
        .systemFont(ofSize: GlyphKinds.isMark(glyph) ? size * GlyphKinds.markScale : size, weight: .regular)
    }

    /// Only frame, transform and alpha changes: nothing is allocated, so it can run on every move event.
    func setFlickProgress(_ progress: CGFloat) {
        guard progress != flickProgress else { return }
        let wasIdle = flickProgress == 0
        flickProgress = progress
        if progress == 0 {
            // Back to rest: the symbols return to where layout put them.
            titleLabel.transform = .identity
            topLabel.transform = .identity
            hintLabel.transform = .identity
            titleLabel.alpha = 1
            topLabel.alpha = 1
            hintLabel.alpha = 1
            hintLabel.textAlignment = hintCentered ? .center : .right
            applyColors()
            setNeedsLayout()
            return
        }
        if wasIdle { beginFlick() }
        layoutFlick()
    }

    /// The flick starts: the moving symbol takes the full colour (its alpha then rises with the drag).
    private func beginFlick() {
        let foreground = theme.foreground(for: key)
        if let (_, upper) = twoSymbol {
            (upper ? titleLabel : topLabel).textColor = foreground
        } else if hintLabel.text != nil {
            hintLabel.textColor = foreground
            hintLabel.textAlignment = .center
        }
    }

    private func layoutFlick() {
        let p = flickProgress
        let h = bounds.height
        let sink = h * KeyButton.flickSink * p
        if let (_, upper) = twoSymbol {
            let moving = upper ? titleLabel : topLabel
            let fading = upper ? topLabel : titleLabel
            let movingFrom = h * (upper ? 0.7 : 0.3)
            let fadingFrom = h * (upper ? 0.3 : 0.7)
            moving.center.y = movingFrom + (h * 0.5 - movingFrom) * p
            let ratio = KeyButton.flickGrowth
            let scale = 1 + (ratio - 1) * p
            moving.transform = CGAffineTransform(scaleX: scale, y: scale)
            moving.alpha = 0.6 + 0.4 * p
            fading.center.y = fadingFrom + (upper ? -sink : sink)
            fading.alpha = 1 - p
        } else if hintLabel.text != nil, !hintLabel.isHidden {
            // A letter with its corner symbol (the 11 inch layout): the symbol slides from the corner to the middle.
            let start = hintCentered
                ? CGPoint(x: bounds.midX, y: KeySizing.hintCenterFromTop + 0)
                : CGPoint(x: bounds.width - hintLabel.bounds.width / 2 - 3, y: 1 + hintLabel.bounds.height / 2)
            hintLabel.center = CGPoint(x: start.x + (bounds.width / 2 - start.x) * p,
                                       y: start.y + (h / 2 - start.y) * p)
            let letter = titleLabel.font.pointSize
            let scale = 1 + (letter / max(hintLabel.font.pointSize, 1) - 1) * p
            hintLabel.transform = CGAffineTransform(scaleX: scale, y: scale)
            hintLabel.alpha = 0.6 + 0.4 * p
            titleLabel.center.y = (lowersLetter ? h * 0.7 : h / 2) + sink
            titleLabel.alpha = 1 - p
        }
    }

    /// How far (as a share of the key height) the symbol a flick leaves behind sinks while it fades.
    private static let flickSink: CGFloat = 0.25
    /// Both symbols of a two-symbol key are the same size, so the one a flick types keeps its size on the way to the middle.
    private static let flickGrowth: CGFloat = 1

    /// The digit or symbol over a letter of the 11 inch layout sits in the middle above the letter, like the system's;
    /// the phone keeps it in the corner. The space bar's language code stays in its corner.
    /// Every letter of the 11 inch layout sits lower (70% of the key's height), with or without a digit over it.
    private var lowersLetter: Bool { screenClass == .medium && key.kind == .letter }

    private var hintCentered: Bool { screenClass.isTablet && key.kind != .space }

    func setPressed(_ pressed: Bool) {
        guard pressed != isPressed else { return }
        isPressed = pressed
        applyColors()
    }

    func setLatched(_ latched: Bool) {
        guard latched != isLatched else { return }
        isLatched = latched
        applyColors()
    }

    private func applyColors() {
        let down = isPressed || isLatched
        // A flat key has no cap surface until it is pressed.
        backgroundColor = key.flat && !down
            ? .clear
            : theme.background(for: key, isPressed: down)
        let foreground = theme.foreground(for: key)
        titleLabel.textColor = key.kind == .space ? theme.secondaryText : foreground
        if let (_, upper) = twoSymbol {
            // At rest both symbols are drawn in full colour, like the system's; a manual Shift dims the lower one.
            topLabel.textColor = foreground
            titleLabel.textColor = upper ? theme.secondaryText : foreground
        }
        hintLabel.textColor = theme.secondaryText
        iconView.tintColor = foreground
        layer.shadowColor = key.flat ? UIColor.clear.cgColor : theme.shadow.cgColor
    }

    // MARK: - Layout

    override func layoutSubviews() {
        super.layoutSubviews()
        titleLabel.frame = bounds
        if lowersLetter {
            // Under the centred digit the letter sits lower, as on the system keyboard (70% of the key's height).
            let height = ceil(titleLabel.font.lineHeight)
            titleLabel.frame = CGRect(x: 0, y: bounds.height * 0.7 - height / 2, width: bounds.width, height: height)
        }
        if twoSymbol != nil {
            // The upper symbol sits at 30% of the key's height, the lower one at 70%.
            let topHeight = ceil(topLabel.font.lineHeight)
            let bottomHeight = ceil(titleLabel.font.lineHeight)
            topLabel.frame = CGRect(x: 0, y: bounds.height * 0.3 - topHeight / 2, width: bounds.width, height: topHeight)
            titleLabel.frame = CGRect(x: 0, y: bounds.height * 0.7 - bottomHeight / 2, width: bounds.width, height: bottomHeight)
        }
        if key.kind == .enter {
            fitEnterTitle()
        }
        iconView.frame = bounds.insetBy(dx: bounds.width * 0.25,
                                        dy: bounds.height * 0.25)
        if screenClass.isTablet, KeySizing.isCornerKey(key.kind) { layoutInCorner() }
        // The corner hint scales with the key and hugs its corner, so it stays clear
        // of the letter in the middle.
        let hintFont = hintLabel.font.pointSize
        let hintWidth: CGFloat = hintFont * 1.8
        let hintHeight: CGFloat = ceil(hintFont * 1.25)
        if key.kind == .space {
            // The language code of an iPad's space bar: small and dim in the bottom right corner.
            hintLabel.frame = CGRect(x: bounds.width - hintWidth - 8,
                                     y: bounds.height - hintHeight - 5,
                                     width: hintWidth,
                                     height: hintHeight)
        } else if hintCentered {
            hintLabel.textAlignment = .center
            hintLabel.frame = CGRect(x: 0, y: KeySizing.hintCenterFromTop - hintHeight / 2, width: bounds.width, height: hintHeight)
        } else {
            hintLabel.frame = CGRect(x: bounds.width - hintWidth - 3,
                                     y: 1,
                                     width: hintWidth,
                                     height: hintHeight)
        }
        if flickProgress > 0 { layoutFlick() }
    }

    /// A function key of an iPad: the glyph (or the short title) sits at the bottom of the cap, on the side nearest the
    /// edge of the keyboard (left half: left; right half: right). Measured on the system keyboard.
    private func layoutInCorner() {
        let inset = KeySizing.cornerInset(screen: screenClass)
        let centerY = bounds.height - KeySizing.cornerBottom(screen: screenClass)
        let onLeft = (superview.map { center.x < $0.bounds.midX }) ?? true
        if !iconView.isHidden, let size = iconView.image?.size {
            let x = onLeft ? inset : bounds.width - inset - size.width
            iconView.frame = CGRect(x: x, y: centerY - size.height / 2, width: size.width, height: size.height)
        }
        if !titleLabel.isHidden {
            let height = ceil(titleLabel.font.lineHeight)
            titleLabel.textAlignment = onLeft ? .left : .right
            titleLabel.frame = CGRect(x: inset, y: centerY - height / 2, width: bounds.width - inset * 2, height: height)
        }
    }

    /// Measures the Enter title against the cap's actual, current width and
    /// shrinks the font until it is guaranteed to fit on one line (v1.3 fix —
    /// a long action title like "Подключиться" must never be truncated or
    /// spill into the Enter key's neighbour).
    private func fitEnterTitle() {
        guard let text = titleLabel.text, !text.isEmpty else { return }
        let availableWidth = bounds.width - Metrics.Layout.enterLabelInset * 2
        let size = FittingFontSize.fit(text,
                                       maxWidth: availableWidth,
                                       baseSize: designedFontSize,
                                       minimumSize: Metrics.Typography.enterMinimum,
                                       weight: .semibold)
        titleLabel.font = .systemFont(ofSize: size, weight: .semibold)
    }
}
