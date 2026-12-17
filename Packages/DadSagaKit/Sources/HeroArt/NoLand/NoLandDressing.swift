import CoreGraphics

/// The porch as they dress, and at the end of the day (ADR-0143 §1). Every number goes from 0 to 1.
public struct NoLandDressing: Equatable, Sendable {
    public enum Hand: CaseIterable, Hashable, Sendable { case left, right }

    public enum Place: Equatable, Sendable {
        /// On the rack, on its peg, or among the beach things. `order`: the first or the second pair on the rack.
        case home(order: Int = 0)
        case hand(Hand)
        /// Near the child's middle the caller keeps it on the side it came from, or it would jump across and back.
        case finger(CGPoint)
        /// The child hung it on his arm.
        case arm
        /// The goat has it.
        case goat
    }

    public struct Placed: Equatable, Sendable {
        public let piece: NoLandPiece
        public let place: Place

        public init(_ piece: NoLandPiece, _ place: Place) {
            self.piece = piece
            self.place = place
        }
    }

    public enum Refusal: CaseIterable, Hashable, Sendable { case palm, head, noodle, elsewhere, coatStand }

    /// How it chooses its boots.
    public enum Answer: CaseIterable, Hashable, Sendable { case reach, onHand, swap, oneOfEach }

    public enum Goat: CaseIterable, Hashable, Sendable { case stares, sniffs, licksRain }

    /// What the child does.
    public enum Child: Equatable, Sendable {
        /// It looks at the rain, and at him.
        case waiting
        /// As much of a "no" as the piece is near. `from`: where the piece is, for its palm to meet it.
        case refusing(Refusal, Double, from: CGPoint?)
        /// At one hand, at the other, and at him.
        case looking
        /// It answers: `hand` holds the pair it wants, or the one whose boot goes on first.
        case choosing(Answer, hand: Hand, Double)
        /// It holds out a foot for the next boot.
        case holdingOutFoot
        /// "No" to one hat, "no" to the other, and both hands on its own head.
        case refusingHats([Refusal], Double)
        /// It looks at the bucket, for as long as it takes.
        case wantingBucket
        case keepingFeet
        /// Up, with a hand for his finger.
        case leaving(Double)
        /// At the end: wrapped in a towel.
        case wrapped
    }

    public var pieces: [Placed]
    public var child: Child
    public var coat: NoLandCoat
    /// What it wears, in the order they went on.
    public var boots: [NoLandBoots]
    public var hasBucket: Bool
    public var goat: Goat

    public init(
        pieces: [Placed], child: Child, coat: NoLandCoat, boots: [NoLandBoots] = [], hasBucket: Bool = false, goat: Goat
    ) {
        self.pieces = pieces
        self.child = child
        self.coat = coat
        self.boots = boots
        self.hasBucket = hasBucket
        self.goat = goat
    }

    var isOver: Bool { child == .wrapped }
}

/// Where things are on the porch, for his finger to find them, in the canvas's units.
public enum NoLandPorch {
    /// The child's middle, where a piece pushed onto it gets its whole "no", and how near that is.
    public static let child = CGPoint(x: 195, y: 200)
    public static let reach = 62.0
    /// From here in, the "no" begins to grow.
    public static let noticed = 108.0
    /// Its feet.
    public static let feet = CGPoint(x: 195, y: 268)

    public static func hand(_ hand: NoLandDressing.Hand) -> CGPoint { CGPoint(x: hand == .left ? 88 : 302, y: 180) }

    /// Where a piece is seen while the child says "no" to it: it stops against the "no", on the side it came from, and never
    /// covers the child's face.
    static func stopped(_ point: CGPoint) -> CGPoint {
        let across = point.x - child.x, down = point.y - child.y
        let least = max(0, stop * stop - down * down).squareRoot()
        return CGPoint(x: child.x + (across < 0 ? -1 : 1) * max(abs(across), least), y: point.y)
    }

    private static let stop = 86.0

    /// On his upper arm, over whatever his hand holds.
    public static let arm = CGPoint(x: 124, y: 112)
    /// Where the child's hand has his finger as they go down the step, and how far down it is.
    static let together = CGPoint(x: 240, y: 214)
    static let down = 24.0

    /// Where `piece` waits.
    public static func home(_ piece: NoLandPiece, order: Int) -> CGPoint {
        switch piece {
        case .boots, .boot: CGPoint(x: order == 0 ? 36 : 101, y: 260)
        case .woollyHat: CGPoint(x: 28, y: 100)
        case .rainHat: CGPoint(x: 360, y: 100)
        case .bucket: CGPoint(x: 338, y: 262)
        }
    }

    /// The floor's front edge, where the child sits, and the dad's figure.
    static let edge = 246.0
    static let figures = 1.9
    static let dad = CGPoint(x: 195, y: 119)
    static let rail = 172.0
}
