import CoreGraphics

/// One moment of the night, in the room's units (`WhyRoom`). The game moves everything; this only says where it is.
public struct WhyPicture: Equatable, Sendable {
    public enum Thing: CaseIterable, Sendable { case bucket, teddy, musicBox, stick }

    /// Where a thing is.
    public enum Place: Sendable { case rug, table, hand }

    /// What leaves a thing for a moment.
    public enum MarkKind: Sendable { case note, smallNote, knock }

    /// A thing that is out of the basket.
    public struct Item: Equatable, Sendable {
        public let thing: Thing
        public var place: Place
        /// The middle of its foot.
        public var foot: CGPoint
        /// Degrees, clockwise.
        public var turn: Double
        /// The bucket: 0 on its foot, 1 upside down.
        public var flip: Double
        /// How much of the light is on it, from 0 to 1: its shadow.
        public var light: Double
        /// Where the shadow stands and how big it is come from here: what it leans on, or itself.
        public var root: CGPoint
        public var opacity: Double

        public init(
            thing: Thing, place: Place, foot: CGPoint, turn: Double = 0, flip: Double = 0, light: Double = 0,
            root: CGPoint? = nil, opacity: Double = 1
        ) {
            self.thing = thing
            self.place = place
            self.foot = foot
            self.turn = turn
            self.flip = flip
            self.light = light
            self.root = root ?? foot
            self.opacity = opacity
        }
    }

    /// How the teddy holds itself.
    public struct Teddy: Equatable, Sendable {
        /// 1 hanging from his finger, 0 sitting.
        public var hang = 0.0
        /// Degrees its legs swing, late.
        public var legs = 0.0
        public var ears = 0.0
        /// 0 facing us, 1 turned to the light: its face is lit and its back is dark.
        public var turned = 0.0
        /// Its paw is on the music box's handle.
        public var holdsHandle = false

        public init() {}
    }

    /// Something that leaves a thing: a note of the music box, or the ring of a knock.
    public struct Mark: Equatable, Sendable {
        public let kind: MarkKind
        public let place: CGPoint
        /// From 0, as it appears, to 1, gone.
        public let age: Double

        public init(kind: MarkKind, place: CGPoint, age: Double) {
            self.kind = kind
            self.place = place
            self.age = age
        }
    }

    /// Back to front.
    public var items: [Item] = []
    public var teddy = Teddy()
    /// The handle's knob, from its axle.
    public var knob = CGPoint(x: 13, y: 0)
    /// A bucket is over the music box.
    public var isBoxCovered = false
    /// How dark the room is behind the bucket, from 0 to 1. It never gets black.
    public var dark = 0.0
    /// Where the dark begins.
    public var darkEdge = 300.0
    /// How bright each of the window's stars is.
    public var stars = [Double](repeating: 0, count: WhyPicture.starCount)
    /// How open the owl's left and right eye are.
    public var eyes = [1.0, 1.0]
    /// How far the child tips the basket, from 0 to 1.
    public var basketTip = 0.0
    /// What the child looks at; `nil` for the dad.
    public var gaze: CGPoint?
    /// A soft ring where its look goes, and how clear it is.
    public var ring: CGPoint?
    public var ringOpacity = 0.0
    /// How far the child leans over to the table, from 0 to 1, and where its hand is while it does.
    public var lean = 0.0
    public var hand: CGPoint?
    public var marks: [Mark] = []

    public static let starCount = 7

    public init() {}

    /// Where the music box's handle turns, from the box's foot.
    public static let axle = CGPoint(x: -33, y: -19)
}
