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
        /// In the puddle: how far the water has come, and how much of it, from 1 to 3.
        case splashing(Double, strength: Int)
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
    /// Where the dad stands beside the child, from -1, left, to 1, right; `nil` as the yard decides.
    public var across: Double?
    /// How high a hop goes, 1 as drawn.
    public var jump = 1.0
    /// A puddle that calls him, and how far its ring has come.
    public var calling: (Int, Double)? { get { call.map { ($0.index, $0.part) } } set { call = newValue.map(Call.init) } }
    private var call: Call?
    private struct Call: Equatable { let index: Int, part: Double }
    public var goatFill: Double?
    /// How large the two of them are, 1 as drawn.
    public var figures = 1.0

    public var puddles: [Puddle]
    /// Where the child is. With Reduce Motion the caller moves it from one place to the next, and never on the way: each
    /// place is a picture of its own, and fades into the other.
    public var child: NoLandYard.Spot
    public var pair: Pair
    public var prints: [NoLandYard.Spot]
    public var goat: Goat
    public var coat: NoLandCoat
    public var boots: [NoLandBoots]

    public init(
        puddles: [Puddle], child: NoLandYard.Spot, pair: Pair, prints: [NoLandYard.Spot] = [], goat: Goat, coat: NoLandCoat,
        boots: [NoLandBoots]
    ) {
        self.puddles = puddles
        self.child = child
        self.pair = pair
        self.prints = prints
        self.goat = goat
        self.coat = coat
        self.boots = boots
    }

    /// With Reduce Motion: going in is two still pictures, beside the puddle and in it.
    var settled: Self {
        var scene = self
        switch pair {
        case .walking: scene.pair = .standing
        case .hopping: scene.pair = .standing
        case .bending(let part): scene.pair = part > 0 ? .bending(1) : .standing
        case .splashing(_, let strength): scene.pair = .splashing(0.3, strength: strength)
        case .standing: break
        }
        switch goat {
        case .wet(let part): scene.goat = .wet(part < 1 ? 0.5 : 1)
        case .goingIn(let part): scene.goat = .goingIn(part < 0.4 ? 0 : 0.6)
        case .watching: break
        }
        return scene
    }

    /// A number for each settled picture: where it changes, the picture fades.
    var step: Int {
        let pair = switch pair {
        case .standing, .walking, .hopping: 0
        case .bending: 1
        case .splashing: 2
        }
        let goat = switch goat {
        case .watching: 0
        case .wet: 1
        case .goingIn(let part): part < 0.4 ? 3 : 4
        }
        let place = Int(child.x * 100) * 100 + Int(child.y * 100)
        return 1000 * (place + 1) + goat * 4 + pair
    }
}
