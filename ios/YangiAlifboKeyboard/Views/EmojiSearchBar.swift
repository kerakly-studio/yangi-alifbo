import UIKit

/// The emoji search strip above the letter keys: a close button, what is being typed and one
/// scrolling row of results. It only shows; the controller holds the query.
///
/// It lives inside `KeyboardView`, over the place of the toolbar and the suggestion strip, so the
/// key bubbles and palettes still come out on top of it. Where the place is too low for two lines,
/// everything shares one.
final class EmojiSearchBar: UIView {

    var onClose: (() -> Void)?
    var onPick: ((String) -> Void)?

    /// Below this there is no room for the search at all.
    static let minHeight: CGFloat = 40
    /// From this height on the query has a line of its own.
    private static let twoLineHeight: CGFloat = 76

    private enum Layout {
        static let fieldHeight: CGFloat = 36
        static let closeWidth: CGFloat = 44
        static let cellWidth: CGFloat = 46
        /// The query's share of the width when everything is on one line.
        static let oneLineFieldShare: CGFloat = 0.38
    }

    private static let cellID = "emoji.search.cell"

    private var theme: KeyboardTheme
    private var results: [String] = []
    private let closeButton = UIButton(type: .system)
    private let field = EmojiSearchFieldView()
    private let noteLabel = UILabel()
    private let flow = UICollectionViewFlowLayout()
    private lazy var list = UICollectionView(frame: .zero, collectionViewLayout: flow)

    init(theme: KeyboardTheme) {
        self.theme = theme
        super.init(frame: .zero)

        closeButton.setImage(UIImage(systemName: "xmark"), for: .normal)
        closeButton.accessibilityLabel = L10n.text("emoji.search.close")
        closeButton.addTarget(self, action: #selector(closeTapped), for: .touchUpInside)
        addSubview(closeButton)

        field.isUserInteractionEnabled = false
        addSubview(field)

        flow.scrollDirection = .horizontal
        flow.minimumLineSpacing = 0
        flow.minimumInteritemSpacing = 0
        list.backgroundColor = .clear
        list.showsHorizontalScrollIndicator = false
        list.delaysContentTouches = false
        list.isPrefetchingEnabled = false
        list.dataSource = self
        list.delegate = self
        list.register(ResultCell.self, forCellWithReuseIdentifier: Self.cellID)
        addSubview(list)

        noteLabel.font = .systemFont(ofSize: 14)
        noteLabel.textAlignment = .center
        noteLabel.adjustsFontSizeToFitWidth = true
        noteLabel.isUserInteractionEnabled = false
        addSubview(noteLabel)

        show(query: "", results: [], note: nil)
        apply(theme: theme)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    func apply(theme newTheme: KeyboardTheme) {
        theme = newTheme
        closeButton.tintColor = theme.text
        noteLabel.textColor = theme.secondaryText
        field.apply(theme: theme)
    }

    /// - Parameter note: written in place of the (empty) results.
    func show(query: String, results newResults: [String], note: String?) {
        field.show(query: query)
        noteLabel.text = note
        noteLabel.isHidden = note == nil
        results = newResults
        list.reloadData()
        list.setContentOffset(.zero, animated: false)
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        // Clear of the rounded corners of the keyboard's own chrome.
        let side: CGFloat = 6
        let resultsFrame: CGRect
        if bounds.height >= Self.twoLineHeight {
            closeButton.frame = CGRect(x: side, y: 4, width: Layout.closeWidth, height: Layout.fieldHeight)
            field.frame = CGRect(x: closeButton.frame.maxX, y: 4,
                                 width: bounds.width - closeButton.frame.maxX - side - 4, height: Layout.fieldHeight)
            let top = field.frame.maxY
            resultsFrame = CGRect(x: 0, y: top, width: bounds.width, height: bounds.height - top)
        } else {
            let height = min(bounds.height, Layout.fieldHeight)
            let y = ((bounds.height - height) / 2).rounded()
            closeButton.frame = CGRect(x: side, y: y, width: Layout.closeWidth - 8, height: height)
            field.frame = CGRect(x: closeButton.frame.maxX, y: y,
                                 width: (bounds.width * Layout.oneLineFieldShare).rounded(), height: height)
            let x = field.frame.maxX + 4
            resultsFrame = CGRect(x: x, y: 0, width: bounds.width - x, height: bounds.height)
        }
        noteLabel.frame = resultsFrame
        if list.frame != resultsFrame {
            list.frame = resultsFrame
            flow.invalidateLayout()
        }
    }

    @objc private func closeTapped() { onClose?() }

    // A touch between the parts must not travel on to the keyboard, which would take it for a key below.
    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {}
    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {}
    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {}
    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {}
}

extension EmojiSearchBar: UICollectionViewDataSource, UICollectionViewDelegateFlowLayout {

    func collectionView(_ collectionView: UICollectionView, numberOfItemsInSection section: Int) -> Int {
        results.count
    }

    func collectionView(_ collectionView: UICollectionView, cellForItemAt indexPath: IndexPath) -> UICollectionViewCell {
        let cell = collectionView.dequeueReusableCell(withReuseIdentifier: Self.cellID, for: indexPath) as! ResultCell
        cell.label.text = results[indexPath.item]
        return cell
    }

    func collectionView(_ collectionView: UICollectionView, layout: UICollectionViewLayout,
                        sizeForItemAt indexPath: IndexPath) -> CGSize {
        CGSize(width: Layout.cellWidth, height: collectionView.bounds.height)
    }

    func collectionView(_ collectionView: UICollectionView, didSelectItemAt indexPath: IndexPath) {
        guard results.indices.contains(indexPath.item) else { return }
        onPick?(results[indexPath.item])
    }
}

private final class ResultCell: UICollectionViewCell {
    let label = UILabel()

    override init(frame: CGRect) {
        super.init(frame: frame)
        label.font = .systemFont(ofSize: 28)
        label.textAlignment = .center
        contentView.addSubview(label)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func layoutSubviews() {
        super.layoutSubviews()
        label.frame = contentView.bounds
    }
}

/// The rounded field with a magnifying glass: the way into the search at the top of the panel, and
/// what shows the query once the search is open. One look, so it stays in place.
final class EmojiSearchFieldView: UIView {

    static let height: CGFloat = 36

    private let icon = UIImageView(image: UIImage(systemName: "magnifyingglass"))
    private let label = UILabel()
    private var theme: KeyboardTheme?
    private var query = ""

    init() {
        super.init(frame: .zero)
        layer.cornerRadius = 10
        layer.cornerCurve = .continuous
        icon.contentMode = .center
        addSubview(icon)
        label.font = .systemFont(ofSize: 16)
        // The end of a long query is what is being typed.
        label.lineBreakMode = .byTruncatingHead
        addSubview(label)
        isAccessibilityElement = true
        accessibilityLabel = L10n.text("emoji.search")
        show(query: "")
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    func apply(theme newTheme: KeyboardTheme) {
        theme = newTheme
        backgroundColor = newTheme.specialKeyBackground
        icon.tintColor = newTheme.secondaryText
        label.textColor = query.isEmpty ? newTheme.secondaryText : newTheme.text
    }

    func show(query newQuery: String) {
        query = newQuery
        // A thin bar for the caret.
        label.text = query.isEmpty ? L10n.text("emoji.search") : query.lowercased() + "|"
        if let theme { apply(theme: theme) }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        icon.frame = CGRect(x: 8, y: 0, width: 20, height: bounds.height)
        label.frame = CGRect(x: 34, y: 0, width: max(bounds.width - 40, 0), height: bounds.height)
    }
}
