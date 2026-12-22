import UIKit

#if DEBUG
/// Debug only: draws the touch zones over the keys, so the shift of the boundaries and of the
/// row seams can be checked by eye. Never takes touches. Hide with `TouchTuning.showsZones`.
final class TouchZoneOverlay: UIView {

    private var zones: [HitTester.Zones] = []

    override init(frame: CGRect) {
        super.init(frame: frame)
        isUserInteractionEnabled = false
        backgroundColor = .clear
        // A new size must redraw the lines, not stretch the old bitmap.
        contentMode = .redraw
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    func update(zones newZones: [HitTester.Zones]) {
        guard newZones != zones else { return }
        zones = newZones
        setNeedsDisplay()
    }

    override func draw(_ rect: CGRect) {
        guard let context = UIGraphicsGetCurrentContext() else { return }
        context.setStrokeColor(UIColor(red: 0.9, green: 0.2, blue: 0.18, alpha: 0.7).cgColor)
        context.setLineWidth(1)
        for zone in zones {
            let top = min(max(zone.minY, 0), bounds.height)
            let bottom = min(max(zone.maxY, 0), bounds.height)
            context.move(to: CGPoint(x: 0, y: top))
            context.addLine(to: CGPoint(x: bounds.width, y: top))
            context.move(to: CGPoint(x: 0, y: bottom))
            context.addLine(to: CGPoint(x: bounds.width, y: bottom))
            for x in zone.boundaries {
                context.move(to: CGPoint(x: x, y: top))
                context.addLine(to: CGPoint(x: x, y: bottom))
            }
        }
        context.strokePath()
    }
}
#endif
