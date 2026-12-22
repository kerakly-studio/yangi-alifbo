import UIKit

/// The list shown when the globe key is held and more than one language is
/// enabled (spec §5a). The last row hands over to another system keyboard.
///
/// Unlike the caps, this overlay handles its own touches: it sits above
/// `KeyboardView`, so it swallows everything behind it while it is open.
final class LanguagePickerView: UIView {

    var onSelect: ((KeyboardLanguage) -> Void)?
    var onOtherKeyboard: (() -> Void)?
    var onDismiss: (() -> Void)?

    private enum Row {
        static let height: CGFloat = 44
        static let maxWidth: CGFloat = 320
        static let horizontalMargin: CGFloat = 24
        static let cardPadding: CGFloat = 6
        static let cornerRadius: CGFloat = 14
    }

    private let languages: [KeyboardLanguage]
    private let backdrop = UIButton(type: .custom)
    private let card = UIView()
    private var buttons: [UIButton] = []

    init(languages: [KeyboardLanguage], active: KeyboardLanguage, theme: KeyboardTheme) {
        self.languages = languages
        super.init(frame: .zero)

        backdrop.backgroundColor = UIColor.black.withAlphaComponent(0.25)
        backdrop.addTarget(self, action: #selector(backdropTapped), for: .touchUpInside)
        addSubview(backdrop)

        card.backgroundColor = theme.popupBackground
        card.layer.cornerRadius = Row.cornerRadius
        card.layer.cornerCurve = .continuous
        card.layer.shadowColor = theme.shadow.cgColor
        card.layer.shadowOffset = CGSize(width: 0, height: 2)
        card.layer.shadowRadius = 8
        card.layer.shadowOpacity = 1
        addSubview(card)

        for (index, language) in languages.enumerated() {
            let isActive = language == active
            let title = "\(L10n.text(language.titleKey))  ·  \(language.code)"
            let button = makeButton(title: title,
                                    theme: theme,
                                    isHighlighted: isActive,
                                    tag: index,
                                    action: #selector(languageTapped(_:)))
            card.addSubview(button)
            buttons.append(button)
        }

        let other = makeButton(title: L10n.text("language.other_keyboard"),
                               theme: theme,
                               isHighlighted: false,
                               tag: languages.count,
                               action: #selector(otherTapped))
        other.setTitleColor(theme.accent, for: .normal)
        card.addSubview(other)
        buttons.append(other)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    private func makeButton(title: String,
                            theme: KeyboardTheme,
                            isHighlighted: Bool,
                            tag: Int,
                            action: Selector) -> UIButton {
        let button = UIButton(type: .system)
        button.setTitle(title, for: .normal)
        button.setTitleColor(theme.text, for: .normal)
        button.titleLabel?.font = .systemFont(ofSize: 16,
                                              weight: isHighlighted ? .semibold : .regular)
        button.contentHorizontalAlignment = .leading
        button.contentEdgeInsets = UIEdgeInsets(top: 0, left: 14, bottom: 0, right: 14)
        button.backgroundColor = isHighlighted
            ? theme.popupSelection.withAlphaComponent(0.18)
            : .clear
        button.layer.cornerRadius = 8
        button.layer.cornerCurve = .continuous
        button.tag = tag
        button.addTarget(self, action: action, for: .touchUpInside)
        return button
    }

    // MARK: - Actions

    @objc private func languageTapped(_ sender: UIButton) {
        guard languages.indices.contains(sender.tag) else { return }
        onSelect?(languages[sender.tag])
    }

    @objc private func otherTapped() {
        onOtherKeyboard?()
    }

    @objc private func backdropTapped() {
        onDismiss?()
    }

    // MARK: - Layout

    override func layoutSubviews() {
        super.layoutSubviews()
        backdrop.frame = bounds
        let width = min(bounds.width - Row.horizontalMargin * 2, Row.maxWidth)
        let height = min(
            CGFloat(buttons.count) * Row.height + Row.cardPadding * 2,
            max(bounds.height - 8, Row.height)
        )
        card.frame = CGRect(x: (bounds.width - width) / 2,
                            y: (bounds.height - height) / 2,
                            width: width,
                            height: height)
        let rowHeight = buttons.isEmpty
            ? Row.height
            : (card.bounds.height - Row.cardPadding * 2) / CGFloat(buttons.count)
        for (index, button) in buttons.enumerated() {
            button.frame = CGRect(x: Row.cardPadding,
                                  y: Row.cardPadding + CGFloat(index) * rowHeight,
                                  width: card.bounds.width - Row.cardPadding * 2,
                                  height: rowHeight)
        }
    }
}
