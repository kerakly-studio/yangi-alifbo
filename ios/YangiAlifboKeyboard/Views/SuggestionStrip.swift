import UIKit

/// The three suggestion slots above the toolbar (phone) or above the keys (iPad, within the width of the
/// centred plate, under the system's shortcut bar), the best word in the middle. While suggestions are switched on the strip keeps its height even when it has nothing to offer,
/// so the keyboard never changes size from one field or language to another.
final class SuggestionStrip: UIView {

    /// Implemented by the controller: slot 0, 1 or 2 was tapped.
    var onPick: ((Int) -> Void)?

    /// The strip takes its height and is drawn.
    var isActive = false {
        didSet {
            guard isActive != oldValue else { return }
            isHidden = !isActive
        }
    }

    /// Room kept free at both ends: the voice key sits laid over the right one, and the same room on the left keeps
    /// the three slots in the middle of the bar.
    var sideReserve: CGFloat = 0 {
        didSet { if sideReserve != oldValue { setNeedsLayout() } }
    }

    /// Over the toolbar: a slot with nothing in it gives its room to the others, so a long phrase in the middle is
    /// not cut short.
    var sharesEmptySlots = false

    private(set) var bar = SuggestionBar.empty
    private let buttons: [UIButton] = (0..<SuggestionBar.slotCount).map { _ in UIButton(type: .custom) }
    private let dividers: [UIView] = (1..<SuggestionBar.slotCount).map { _ in UIView() }
    private var theme: KeyboardTheme

    init(theme: KeyboardTheme) {
        self.theme = theme
        super.init(frame: .zero)
        backgroundColor = .clear
        isHidden = true
        dividers.forEach { divider in
            divider.isUserInteractionEnabled = false
            addSubview(divider)
        }
        for (slot, button) in buttons.enumerated() {
            button.tag = slot
            button.titleLabel?.lineBreakMode = .byTruncatingMiddle
            button.titleLabel?.adjustsFontSizeToFitWidth = true
            button.titleLabel?.minimumScaleFactor = 0.8
            button.contentEdgeInsets = UIEdgeInsets(top: 0, left: 6, bottom: 0, right: 6)
            button.addTarget(self, action: #selector(handleTap(_:)), for: .touchUpInside)
            button.addTarget(self, action: #selector(highlight(_:)), for: [.touchDown, .touchDragEnter])
            button.addTarget(self, action: #selector(unhighlight(_:)),
                             for: [.touchUpInside, .touchUpOutside, .touchCancel, .touchDragExit])
            button.layer.cornerRadius = 5
            addSubview(button)
        }
        render()
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    func show(_ newBar: SuggestionBar) {
        guard newBar != bar else { return }
        bar = newBar
        render()
        if sharesEmptySlots { setNeedsLayout() }
    }

    func apply(theme newTheme: KeyboardTheme) {
        theme = newTheme
        render()
    }

    /// The spelling as typed, and the one to take back, stand in quotes.
    static func title(of suggestion: Suggestion) -> String {
        switch suggestion.kind {
        case .typed, .revert: return "«\(suggestion.text)»"
        case .word, .correction, .abbreviation, .calculator, .source: return suggestion.text
        }
    }

    private func render() {
        for (slot, button) in buttons.enumerated() {
            let suggestion = bar.slots[slot]
            let bold = slot == 1 && bar.emphasised
            button.isAccessibilityElement = suggestion != nil
            // The iPad's system keyboard writes its suggestions a size up.
            let size: CGFloat = traitCollection.userInterfaceIdiom == .pad ? 19 : 17
            button.titleLabel?.font = .systemFont(ofSize: size, weight: bold ? .semibold : .regular)
            button.setTitle(suggestion.map(SuggestionStrip.title), for: .normal)
            button.setTitleColor(theme.text, for: .normal)
            button.accessibilityLabel = suggestion?.text
            button.backgroundColor = .clear
        }
        dividers.forEach {
            $0.backgroundColor = theme.secondaryText.withAlphaComponent(0.35)
            $0.isHidden = bar.isEmpty
        }
    }

    @objc private func handleTap(_ sender: UIButton) {
        guard bar.slots[sender.tag] != nil else { return }
        onPick?(sender.tag)
    }

    @objc private func highlight(_ sender: UIButton) {
        guard bar.slots[sender.tag] != nil else { return }
        sender.backgroundColor = theme.keyBackground.withAlphaComponent(0.7)
    }

    @objc private func unhighlight(_ sender: UIButton) {
        sender.backgroundColor = .clear
    }

    // A touch between the slots must not travel on to the keyboard, which would take it for a key below.
    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {}
    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {}
    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {}
    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {}

    override func traitCollectionDidChange(_ previous: UITraitCollection?) {
        super.traitCollectionDidChange(previous)
        if previous?.userInterfaceIdiom != traitCollection.userInterfaceIdiom { render() }
    }

    /// The share of the width each slot takes: equal thirds; over the toolbar with no right slot, a third and two thirds.
    private var shares: [CGFloat] {
        if sharesEmptySlots, bar.right == nil, bar.middle != nil { return [0.34, 0.66, 0] }
        return Array(repeating: 1 / CGFloat(buttons.count), count: buttons.count)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        var x: CGFloat = sideReserve
        var edges: [CGFloat] = []
        let usable = max(bounds.width - 2 * sideReserve, 0)
        for (slot, share) in shares.enumerated() {
            let width = usable * share
            buttons[slot].frame = CGRect(x: x.rounded(), y: 0, width: width.rounded(), height: bounds.height)
                .insetBy(dx: 2, dy: 3)
            buttons[slot].isHidden = share == 0
            x += width
            edges.append(x)
        }
        for (index, divider) in dividers.enumerated() {
            divider.frame = CGRect(x: edges[index].rounded(), y: (bounds.height - 20) / 2, width: 1, height: 20)
            divider.isHidden = bar.isEmpty || shares[index + 1] == 0
        }
    }
}
