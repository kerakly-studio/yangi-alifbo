import UIKit

/// The clipboard panel (v1.3): recent copies, newest first, pinned ones on top.
///
/// Tap inserts, long press reveals pin / delete for that row. Unlike the key
/// grid this is an ordinary vertical list, so a `UIStackView` inside a
/// `UIScrollView` is the right tool — no weights, no frame maths.
final class ClipboardPanelView: UIView {

    var onInsert: ((ClipboardEntry) -> Void)?
    var onTogglePin: ((ClipboardEntry) -> Void)?
    var onDelete: ((ClipboardEntry) -> Void)?
    var onClear: (() -> Void)?
    var onDismiss: (() -> Void)?

    private enum Row {
        static let height: CGFloat = 46
        static let header: CGFloat = 40
        static let inset: CGFloat = 10
        static let cornerRadius: CGFloat = 10
    }

    private let theme: KeyboardTheme
    private let hasFullAccess: Bool
    private var entries: [ClipboardEntry] = []
    private var expandedID: UUID?

    private let header = UILabel()
    private let closeButton = UIButton(type: .system)
    private let clearButton = UIButton(type: .system)
    private let scrollView = UIScrollView()
    private let stack = UIStackView()
    private let emptyLabel = UILabel()

    /// Entries side by side (`PanelMetrics.clipboardColumns`): one on a phone, two on an iPad.
    private let columns: Int

    init(entries: [ClipboardEntry], theme: KeyboardTheme, hasFullAccess: Bool, columns: Int = 1) {
        self.columns = max(columns, 1)
        self.theme = theme
        self.hasFullAccess = hasFullAccess
        self.entries = entries
        super.init(frame: .zero)
        // Transparent: the key rows underneath are hidden while the panel is open
        // (`KeyboardView.setKeyRowsHidden`), so the keyboard's own background (the
        // system material or a custom photo) shows through like it does for keys.
        backgroundColor = .clear

        header.text = L10n.text("clipboard.title")
        header.font = .systemFont(ofSize: 14, weight: .semibold)
        header.textColor = theme.secondaryText
        addSubview(header)

        configure(closeButton, title: L10n.text("clipboard.close"), action: #selector(dismissTapped))
        configure(clearButton, title: L10n.text("clipboard.clear"), action: #selector(clearTapped))
        clearButton.setTitleColor(theme.accent, for: .normal)

        stack.axis = .vertical
        stack.spacing = 4
        stack.translatesAutoresizingMaskIntoConstraints = false
        scrollView.addSubview(stack)
        addSubview(scrollView)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: scrollView.leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: scrollView.trailingAnchor),
            stack.topAnchor.constraint(equalTo: scrollView.topAnchor),
            stack.bottomAnchor.constraint(equalTo: scrollView.bottomAnchor),
            stack.widthAnchor.constraint(equalTo: scrollView.widthAnchor)
        ])

        emptyLabel.numberOfLines = 0
        emptyLabel.textAlignment = .center
        emptyLabel.font = .systemFont(ofSize: 14)
        emptyLabel.textColor = theme.secondaryText
        addSubview(emptyLabel)

        rebuildRows()
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    func reload(entries newValue: [ClipboardEntry]) {
        entries = newValue
        expandedID = nil
        rebuildRows()
    }

    private func configure(_ button: UIButton, title: String, action: Selector) {
        button.setTitle(title, for: .normal)
        button.setTitleColor(theme.text, for: .normal)
        button.titleLabel?.font = .systemFont(ofSize: 14, weight: .medium)
        button.addTarget(self, action: action, for: .touchUpInside)
        addSubview(button)
    }

    // MARK: - Rows

    private func rebuildRows() {
        stack.arrangedSubviews.forEach { $0.removeFromSuperview() }
        let showsList = hasFullAccess && !entries.isEmpty
        scrollView.isHidden = !showsList
        clearButton.isHidden = !showsList
        emptyLabel.isHidden = showsList
        emptyLabel.text = hasFullAccess
            ? L10n.text("clipboard.empty")
            : L10n.text("clipboard.no.access")
        guard showsList else { return }
        if columns <= 1 {
            for (index, entry) in entries.enumerated() {
                stack.addArrangedSubview(makeRow(for: entry, index: index))
            }
            return
        }
        var index = 0
        while index < entries.count {
            let line = UIStackView()
            line.axis = .horizontal
            line.distribution = .fillEqually
            line.spacing = 4
            for column in 0..<columns {
                if index + column < entries.count {
                    line.addArrangedSubview(makeRow(for: entries[index + column], index: index + column))
                } else {
                    // The last line may be short: the spare cells keep its entries as wide as the others.
                    line.addArrangedSubview(UIView())
                }
            }
            stack.addArrangedSubview(line)
            index += columns
        }
    }

    private func makeRow(for entry: ClipboardEntry, index: Int) -> UIView {
        let container = UIView()
        container.backgroundColor = theme.keyBackground
        container.layer.cornerRadius = Row.cornerRadius
        container.layer.cornerCurve = .continuous
        container.tag = index
        container.heightAnchor.constraint(equalToConstant: Row.height).isActive = true

        let main = UIButton(type: .system)
        main.setTitle((entry.isPinned ? "📌  " : "") + entry.preview, for: .normal)
        main.setTitleColor(theme.text, for: .normal)
        main.titleLabel?.font = .systemFont(ofSize: 15)
        main.titleLabel?.lineBreakMode = .byTruncatingTail
        main.contentHorizontalAlignment = .leading
        main.contentEdgeInsets = UIEdgeInsets(top: 0, left: 12, bottom: 0, right: 12)
        main.tag = index
        main.addTarget(self, action: #selector(rowTapped(_:)), for: .touchUpInside)
        main.translatesAutoresizingMaskIntoConstraints = false
        container.addSubview(main)

        let longPress = UILongPressGestureRecognizer(target: self,
                                                     action: #selector(rowLongPressed(_:)))
        container.addGestureRecognizer(longPress)

        var trailing = container.trailingAnchor
        if expandedID == entry.id {
            let delete = makeAction(symbol: "trash",
                                    tint: .systemRed,
                                    index: index,
                                    action: #selector(deleteTapped(_:)))
            let pin = makeAction(symbol: entry.isPinned ? "pin.slash" : "pin",
                                 tint: theme.accent,
                                 index: index,
                                 action: #selector(pinTapped(_:)))
            container.addSubview(delete)
            container.addSubview(pin)
            NSLayoutConstraint.activate([
                delete.trailingAnchor.constraint(equalTo: container.trailingAnchor, constant: -8),
                delete.centerYAnchor.constraint(equalTo: container.centerYAnchor),
                delete.widthAnchor.constraint(equalToConstant: 36),
                pin.trailingAnchor.constraint(equalTo: delete.leadingAnchor, constant: -4),
                pin.centerYAnchor.constraint(equalTo: container.centerYAnchor),
                pin.widthAnchor.constraint(equalToConstant: 36)
            ])
            trailing = pin.leadingAnchor
        }
        NSLayoutConstraint.activate([
            main.leadingAnchor.constraint(equalTo: container.leadingAnchor),
            main.topAnchor.constraint(equalTo: container.topAnchor),
            main.bottomAnchor.constraint(equalTo: container.bottomAnchor),
            main.trailingAnchor.constraint(equalTo: trailing)
        ])
        return container
    }

    private func makeAction(symbol: String, tint: UIColor, index: Int, action: Selector) -> UIButton {
        let button = UIButton(type: .system)
        button.setImage(UIImage(systemName: symbol), for: .normal)
        button.tintColor = tint
        button.tag = index
        button.translatesAutoresizingMaskIntoConstraints = false
        button.addTarget(self, action: action, for: .touchUpInside)
        return button
    }

    // MARK: - Actions

    private func entry(at index: Int) -> ClipboardEntry? {
        entries.indices.contains(index) ? entries[index] : nil
    }

    @objc private func rowTapped(_ sender: UIButton) {
        guard let entry = entry(at: sender.tag) else { return }
        onInsert?(entry)
    }

    @objc private func rowLongPressed(_ recognizer: UILongPressGestureRecognizer) {
        guard recognizer.state == .began,
              let index = recognizer.view?.tag,
              let entry = entry(at: index) else { return }
        expandedID = (expandedID == entry.id) ? nil : entry.id
        rebuildRows()
    }

    @objc private func pinTapped(_ sender: UIButton) {
        guard let entry = entry(at: sender.tag) else { return }
        onTogglePin?(entry)
    }

    @objc private func deleteTapped(_ sender: UIButton) {
        guard let entry = entry(at: sender.tag) else { return }
        onDelete?(entry)
    }

    @objc private func clearTapped() {
        onClear?()
    }

    @objc private func dismissTapped() {
        onDismiss?()
    }

    // MARK: - Layout

    override func layoutSubviews() {
        super.layoutSubviews()
        let inset = Row.inset
        header.frame = CGRect(x: inset, y: 6, width: bounds.width / 2, height: Row.header - 12)
        let buttonWidth: CGFloat = 86
        closeButton.frame = CGRect(x: bounds.width - buttonWidth - inset, y: 4,
                                   width: buttonWidth, height: Row.header - 8)
        clearButton.frame = CGRect(x: bounds.width - buttonWidth * 2 - inset, y: 4,
                                   width: buttonWidth, height: Row.header - 8)
        let listTop = Row.header
        scrollView.frame = CGRect(x: inset, y: listTop,
                                  width: bounds.width - inset * 2,
                                  height: max(bounds.height - listTop - inset, 0))
        emptyLabel.frame = scrollView.frame.insetBy(dx: 16, dy: 8)
    }
}
