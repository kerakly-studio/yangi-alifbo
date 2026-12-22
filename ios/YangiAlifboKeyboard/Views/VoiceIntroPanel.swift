#if VOICE
import UIKit

/// Shown over the keyboard when 🎤 is tapped with no session open: why the app has to be opened, once, before
/// the keyboard can dictate.
final class VoiceIntroPanel: UIView {

    /// "Boshlash"; the flag is the "don't show again" box.
    var onStart: ((_ skipNextTime: Bool) -> Void)?
    var onClose: (() -> Void)?

    private let skipBox = UIButton(type: .system)
    private let start = UIButton(type: .system)
    private let close = UIButton(type: .system)
    private var labels: [UILabel] = []
    /// Ticked from the start: explained once, the next tap goes straight to the app.
    private var skips = true { didSet { renderSkipBox() } }

    init(theme: KeyboardTheme, minutes: Int) {
        super.init(frame: .zero)

        let title = label(L10n.text("voice.intro.title"), font: .systemFont(ofSize: 17, weight: .semibold))
        title.accessibilityTraits = .header
        // One line, smaller if it has to be: the Russian title does not fit at full size.
        title.numberOfLines = 1
        title.adjustsFontSizeToFitWidth = true
        title.minimumScaleFactor = 0.7
        let note = label(L10n.text("voice.intro.note", minutes), font: .systemFont(ofSize: 14))
        labels = [title, note]

        skipBox.setTitle(" " + L10n.text("voice.intro.skip"), for: .normal)
        skipBox.titleLabel?.font = .systemFont(ofSize: 14)
        skipBox.addTarget(self, action: #selector(skipTapped), for: .touchUpInside)
        renderSkipBox()

        start.setTitle(L10n.text("voice.intro.start"), for: .normal)
        start.titleLabel?.font = .systemFont(ofSize: 17, weight: .semibold)
        start.layer.cornerRadius = 10
        start.addTarget(self, action: #selector(startTapped), for: .touchUpInside)

        close.setImage(UIImage(systemName: "xmark",
                               withConfiguration: UIImage.SymbolConfiguration(pointSize: 17, weight: .semibold)), for: .normal)
        close.accessibilityLabel = L10n.text("voice.intro.close")
        close.addTarget(self, action: #selector(closeTapped), for: .touchUpInside)

        apply(theme: theme)

        let stack = UIStackView(arrangedSubviews: [title, note, skipBox, start])
        stack.axis = .vertical
        stack.spacing = 8
        stack.setCustomSpacing(4, after: note)

        // A phone in landscape leaves little height: the text scrolls there.
        let scroll = UIScrollView()
        scroll.addSubview(stack)
        addSubview(scroll)
        addSubview(close)
        [scroll, stack, close].forEach { $0.translatesAutoresizingMaskIntoConstraints = false }

        let centred = stack.centerYAnchor.constraint(equalTo: scroll.frameLayoutGuide.centerYAnchor)
        centred.priority = .defaultLow
        let wide = stack.widthAnchor.constraint(equalTo: scroll.frameLayoutGuide.widthAnchor, constant: -48)
        wide.priority = .defaultHigh
        NSLayoutConstraint.activate([
            scroll.topAnchor.constraint(equalTo: topAnchor),
            scroll.bottomAnchor.constraint(equalTo: bottomAnchor),
            scroll.leadingAnchor.constraint(equalTo: leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: trailingAnchor),
            stack.topAnchor.constraint(greaterThanOrEqualTo: scroll.contentLayoutGuide.topAnchor, constant: 36),
            stack.bottomAnchor.constraint(lessThanOrEqualTo: scroll.contentLayoutGuide.bottomAnchor, constant: -8),
            scroll.contentLayoutGuide.widthAnchor.constraint(equalTo: scroll.frameLayoutGuide.widthAnchor),
            scroll.contentLayoutGuide.heightAnchor.constraint(greaterThanOrEqualTo: scroll.frameLayoutGuide.heightAnchor),
            stack.centerXAnchor.constraint(equalTo: scroll.frameLayoutGuide.centerXAnchor),
            stack.widthAnchor.constraint(lessThanOrEqualToConstant: 420),
            wide, centred,
            start.heightAnchor.constraint(equalToConstant: 44),
            skipBox.heightAnchor.constraint(equalToConstant: 36),
            close.topAnchor.constraint(equalTo: topAnchor),
            close.trailingAnchor.constraint(equalTo: trailingAnchor),
            close.widthAnchor.constraint(equalToConstant: 44),
            close.heightAnchor.constraint(equalToConstant: 44)
        ])
    }

    required init?(coder: NSCoder) { nil }

    /// Also when light and dark change while the panel is open.
    func apply(theme: KeyboardTheme) {
        labels.forEach { $0.textColor = theme.text }
        skipBox.tintColor = theme.accent
        skipBox.setTitleColor(theme.text, for: .normal)
        start.setTitleColor(theme.accentText, for: .normal)
        start.backgroundColor = theme.accent
        close.tintColor = theme.secondaryText
    }

    private func label(_ text: String, font: UIFont) -> UILabel {
        let label = UILabel()
        label.text = text
        label.font = font
        label.textAlignment = .center
        label.numberOfLines = 0
        return label
    }

    private func renderSkipBox() {
        skipBox.setImage(UIImage(systemName: skips ? "checkmark.square.fill" : "square"), for: .normal)
        skipBox.accessibilityTraits = skips ? [.button, .selected] : .button
    }

    @objc private func skipTapped() { skips.toggle() }
    @objc private func startTapped() { onStart?(skips) }
    @objc private func closeTapped() { onClose?() }
}
#endif
