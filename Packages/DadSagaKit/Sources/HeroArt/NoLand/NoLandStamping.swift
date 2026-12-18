/// The yard and its puddles (ADR-0143 §2). Every number goes from 0 to 1 unless it says otherwise.
public struct NoLandStamping: Equatable, Sendable {
    public struct Puddle: Equatable, Sendable {
        public let spot: NoLandYard.Spot
        /// 1 small, 2 middle, 3 big.
        public let size: Int
        /// 1 full, 0 mud.
        public var fill: Double

        public init(spot: NoLandYard.Spot, size: Int, fill: Double) {
            self.spot = spot
            self.size = size
            self.fill = fill
        }
    }

    /// What the two of them do, always side by side.
    public enum Pair: Equatable, Sendable {
        /// Nothing is asked of them: the child catches rain in its hand, or tips its head back.
        case standing
        /// So many steps so far.
        case walking(Double)
        /// They bend and count.
        case bending(Double)
        /// A hop, side by side: how far it has come.
        case hopping(Double)
        /// Just landed in a puddle, laughing.
        case splashing
    }

    public enum Goat: Equatable, Sendable {
        case watching
        /// The water reached it: it shakes itself.
        case wet(Double)
        /// Into the one puddle on its own side.
        case goingIn(Double)
    }

    /// Water in the air, wherever they are by then.
    public struct Water: Equatable, Identifiable, Sendable {
        public let id: Int
        public let spot: NoLandYard.Spot
        public let strength: Int
        public var progress: Double

        public init(id: Int, spot: NoLandYard.Spot, strength: Int, progress: Double = 0) {
            self.id = id
            self.spot = spot
            self.strength = strength
            self.progress = progress
        }
    }

    public var waters: [Water] = []
    /// Where the dad stands beside the child, from -1, left, to 1, right.
    public var across = 1.0
    /// How high a hop goes, 1 as drawn. 0 with Reduce Motion: no foot or hoof leaves the ground, and water fades where it is.
    public var jump = 1.0
    /// A puddle that calls him, and how far its ring has come.
    public var calling: (Int, Double)? { get { call.map { ($0.index, $0.part) } } set { call = newValue.map(Call.init) } }
    private var call: Call?
    private struct Call: Equatable { let index: Int, part: Double }
    /// How full the goat's own puddle is.
    public var goatFill = 1.0

    public var puddles: [Puddle]
    /// Where the child is.
    public var child: NoLandYard.Spot
    public var pair: Pair
    public var prints: [NoLandYard.Spot]
    public var goat: Goat

    public init(
        puddles: [Puddle], child: NoLandYard.Spot, pair: Pair = .standing, prints: [NoLandYard.Spot] = [],
        goat: Goat = .watching
    ) {
        self.puddles = puddles
        self.child = child
        self.pair = pair
        self.prints = prints
        self.goat = goat
    }
}
