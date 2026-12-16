import SwiftUI

/// The lawn's blades with the dew on them, and the lines where it is gone. Drawn again only when something on it changes:
/// it has no clock.
struct PlainsGrass: View, Equatable {
    let dew: PlainsDew
    /// Where his hand is: the blades part around it.
    let hand: PlainsLawn.Spot?
    /// Only the blades in front of this place, over whoever stands there; `nil` for the whole lawn.
    var inFrontOf: PlainsLawn.Spot?

    /// How much wider than the canvas it is, on each side, fading into the backdrop's lawn.
    private static let margin: CGFloat = 200
    private static let below: CGFloat = 60
    /// How much of it shows over someone's feet.
    static let front = CGSize(width: 130, height: 26)

    nonisolated static func == (one: Self, other: Self) -> Bool {
        one.dew == other.dew && one.hand == other.hand && one.inFrontOf == other.inFrontOf
    }

    var body: some View {
        let size = GameStage.designSize
        Canvas { context, _ in
            context.translateBy(x: Self.margin, y: 0)
            let marks = dew.marks.map { Mark(spot: $0.spot, radius: $0.radius) }
            if inFrontOf == nil { Self.drawLines(marks, in: &context) }
            drawBlades(Bare(marks), in: &context)
        }
        .frame(width: size.width + Self.margin * 2, height: size.height + Self.below)
        .mask {
            LinearGradient(stops: [
                .init(color: .clear, location: 0), .init(color: .black, location: 0.2),
                .init(color: .black, location: 0.8), .init(color: .clear, location: 1)
            ], startPoint: .leading, endPoint: .trailing)
            .mask(LinearGradient(stops: [
                .init(color: .black, location: 0.84), .init(color: .clear, location: 1)
            ], startPoint: .top, endPoint: .bottom))
        }
        // It takes the canvas's room, whatever it draws round it.
        .frame(width: size.width, height: size.height, alignment: .top)
    }

    /// A place without dew, in the canvas.
    private struct Mark {
        let centre: CGPoint
        let width, height: CGFloat

        init(spot: PlainsLawn.Spot, radius: Double) {
            centre = PlainsLawn.point(of: spot)
            width = radius * GameStage.width * PlainsLawn.scale(at: spot.y)
            height = width * 0.5
        }

        func contains(_ point: CGPoint) -> Bool {
            let across = (point.x - centre.x) / width, down = (point.y - centre.y) / height
            return across * across + down * down < 1
        }
    }

    /// The marks by where they are, so that a blade asks only the few around it: it is drawn again at every step they take.
    private struct Bare {
        private static let side: CGFloat = 16
        private var cells: [SIMD2<Int>: [Mark]] = [:]

        init(_ marks: [Mark]) {
            for mark in marks {
                let first = Self.cell(mark.centre.moved(x: -mark.width, y: -mark.height))
                let last = Self.cell(mark.centre.moved(x: mark.width, y: mark.height))
                for column in first.x...last.x {
                    for row in first.y...last.y { cells[SIMD2(column, row), default: []].append(mark) }
                }
            }
        }

        private static func cell(_ point: CGPoint) -> SIMD2<Int> {
            SIMD2(Int((point.x / side).rounded(.down)), Int((point.y / side).rounded(.down)))
        }

        func contains(_ point: CGPoint) -> Bool {
            guard !cells.isEmpty else { return false }
            return cells[Self.cell(point)]?.contains { $0.contains(point) } ?? false
        }
    }

    private static func drawLines(_ marks: [Mark], in context: inout GraphicsContext) {
        var path = Path()
        for mark in marks {
            path.addEllipse(in: CGRect(
                x: mark.centre.x - mark.width, y: mark.centre.y - mark.height, width: mark.width * 2, height: mark.height * 2
            ))
        }
        context.fill(path, with: .color(PlainsPalette.trodden.opacity(0.75)))
    }

    private var blades: [PlainsBlade] {
        guard let place = inFrontOf.map({ PlainsLawn.point(of: $0) }) else { return PlainsBlade.lawn }
        // Those that reach into what shows, and no more: the tallest is 17.
        let rows = (place.y + 5)...(place.y + Self.front.height + 20), half = Self.front.width / 2 + 20
        return PlainsBlade.lawn.filter { rows.contains($0.root.y) && abs($0.root.x - place.x) < half }
    }

    private func drawBlades(_ bare: Bare, in context: inout GraphicsContext) {
        var paths = [Path](repeating: Path(), count: 6)
        var drops = Path()
        let parted = hand.map { PlainsLawn.point(of: $0) }
        for blade in blades {
            let isBare = bare.contains(blade.root)
            let height = blade.height * (isBare ? 0.55 : 1)
            let tip = CGPoint(x: blade.root.x + (blade.lean + bend(blade, around: parted)) * height, y: blade.root.y - height)
            let bow = CGPoint(x: blade.root.x + (tip.x - blade.root.x) * 0.3, y: blade.root.y - height * 0.6)
            let half = blade.width / 2
            let index = blade.shade + (isBare ? 3 : 0)
            paths[index].move(to: CGPoint(x: blade.root.x - half, y: blade.root.y))
            paths[index].addQuadCurve(to: tip, control: CGPoint(x: bow.x - half, y: bow.y))
            paths[index].addQuadCurve(
                to: CGPoint(x: blade.root.x + half, y: blade.root.y), control: CGPoint(x: bow.x + half, y: bow.y)
            )
            if blade.hasDrop, !isBare {
                let size = blade.width * 0.75
                drops.addEllipse(in: CGRect(x: tip.x - size / 2, y: tip.y - size / 2, width: size, height: size))
            }
        }
        for (index, path) in paths.enumerated() {
            context.fill(path, with: .color(index < 3 ? PlainsPalette.dewy[index] : PlainsPalette.bare[index - 3]))
        }
        context.fill(drops, with: .color(PlainsPalette.dew.opacity(0.95)))
    }

    /// Away from his hand, the more the nearer it is.
    private func bend(_ blade: PlainsBlade, around hand: CGPoint?) -> Double {
        guard let hand else { return 0 }
        let across = blade.root.x - hand.x, down = (blade.root.y - hand.y) * 1.6
        let far = (across * across + down * down).squareRoot() / (46 * blade.scale)
        guard far < 1 else { return 0 }
        return (across < 0 ? -1.1 : 1.1) * (1 - far)
    }
}

/// One blade. The lawn is the same every morning.
private struct PlainsBlade {
    let root: CGPoint
    let height, width, lean, scale: Double
    /// Which of the three greens.
    let shade: Int
    let hasDrop: Bool

    /// From the back to the front: rows closer together and smaller far away.
    static let lawn: [PlainsBlade] = {
        var seed: UInt64 = 7
        // A small generator of its own: the same lawn on every phone.
        func random() -> Double {
            seed = seed &* 6_364_136_223_846_793_005 &+ 1_442_695_040_888_963_407
            return Double(seed >> 40) / Double(1 << 24)
        }
        var blades: [PlainsBlade] = []
        var y = PlainsLawn.point(of: .init(x: 0, y: PlainsLawn.back)).y + 3
        while y < GameStage.designSize.height + 60 {
            let scale = PlainsLawn.scale(at: PlainsLawn.spot(at: CGPoint(x: 0, y: y)).y)
            var x = -200.0
            while x < GameStage.width + 200 {
                blades.append(PlainsBlade(
                    root: CGPoint(x: x + (random() - 0.5) * 9 * scale, y: y + (random() - 0.5) * 8 * scale),
                    height: (9 + random() * 8) * scale, width: (2.6 + random() * 1.6) * scale, lean: random() * 0.6 - 0.3,
                    scale: scale, shade: Int(random() * 3), hasDrop: random() < 0.14
                ))
                x += 9 * scale
            }
            y += 8 * scale
        }
        return blades.sorted { $0.root.y < $1.root.y }
    }()
}
