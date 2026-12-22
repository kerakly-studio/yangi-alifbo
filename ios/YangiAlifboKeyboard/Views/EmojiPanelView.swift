import UIKit

/// The emoji panel, shown in place of the whole keyboard: the search field on top, a
/// scrolling grid of every emoji by category and, along the bottom, `ABC`, one button per
/// category and backspace. Only the cells on screen exist (`UICollectionView` reuses them) and a
/// cell is one `UILabel`, so no bitmaps are kept. Tapping types the emoji and the panel
/// stays open.
final class EmojiPanelView: UIView {

    var onInsert: ((String) -> Void)?
    var onBackspace: (() -> Void)?
    var onBackspaceEnded: (() -> Void)?
    var onAbc: (() -> Void)?
    var onSearch: (() -> Void)?
    var onFeedback: (() -> Void)?

    private enum Layout {
        static let headerHeight: CGFloat = 30
        static let barHeight: CGFloat = 44
        static let minColumns = 6
        static let backspaceDelay: TimeInterval = 0.45
        static let backspaceInterval: TimeInterval = 0.05
    }

    private static let cellID = "emoji.cell"
    private static let headerID = "emoji.header"

    private let theme: KeyboardTheme
    private let store: EmojiStore
    private var sections: [EmojiData.Section] = []
    private var recents: [String] = []
    private let flow = UICollectionViewFlowLayout()
    private lazy var grid = UICollectionView(frame: .zero, collectionViewLayout: flow)
    private let bar = UIStackView()
    private let searchField = EmojiSearchFieldView()

    /// Off on a page that cannot search.
    var showsSearch = true {
        didSet {
            searchField.isHidden = !showsSearch
            setNeedsLayout()
        }
    }
    private var categoryButtons: [EmojiCategory: UIButton] = [:]
    private var activeCategory: EmojiCategory?
    private var popup: EmojiSkinPopupView?
    private var popupTarget: Emoji?
    private var popupSlid = false
    private var backspaceTimer: Timer?
    private var columns = 8
    private var pendingStart = true

    /// An iPad panel has bigger cells (`PanelMetrics`).
    private let tablet: Bool
    private var cellWidth: CGFloat { PanelMetrics.emojiCellWidth(tablet: tablet) }
    private var cellHeight: CGFloat { PanelMetrics.emojiCellHeight(tablet: tablet) }

    init(theme: KeyboardTheme, store: EmojiStore = .shared, tablet: Bool = false) {
        self.tablet = tablet
        self.theme = theme
        self.store = store
        super.init(frame: .zero)
        backgroundColor = .clear

        flow.minimumInteritemSpacing = 0
        flow.minimumLineSpacing = 0
        grid.backgroundColor = .clear
        grid.dataSource = self
        grid.delegate = self
        grid.alwaysBounceVertical = true
        // No cells prepared ahead of the screen: each one holds a bitmap of its emoji.
        grid.isPrefetchingEnabled = false
        grid.showsVerticalScrollIndicator = false
        grid.register(EmojiCell.self, forCellWithReuseIdentifier: Self.cellID)
        grid.register(EmojiHeaderView.self,
                      forSupplementaryViewOfKind: UICollectionView.elementKindSectionHeader,
                      withReuseIdentifier: Self.headerID)
        addSubview(grid)

        let press = UILongPressGestureRecognizer(target: self, action: #selector(longPressed(_:)))
        press.minimumPressDuration = 0.35
        grid.addGestureRecognizer(press)

        searchField.apply(theme: theme)
        searchField.accessibilityTraits = .button
        searchField.addGestureRecognizer(UITapGestureRecognizer(target: self, action: #selector(searchTapped)))
        addSubview(searchField)

        buildBar()
        addSubview(bar)
        reloadRecents()
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    deinit { backspaceTimer?.invalidate() }

    // MARK: - Content

    /// Gives the panel the filtered list (nil while it is still loading).
    func setData(_ data: EmojiData?) {
        // The first time the list arrives the panel opens on its first category; a later
        // reload (the list finished loading while the panel was open) keeps the scroll.
        if sections.isEmpty { pendingStart = true }
        sections = data?.sections ?? []
        for (category, button) in categoryButtons {
            button.isHidden = category != .recents && !sections.contains { $0.category == category }
        }
        grid.reloadData()
        setNeedsLayout()
    }

    /// Re-reads what was used last (the panel is opened at its first category).
    func reloadRecents() {
        recents = store.recents.list
        grid.reloadData()
    }

    private var hasRecents: Bool { !recents.isEmpty }

    /// With nothing used yet the empty "recent" section is skipped: open on the faces.
    private func scrollToStart() {
        grid.setContentOffset(.zero, animated: false)
        if !hasRecents, let first = sections.first { jump(to: first.category, animated: false) }
    }

    // MARK: - Layout

    override func layoutSubviews() {
        super.layoutSubviews()
        let barFrame = CGRect(x: 0, y: bounds.height - Layout.barHeight, width: bounds.width, height: Layout.barHeight)
        bar.frame = barFrame
        searchField.frame = CGRect(x: 6, y: 4, width: max(bounds.width - 12, 0), height: EmojiSearchFieldView.height)
        let top = showsSearch ? PanelMetrics.emojiFieldRow : 0
        grid.frame = CGRect(x: 0, y: top, width: bounds.width, height: max(barFrame.minY - top, 0))
        let newColumns = PanelMetrics.emojiColumns(width: bounds.width, cellWidth: cellWidth, minimum: Layout.minColumns)
        if newColumns != columns {
            columns = newColumns
            flow.invalidateLayout()
        }
        if pendingStart, grid.bounds.height > 0, !sections.isEmpty {
            pendingStart = false
            grid.layoutIfNeeded()
            scrollToStart()
            updateActiveCategory()
        }
    }

    // MARK: - Bottom bar

    private func buildBar() {
        bar.axis = .horizontal
        bar.distribution = .fill
        bar.alignment = .fill
        let abc = UIButton(type: .system)
        abc.setTitle(L10n.text("emoji.abc"), for: .normal)
        abc.titleLabel?.font = .systemFont(ofSize: 15, weight: .bold)
        abc.setTitleColor(theme.text, for: .normal)
        abc.addTarget(self, action: #selector(abcTapped), for: .touchUpInside)
        bar.addArrangedSubview(abc)
        var buttons: [UIButton] = []
        for category in EmojiCategory.allCases {
            let button = UIButton(type: .system)
            button.setTitle(Self.glyph(for: category), for: .normal)
            button.titleLabel?.font = .systemFont(ofSize: 18)
            button.accessibilityLabel = Self.title(for: category)
            button.layer.cornerRadius = 10
            button.layer.cornerCurve = .continuous
            button.tag = category.rawValue
            button.addTarget(self, action: #selector(categoryTapped(_:)), for: .touchUpInside)
            categoryButtons[category] = button
            buttons.append(button)
            bar.addArrangedSubview(button)
        }
        let backspace = UIButton(type: .system)
        backspace.setImage(UIImage(systemName: "delete.left"), for: .normal)
        backspace.tintColor = theme.text
        backspace.accessibilityLabel = L10n.text("emoji.backspace")
        backspace.addTarget(self, action: #selector(backspaceDown), for: .touchDown)
        backspace.addTarget(self, action: #selector(backspaceUp), for: [.touchUpInside, .touchUpOutside, .touchCancel])
        bar.addArrangedSubview(backspace)
        // ABC and backspace are one and a half category buttons wide.
        let reference = buttons[0]
        for edge in [abc, backspace] {
            edge.widthAnchor.constraint(equalTo: reference.widthAnchor, multiplier: 1.5).isActive = true
        }
        for button in buttons.dropFirst() {
            button.widthAnchor.constraint(equalTo: reference.widthAnchor).isActive = true
        }
        paintCategoryButtons()
    }

    private static func glyph(for category: EmojiCategory) -> String {
        switch category {
        case .recents: return "\u{1F552}"
        case .faces: return "\u{1F600}"
        case .people: return "\u{1F44B}"
        case .animals: return "\u{1F43B}"
        case .food: return "\u{1F354}"
        case .travel: return "\u{1F697}"
        case .activities: return "\u{26BD}"
        case .objects: return "\u{1F4A1}"
        case .symbols: return "\u{2764}\u{FE0F}"
        case .flags: return "\u{1F3C1}"
        }
    }

    fileprivate static func title(for category: EmojiCategory) -> String {
        L10n.text("emoji.cat.\(category.fileID ?? "recents")")
    }

    private func paintCategoryButtons() {
        for (category, button) in categoryButtons {
            let active = category == activeCategory
            button.backgroundColor = active ? theme.specialKeyBackground : .clear
            button.alpha = active ? 1 : 0.55
        }
    }

    @objc private func abcTapped() { dismissPopup(); onAbc?() }

    @objc private func searchTapped() {
        dismissPopup()
        onFeedback?()
        onSearch?()
    }

    @objc private func categoryTapped(_ sender: UIButton) {
        guard let category = EmojiCategory(rawValue: sender.tag) else { return }
        dismissPopup()
        jump(to: category, animated: false)
    }

    // MARK: - Sections

    /// Section index in `grid` for a category (recents is section 0, the file's sections follow).
    private func sectionIndex(of category: EmojiCategory) -> Int? {
        if category == .recents { return 0 }
        return sections.firstIndex { $0.category == category }.map { $0 + 1 }
    }

    private func category(ofSection index: Int) -> EmojiCategory {
        index == 0 ? .recents : sections[index - 1].category
    }

    private func jump(to category: EmojiCategory, animated: Bool) {
        guard let section = sectionIndex(of: category),
              let attributes = flow.layoutAttributesForSupplementaryView(
                ofKind: UICollectionView.elementKindSectionHeader, at: IndexPath(item: 0, section: section)) else { return }
        let maxOffset = max(grid.contentSize.height - grid.bounds.height, 0)
        grid.setContentOffset(CGPoint(x: 0, y: min(attributes.frame.minY, maxOffset)), animated: animated)
        activeCategory = category
        paintCategoryButtons()
    }

    private func updateActiveCategory() {
        guard grid.numberOfSections > 0 else { return }
        var current = 0
        let y = grid.contentOffset.y + 1
        for section in 0..<grid.numberOfSections {
            guard let frame = flow.layoutAttributesForSupplementaryView(
                    ofKind: UICollectionView.elementKindSectionHeader,
                    at: IndexPath(item: 0, section: section))?.frame else { continue }
            if frame.minY <= y { current = section } else { break }
        }
        let category = category(ofSection: current)
        if category != activeCategory {
            activeCategory = category
            paintCategoryButtons()
        }
    }

    // MARK: - Backspace

    @objc private func backspaceDown() {
        dismissPopup()
        onFeedback?()
        onBackspace?()
        backspaceTimer?.invalidate()
        let timer = Timer(timeInterval: Layout.backspaceDelay, repeats: false) { [weak self] _ in
            guard let self else { return }
            let repeating = Timer(timeInterval: Layout.backspaceInterval, repeats: true) { [weak self] _ in
                self?.onBackspace?()
            }
            RunLoop.main.add(repeating, forMode: .common)
            self.backspaceTimer = repeating
        }
        RunLoop.main.add(timer, forMode: .common)
        backspaceTimer = timer
    }

    @objc private func backspaceUp() {
        backspaceTimer?.invalidate()
        backspaceTimer = nil
        onBackspaceEnded?()
    }

    // MARK: - Picking and skin tones

    /// What an emoji shows (and types): its remembered skin tone, if it has one.
    private func shown(_ emoji: Emoji) -> String {
        let tone = store.skins.tone(of: emoji.text)
        return emoji.skins.indices.contains(tone) ? emoji.skins[tone] : emoji.text
    }

    private func emoji(at indexPath: IndexPath) -> (text: String, emoji: Emoji?)? {
        if indexPath.section == 0 {
            guard recents.indices.contains(indexPath.item) else { return nil }
            return (recents[indexPath.item], nil)
        }
        let list = sections[indexPath.section - 1].emojis
        guard list.indices.contains(indexPath.item) else { return nil }
        return (shown(list[indexPath.item]), list[indexPath.item])
    }

    private func insert(_ text: String) {
        onFeedback?()
        store.use(text)
        onInsert?(text)
    }

    @objc private func longPressed(_ gesture: UILongPressGestureRecognizer) {
        switch gesture.state {
        case .began:
            let point = gesture.location(in: grid)
            guard let indexPath = grid.indexPathForItem(at: point),
                  let picked = emoji(at: indexPath), let base = picked.emoji, !base.skins.isEmpty,
                  let cell = grid.cellForItem(at: indexPath) else { return }
            grid.isScrollEnabled = false
            showPopup(for: base, above: grid.convert(cell.frame, to: self), startX: gesture.location(in: self).x)
            popupTarget = base
        case .changed:
            guard let popup else { return }
            let x = popup.convert(gesture.location(in: self), from: self).x
            if abs(gesture.location(in: self).x - popupStartX) > 8 { popupSlid = true }
            if popupSlid { popup.setSelected(popup.index(atX: x)) }
        case .ended:
            grid.isScrollEnabled = true
            // A finger that never slid leaves the row open for a tap.
            if popupSlid, let popup { choose(popup.selected) }
        default:
            grid.isScrollEnabled = true
            dismissPopup()
        }
    }

    private var popupStartX: CGFloat = 0

    private func showPopup(for emoji: Emoji, above cell: CGRect, startX: CGFloat) {
        dismissPopup()
        popupStartX = startX
        let view = EmojiSkinPopupView(forms: [emoji.text] + emoji.skins,
                                      initial: store.skins.tone(of: emoji.text) + 1,
                                      theme: theme)
        let size = view.preferredSize
        let x = min(max(cell.midX - size.width / 2, 0), max(bounds.width - size.width, 0))
        let y = max(cell.minY - size.height - 4, 0)
        view.frame = CGRect(origin: CGPoint(x: x, y: y), size: size)
        view.onTap = { [weak self] index in self?.choose(index) }
        addSubview(view)
        popup = view
    }

    private func choose(_ index: Int) {
        guard let emoji = popupTarget else { return }
        dismissPopup()
        let tone = index - 1
        store.chooseSkin(base: emoji.text, tone: tone)
        grid.reloadData()
        insert(tone >= 0 ? emoji.skins[tone] : emoji.text)
    }

    private func dismissPopup() {
        popup?.removeFromSuperview()
        popup = nil
        popupTarget = nil
        popupSlid = false
    }

    func dismissPopups() { dismissPopup() }

    override func point(inside point: CGPoint, with event: UIEvent?) -> Bool {
        if let popup, popup.frame.contains(point) { return true }
        return super.point(inside: point, with: event)
    }

    /// A touch anywhere but on the open skin row closes it (and acts as usual).
    override func hitTest(_ point: CGPoint, with event: UIEvent?) -> UIView? {
        if let popup {
            let local = popup.convert(point, from: self)
            if popup.bounds.contains(local) { return popup.hitTest(local, with: event) ?? popup }
            dismissPopup()
        }
        return super.hitTest(point, with: event)
    }
}

// MARK: - Collection view

extension EmojiPanelView: UICollectionViewDataSource, UICollectionViewDelegateFlowLayout {

    func numberOfSections(in collectionView: UICollectionView) -> Int {
        sections.count + 1
    }

    func collectionView(_ collectionView: UICollectionView, numberOfItemsInSection section: Int) -> Int {
        section == 0 ? recents.count : sections[section - 1].emojis.count
    }

    func collectionView(_ collectionView: UICollectionView, cellForItemAt indexPath: IndexPath) -> UICollectionViewCell {
        let cell = collectionView.dequeueReusableCell(withReuseIdentifier: Self.cellID, for: indexPath) as! EmojiCell
        cell.label.text = emoji(at: indexPath)?.text
        cell.label.font = .systemFont(ofSize: PanelMetrics.emojiFont(tablet: tablet))
        return cell
    }

    func collectionView(_ collectionView: UICollectionView,
                        viewForSupplementaryElementOfKind kind: String,
                        at indexPath: IndexPath) -> UICollectionReusableView {
        let header = collectionView.dequeueReusableSupplementaryView(
            ofKind: kind, withReuseIdentifier: Self.headerID, for: indexPath) as! EmojiHeaderView
        let category = category(ofSection: indexPath.section)
        var title = Self.title(for: category)
        if category == .recents, recents.isEmpty { title += ": " + L10n.text("emoji.recents.empty") }
        header.label.text = title
        header.label.textColor = theme.secondaryText
        return header
    }

    func collectionView(_ collectionView: UICollectionView, layout: UICollectionViewLayout,
                        sizeForItemAt indexPath: IndexPath) -> CGSize {
        CGSize(width: (bounds.width / CGFloat(columns)).rounded(.down), height: cellHeight)
    }

    func collectionView(_ collectionView: UICollectionView, layout: UICollectionViewLayout,
                        referenceSizeForHeaderInSection section: Int) -> CGSize {
        CGSize(width: bounds.width, height: Layout.headerHeight)
    }

    func collectionView(_ collectionView: UICollectionView, didSelectItemAt indexPath: IndexPath) {
        guard let picked = emoji(at: indexPath) else { return }
        insert(picked.text)
    }

    func scrollViewDidScroll(_ scrollView: UIScrollView) {
        if popup != nil { dismissPopup() }
        updateActiveCategory()
    }
}

private final class EmojiCell: UICollectionViewCell {
    let label = UILabel()

    override init(frame: CGRect) {
        super.init(frame: frame)
        label.font = .systemFont(ofSize: 28)
        label.textAlignment = .center
        label.adjustsFontSizeToFitWidth = false
        contentView.addSubview(label)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func layoutSubviews() {
        super.layoutSubviews()
        label.frame = contentView.bounds
    }
}

private final class EmojiHeaderView: UICollectionReusableView {
    let label = UILabel()

    override init(frame: CGRect) {
        super.init(frame: frame)
        label.font = .systemFont(ofSize: 13, weight: .semibold)
        addSubview(label)
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }

    override func layoutSubviews() {
        super.layoutSubviews()
        label.frame = bounds.insetBy(dx: 10, dy: 0)
    }
}
