import CoreGraphics

/// One moment of the wordless Swamp: where the dad, the baby and the night are. Its maker moves it; `SwampLullabyStage`
/// only draws it. Lengths are the canvas's own units, from its top left.
public struct SwampLullaby: Equatable, Sendable {
    public struct Pad: Equatable, Sendable {
        public var x, y, size: Double
        /// How deep it is pressed, in units.
        public var dip = 0.0, tilt = 0.0
        public init(x: Double, y: Double, size: Double) { (self.x, self.y, self.size) = (x, y, size) }
    }

    public struct Frog: Equatable, Sendable {
        /// Where it sits, and how high it is above that.
        public var x, y, size: Double
        public var height = 0.0
        /// Taller than it is wide, above 0; flat, below.
        public var stretch = 0.0
        public var lean = 0.0
        /// 0 closed, 1 open.
        public var eyes = 1.0
        /// One eye alone, 0 closed, 1 open: a look from its sleep.
        public var peek = 0.0
        public var throat = 0.0
        public var look = CGVector.zero
        public var tone = 0
        public init(x: Double, y: Double, size: Double, tone: Int) { (self.x, self.y, self.size, self.tone) = (x, y, size, tone) }
    }

    public struct Firefly: Equatable, Sendable {
        public var x, y: Double
        public var glow = 0.4
        public init(x: Double, y: Double) { (self.x, self.y) = (x, y) }
    }

    /// Something that begins at a place and fades: a ring on the water, a star that was touched.
    public struct Mark: Equatable, Sendable, Identifiable {
        public let id: Int
        public var x, y: Double
        public var size = 1.0
        /// 0 as it begins, 1 gone.
        public var age = 0.0
        public init(id: Int, x: Double, y: Double, size: Double = 1) { (self.id, self.x, self.y, self.size) = (id, x, y, size) }
    }

    public struct Fish: Equatable, Sendable {
        public var x = 300.0, y = 530.0
        /// Where it points, in degrees, and its tail, -1 to 1.
        public var angle = 180.0, tail = 0.0, shown = 0.35
        public init() {}
    }

    public static let size = CGSize(width: 390, height: 567)
    /// Where the dad stands with the baby, and where he stands at the cot.
    public static let dadHome = 106.0, dadAtCot = 208.0
    static let floor = 434.0
    /// The far shore, and the near edge of the deck.
    public static let shore = 258.0, deckEnd = 474.0
    static let cot = CGPoint(x: 284, y: 388)
    static let cotScale = 1.12
    /// The centre of the baby's head, lying in the cot.
    public static let pillowless = CGPoint(x: 274, y: 381)
    public static let moon = CGPoint(x: 292, y: 92)

    public var time = 0.0
    /// The time of what moves by itself, such as the water: it stands still with Reduce Motion.
    public var drift = 0.0

    // The dad
    /// -1 left, 1 right: his weight, and the baby's a little after it.
    public var sway = 0.0, lag = 0.0
    /// How much he gives at the knees, 0 to 1.
    public var dip = 0.0
    /// 0 at his place, 1 bent over the cot.
    public var near = 0.0
    /// Where his feet are in their steps, and how high they go.
    public var steps = 0.0, stride = 0.0
    public var dadLook = CGVector.zero
    public var dadEyes = 1.0

    // The baby
    public var isInCot = false
    /// The way from his arms, 0, to the cot, 1.
    public var carried = 0.0
    /// His hands on the baby, 1, or at his sides, 0.
    public var hands = 1.0
    /// 0 wide awake, 1 asleep.
    public var sleep = 0.0
    public var alert = 0.0
    public var eyes = 1.0
    public var yawn = 0.0, smile = 0.3
    /// Its head's turn, -1 to 1, after what it looks at.
    public var gaze = 0.0
    /// Arms and legs: how lively, and where in their wave.
    public var kick = 0.0, wave = 0.0
    public var breath = 0.0

    // The night
    public var pads: [Pad] = []
    public var frogs: [Frog] = []
    public var flies: [Firefly] = []
    public var rings: [Mark] = []
    /// Soft light where his finger landed out of the water.
    public var glints: [Mark] = []
    public var stars: [Mark] = []
    /// A falling star, 0 to 1.
    public var falling: Mark?
    public var moonGlow = 0.0
    public var fish = Fish()
    /// The quiet sign for who hasn't touched: a light that shows the way.
    public var call: (point: CGPoint, shown: Double)?
    public var callTail: [CGPoint] = []

    public init() {}

    public static func == (one: Self, other: Self) -> Bool { one.time == other.time && one.sway == other.sway }

    /// How the canvas lies on a screen: all its width, its sky cut first, and what is left over is sky and water.
    static func fit(in size: CGSize) -> (scale: CGFloat, origin: CGPoint) {
        guard size.width > 0, size.height > 0 else { return (1, .zero) }
        let scale = min(size.width / Self.size.width, size.height / 530)
        let left = size.height / scale - Self.size.height
        return (scale, CGPoint(x: size.width / 2 - Self.size.width / 2 * scale, y: (left > 0 ? left * 0.5 : left) * scale))
    }

    /// A finger on a screen of `size`, in the canvas's units.
    public static func place(of point: CGPoint, in size: CGSize) -> CGPoint {
        let (scale, origin) = fit(in: size)
        return CGPoint(x: (point.x - origin.x) / scale, y: (point.y - origin.y) / scale)
    }

    /// What can be seen of the canvas and round it.
    public static func visible(in size: CGSize) -> CGRect {
        let (scale, origin) = fit(in: size)
        return CGRect(x: -origin.x / scale, y: -origin.y / scale, width: size.width / scale, height: size.height / scale)
    }
}

/// Turning without the maths library (ADR-0093): within a thousandth.
enum SwampTurn {
    static func sine(_ degrees: Double) -> Double {
        let wave = GameMotion.wave(degrees / 360)
        return wave + 0.225 * (wave * abs(wave) - wave)
    }

    static func cosine(_ degrees: Double) -> Double { sine(degrees + 90) }

    static func turned(_ point: ArtVector, _ degrees: Double) -> ArtVector {
        let sine = sine(degrees), cosine = cosine(degrees)
        return ArtVector(x: point.x * cosine - point.y * sine, y: point.x * sine + point.y * cosine)
    }

    static func mix(_ one: Double, _ other: Double, _ part: Double) -> Double { one + (other - one) * part }

    static func mix(_ one: ArtVector, _ other: ArtVector, _ part: Double) -> ArtVector {
        ArtVector(x: mix(one.x, other.x, part), y: mix(one.y, other.y, part))
    }

    /// 0 before `start`, 1 after `end`, soft at both.
    static func ease(_ value: Double, _ start: Double = 0, _ end: Double = 1) -> Double {
        let part = min(1, max(0, (value - start) / (end - start)))
        return part * part * (3 - 2 * part)
    }
}
