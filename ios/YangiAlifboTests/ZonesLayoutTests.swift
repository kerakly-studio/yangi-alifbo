import XCTest

/// The hit tester on a real layout: every key row has a zone.
final class ZonesLayoutTests: XCTestCase {

    func testEveryKeyRowOfTheRealLayoutHasAZone() {
        let layout = KeyboardLayout.make(language: .uzNew, variant: .qwertyUz, layer: .letters,
                                         numberRow: true, returnKeyTitle: "return",
                                         spaceTitle: "UZ", globeKey: .icon, field: .text)
        var y: CGFloat = 4
        var rows: [HitTester.Row] = []
        for row in layout.rows {
            let height = row.isToolbar ? KeySizing.toolbarHeight : (42 * row.heightFactor).rounded()
            let unit = (402 - 14 - 6.67 * CGFloat(max(row.keys.count - 1, 0))) / row.totalWeight
            var x: CGFloat = 7
            var frames: [CGRect] = []
            for key in row.keys {
                let width = (unit * key.weight).rounded()
                frames.append(CGRect(x: x, y: y, width: width, height: height))
                x += width + 6.67
            }
            rows.append(HitTester.Row(frames: frames, touchable: row.keys.map { $0.isTouchable },
                                      isToolbar: row.isToolbar))
            y += height + (row.isToolbar ? 8 : 12)
        }
        let tester = HitTester(rows: rows, viewWidth: 402, horizontalShift: 0.15, verticalShift: 0.1)
        XCTAssertEqual(tester.zones.count, layout.rows.count - 1, "rows: \(layout.rows.map { $0.keys.count })")
        XCTAssertEqual(tester.zones.map { $0.boundaries.count }, layout.rows.dropFirst().map { row in
            row.keys.filter { $0.isTouchable }.count - 1
        })
    }
}
