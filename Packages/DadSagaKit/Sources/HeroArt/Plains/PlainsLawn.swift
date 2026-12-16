import CoreGraphics

/// The lawn of the Plains and how its picture gives it depth. Places are in lawn widths, seen from above, as the rules
/// have them (ADR-0140 §2): `x` from the left edge to the right, `y` from the front to the back.
public enum PlainsLawn {
    public struct Spot: Hashable, Sendable {
        public let x: Double
        public let y: Double

        public init(x: Double, y: Double) {
            self.x = x
            self.y = y
        }

        func moved(x across: Double = 0, y away: Double = 0) -> Spot { Spot(x: x + across, y: y + away) }

        func towards(_ other: Spot, by part: Double) -> Spot {
            Spot(x: x + (other.x - x) * part, y: y + (other.y - y) * part)
        }
    }

    /// Where the front of the lawn is in the stage's canvas, and where its lines would meet far away.
    private static let front = 262.0
    private static let vanishing = -144.0
    /// How quickly things grow smaller with the distance: at the bench they are 0.62 of their size at the front.
    private static let depth = 0.806
    private static let middle = GameStage.width / 2
    /// How far back the mown grass goes, where the hedge begins.
    static let back = 0.84
    /// Where the bench stands, as in the rules.
    static let bench = Spot(x: 0.5, y: 0.76)

    /// How large things are at `y`: 1 at the front.
    static func scale(at y: Double) -> Double { 1 / (1 + depth * max(-0.4, y)) }

    /// Where a place on the lawn is in the stage's canvas.
    public static func point(of spot: Spot) -> CGPoint {
        let scale = scale(at: spot.y)
        return CGPoint(
            x: middle + (spot.x - 0.5) * GameStage.width * scale, y: vanishing + (front - vanishing) * scale
        )
    }

    /// The place on the lawn under a point of the canvas (`GameStage.place(of:in:)`). Above the lawn it is its back edge.
    public static func spot(at point: CGPoint) -> Spot {
        let highest = self.point(of: Spot(x: 0.5, y: back)).y
        let scale = (max(highest, point.y) - vanishing) / (front - vanishing)
        return Spot(x: 0.5 + (point.x - middle) / (GameStage.width * scale), y: (1 / scale - 1) / depth)
    }

    /// The place beside the child at `spot` that a point of the canvas means: the point is as high as the child is, on it or
    /// next to it, and the lawn behind is a long way off. `nil` for a point that is elsewhere.
    public static func beside(_ spot: Spot, at point: CGPoint) -> Spot? {
        let feet = self.point(of: spot), scale = scale(at: spot.y)
        guard abs(point.x - feet.x) < 120 * scale, (feet.y - 150 * scale...feet.y + 12 * scale).contains(point.y)
        else { return nil }
        return self.spot(at: CGPoint(x: point.x, y: feet.y))
    }

    /// What the child goes round, once it starts from `start`: a place by his hand, always as far from the child, so that it
    /// neither turns on the spot nor walks into the bench. The screen asks once, as it sets off: his finger can't move it.
    public static func roundAbout(from start: Spot, hand: Spot?) -> Spot {
        let away = 0.15
        let aside = Spot(x: start.x + (start.x > 0.5 ? -away : away), y: start.y)
        guard let hand else { return aside }
        let across = hand.x - start.x, ahead = hand.y - start.y
        let far = (across * across + ahead * ahead).squareRoot()
        guard far > 0.03 else { return aside }
        let place = Spot(x: start.x + across / far * away, y: start.y + ahead / far * away)
        return Spot(x: place.x, y: min(0.5, max(away, place.y)))
    }

    /// Where the child is `progress` of the way round `middle`, from 0 to 1. It ends at `start`, where it began.
    public static func onceRound(_ middle: Spot, from start: Spot, progress: Double) -> Spot {
        let part = min(1, max(0, progress))
        let sine = GameMotion.wave(part), cosine = GameMotion.wave(part + 0.25)
        let across = start.x - middle.x, away = start.y - middle.y
        return Spot(x: middle.x + across * cosine - away * sine, y: middle.y + away * cosine + across * sine)
    }
}

/// Where the dew is gone: the two lines of the morning, the child's and his, and the grass he brushed. The screen adds the
/// places as they go; the picture joins them.
public struct PlainsDew: Equatable, Sendable {
    public var child: [PlainsLawn.Spot]
    public var hand: [PlainsLawn.Spot]
    /// What he brushed while he looked for anything sharp, a line for each touch.
    public var brushed: [[PlainsLawn.Spot]]

    public init(child: [PlainsLawn.Spot] = [], hand: [PlainsLawn.Spot] = [], brushed: [[PlainsLawn.Spot]] = []) {
        self.child = child
        self.hand = hand
        self.brushed = brushed
    }

    /// Every mark, close enough to each other to read as a line, with how wide it is in lawn widths.
    var marks: [(spot: PlainsLawn.Spot, radius: Double)] {
        ([(child, 0.042), (hand, 0.022)] + brushed.map { ($0, 0.05) }).flatMap { line, radius in
            Self.joined(line, every: radius * 0.6).map { ($0, radius) }
        }
    }

    private static func joined(_ line: [PlainsLawn.Spot], every gap: Double) -> [PlainsLawn.Spot] {
        guard let first = line.first else { return [] }
        var spots = [first]
        for next in line.dropFirst() {
            let last = spots[spots.count - 1]
            let across = next.x - last.x, away = next.y - last.y
            let steps = Int((across * across + away * away).squareRoot() / gap)
            guard steps > 0 else { continue }
            spots += (1...steps).map { last.towards(next, by: Double($0) / Double(steps)) }
        }
        return spots
    }
}
