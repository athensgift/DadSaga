/// A place on the Plains' lawn, seen from above and measured in lawn widths: `x` from its left edge to its right, `y` from
/// the front to the back. The picture gives it its depth.
public struct LawnSpot: Hashable, Sendable {
    public let x: Double
    public let y: Double

    public init(x: Double, y: Double) {
        self.x = x
        self.y = y
    }

    public func distance(to other: LawnSpot) -> Double {
        ((other.x - x) * (other.x - x) + (other.y - y) * (other.y - y)).squareRoot()
    }

    /// `part` of the way to `other`, from 0 to 1.
    func towards(_ other: LawnSpot, by part: Double) -> LawnSpot {
        LawnSpot(x: x + (other.x - x) * part, y: y + (other.y - y) * part)
    }
}

/// Where the child goes this morning, so the drawing it leaves in the dew. The second stop is nearer the bench than the
/// first, on the way there but well short of it, so that the end feels like arriving. Nothing else points at the bench
/// (ADR-0140 §1).
public enum PlainsRoute: CaseIterable, Hashable, Sendable {
    case rightThenLeft, leftThenRight, alongTheFront

    /// At the back of the lawn, the same every morning.
    public static let bench = LawnSpot(x: 0.50, y: 0.76)

    public var start: LawnSpot {
        switch self {
        case .rightThenLeft: LawnSpot(x: 0.47, y: 0)
        case .leftThenRight: LawnSpot(x: 0.38, y: 0)
        case .alongTheFront: LawnSpot(x: 0.60, y: 0)
        }
    }

    /// The one turn of the first walk.
    public var turn: LawnSpot {
        switch self {
        case .rightThenLeft: LawnSpot(x: 0.68, y: 0.15)
        case .leftThenRight: LawnSpot(x: 0.18, y: 0.16)
        case .alongTheFront: LawnSpot(x: 0.30, y: 0.12)
        }
    }

    public var firstStop: LawnSpot {
        switch self {
        case .rightThenLeft: LawnSpot(x: 0.30, y: 0.27)
        case .leftThenRight: LawnSpot(x: 0.68, y: 0.26)
        case .alongTheFront: LawnSpot(x: 0.62, y: 0.28)
        }
    }

    public var secondStop: LawnSpot {
        switch self {
        case .rightThenLeft: LawnSpot(x: 0.54, y: 0.48)
        case .leftThenRight: LawnSpot(x: 0.45, y: 0.48)
        case .alongTheFront: LawnSpot(x: 0.40, y: 0.49)
        }
    }

    /// Where the child goes by itself when it lets go of his finger.
    public var aside: LawnSpot {
        switch self {
        case .rightThenLeft: LawnSpot(x: 0.76, y: 0.52)
        case .leftThenRight: LawnSpot(x: 0.24, y: 0.53)
        case .alongTheFront: LawnSpot(x: 0.19, y: 0.53)
        }
    }
}
