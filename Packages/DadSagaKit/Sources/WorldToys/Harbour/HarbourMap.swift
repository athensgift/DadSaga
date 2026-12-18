import Foundation

/// Where everything is on a screen of any shape, in its points.
struct HarbourMap {
    let size: CGSize
    /// 1 on a small phone.
    let unit: Double
    let horizon: Double
    /// Wider than it is high: the pier stands further in, with water on both sides of it.
    let isWide: Bool
    private let shift: Double

    init(size: CGSize) {
        self.size = size
        let isWide = size.width > size.height * 1.05
        unit = min(1.7, max(0.7, min(size.width / 390, size.height / (isWide ? 500 : 600))))
        self.isWide = isWide
        shift = isWide ? max(0, size.width / unit - 390) * 0.42 * unit : 0
        horizon = size.height * 0.36
    }

    /// From the horizon to the foot of the screen.
    var deep: Double { size.height - horizon }

    /// How big things are at `y`.
    func depth(_ y: Double) -> Double { 0.42 + 0.72 * min(1, max(0, (y - horizon) / max(1, deep))) }

    // MARK: The pier, from the lower left into the picture

    var pierFar: CGPoint { CGPoint(x: shift + 66 * unit, y: horizon + deep * 0.17) }
    private var farHalf: Double { 15 * unit }

    /// Its edge by the open water, and the one behind him.
    func pierEdge(at y: Double) -> Double {
        let part = (y - pierFar.y) / (size.height - pierFar.y)
        return part < 0 ? pierFar.x - 60 * unit : pierFar.x + farHalf + (shift + 138 * unit - pierFar.x - farHalf) * part
    }
    func pierBack(at y: Double) -> Double {
        let part = (y - pierFar.y) / (size.height - pierFar.y)
        return pierFar.x - farHalf + (shift - 70 * unit - pierFar.x + farHalf) * part
    }

    func isPier(_ point: CGPoint) -> Bool {
        point.y >= pierFar.y && point.x < pierEdge(at: point.y) && point.x > pierBack(at: point.y)
    }
    /// On the water to the left of it.
    func isBehindPier(_ point: CGPoint) -> Bool { point.x < pierBack(at: max(pierFar.y, point.y)) }
    func isWater(_ point: CGPoint) -> Bool { point.y > horizon + 2 && !isPier(point) }

    var lanterns: [(foot: CGPoint, size: Double)] {
        [0.94, 0.56, 0.31, 0.13, 0.0].map { part in
            let y = pierFar.y + (size.height - pierFar.y) * part
            let size = 0.3 + 0.7 * part
            return (CGPoint(x: pierEdge(at: y) - 5 * size * unit, y: y), size)
        }
    }

    /// Where a lantern's arm ends, and the top of its pole.
    func hook(_ lantern: HarbourLantern) -> CGPoint {
        CGPoint(x: lantern.foot.x + 21 * lantern.size * unit, y: lantern.foot.y - 141 * lantern.size * unit)
    }
    func poleTop(_ lantern: HarbourLantern) -> CGPoint {
        CGPoint(x: lantern.foot.x, y: lantern.foot.y - 151 * lantern.size * unit)
    }
    func lampPlace(_ lantern: HarbourLantern) -> CGPoint {
        let hook = hook(lantern), long = 25 * lantern.size * unit
        return CGPoint(x: hook.x - sin(lantern.swing) * long, y: hook.y + cos(lantern.swing) * long)
    }

    // MARK: The dad, well inside the pier

    var dadFeet: CGPoint { CGPoint(x: shift + 55 * unit, y: size.height - 46 * unit) }
    /// How much bigger than his own drawing.
    var dadScale: Double { 1.06 * unit }
    var dadArea: CGRect { CGRect(x: dadFeet.x - 40 * unit, y: dadFeet.y - 152 * unit, width: 80 * unit, height: 156 * unit) }

    // MARK: The water

    var homes: [CGPoint] {
        (isWide ? [(0.70, 0.56), (0.49, 0.19), (0.90, 0.34), (0.63, 0.11), (0.09, 0.40)]
            : [(0.63, 0.50), (0.46, 0.20), (0.83, 0.30), (0.67, 0.13)])
            .map { CGPoint(x: size.width * $0.0, y: horizon + deep * $0.1) }
    }
    var lamp: CGPoint { CGPoint(x: size.width * (isWide ? 0.76 : 0.80), y: horizon - 84 * unit) }
    /// Where the houses stand along the shore.
    var villages: [ClosedRange<Double>] {
        isWide ? [0.02 * size.width...0.43 * size.width, lamp.x + 58 * unit...0.985 * size.width]
            : [0.03 * size.width...0.36 * size.width, 0.90 * size.width...0.99 * size.width]
    }
    var post: CGPoint { CGPoint(x: isWide ? size.width * 0.86 : size.width - 54 * unit, y: size.height - 86 * unit) }

    /// Beside the pier, clear of the lantern that hangs out over the water there.
    var mooring: CGPoint {
        let y = size.height * 0.80, lantern = lanterns[0]
        return CGPoint(x: lantern.foot.x + (21 + 12 + 10) * lantern.size * unit + 52 * depth(y) * unit, y: y)
    }
    var teddyStart: CGPoint { CGPoint(x: size.width + 70 * unit, y: horizon + deep * 0.34) }
    /// The teddy's way in, 0 to 1: round in front of the others.
    func course(_ part: Double) -> CGPoint {
        let bend = CGPoint(x: size.width * 0.72, y: horizon + deep * 0.72), left = 1 - part
        return CGPoint(
            x: left * left * teddyStart.x + 2 * left * part * bend.x + part * part * mooring.x,
            y: left * left * teddyStart.y + 2 * left * part * bend.y + part * part * mooring.y
        )
    }

    // MARK: On a boat

    /// A place in a boat's own drawing, on the screen.
    func point(on boat: HarbourBoat, _ point: CGPoint) -> CGPoint {
        let size = depth(boat.place.y) * unit
        let x = point.x * size * boat.facing.value, y = point.y * size
        let turn = boat.roll.value
        return CGPoint(
            x: boat.place.x + x * cos(turn) - y * sin(turn),
            y: boat.place.y - boat.heave.value * depth(boat.place.y) + x * sin(turn) + y * cos(turn)
        )
    }

    func lampPlace(_ boat: HarbourBoat, isTeddys: Bool = false) -> CGPoint {
        if isTeddys { return point(on: boat, CGPoint(x: -39, y: -56)) }
        return switch boat.kind {
        case .rowing, .skiff: point(on: boat, CGPoint(x: -25, y: -33))
        case .sail: point(on: boat, CGPoint(x: 0, y: -66))
        case .fishing: point(on: boat, CGPoint(x: 8, y: -54))
        case .awning: point(on: boat, CGPoint(x: 0, y: -27))
        }
    }
}
