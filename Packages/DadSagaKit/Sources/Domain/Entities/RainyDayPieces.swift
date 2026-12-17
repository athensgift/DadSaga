/// The boots by the door: three pairs, and two of them are offered each day.
public enum RainBoots: CaseIterable, Hashable, Sendable {
    case stripes, spots, frogs
}

/// The coat the child wears from the start. He never offered it: the day begins after that (ADR-0143 §1).
public enum RainCoat: CaseIterable, Hashable, Sendable {
    case plain, spots, stripes
}

/// What his finger can carry to the child.
public enum RainPiece: Hashable, Sendable {
    case boots(RainBoots)
    case woollyHat
    case rainHat
    /// From the beach things in the corner. It isn't a hat, which is why it is wanted.
    case bucket
}

/// Which of his two open hands.
public enum RainHand: CaseIterable, Hashable, Sendable {
    case left, right
}

/// The child's "no", in a costume (ADR-0143 §2): never a word, so it is true of one who doesn't speak yet. Each grows as
/// the piece comes near and melts as it goes back. The raw values are the keys of the game's script.
public enum RainRefusal: String, CaseIterable, Hashable, Sendable {
    /// A flat hand, like a traffic cop's.
    case palm
    /// The whole head shakes, eyes shut.
    case head
    /// It goes soft and slides down the step.
    case noodle
    /// Arms folded, it studies the sky.
    case elsewhere
    /// It hangs the piece on his arm.
    case coatStand
}

/// How the child chooses its boots today. Nothing he does changes it. The raw values are the keys of the game's script.
public enum BootsAnswer: String, CaseIterable, Hashable, Sendable {
    /// It reaches for one.
    case reach
    /// It puts one on its hand first.
    case onHand
    /// It takes one pair, and swaps it.
    case swap
    /// One boot of each.
    case oneOfEach
}

/// What the goat does behind its fence while they dress.
public enum GoatMood: CaseIterable, Hashable, Sendable {
    case stares, sniffs, licksRain
}

/// A puddle on the house side of the fence, never above the ankle. Places are as on the Plains' lawn: seen from above, in
/// widths of the yard.
public struct Puddle: Hashable, Sendable {
    public enum Size: Int, CaseIterable, Hashable, Sendable {
        /// The raw value is how many splashes it holds.
        case small = 2, middle, big
    }

    public let place: LawnSpot
    public let size: Size
    /// How many splashes are left in it. At 0 it is mud.
    public internal(set) var water: Int

    init(_ size: Size, x: Double, y: Double) {
        place = LawnSpot(x: x, y: y)
        self.size = size
        water = size.rawValue
    }

    /// Full at 1, mud at 0.
    public var fill: Double { Double(water) / Double(size.rawValue) }
}

/// Where the rain has left its puddles today.
public enum RainYard: CaseIterable, Hashable, Sendable {
    case bigInFront, bigInTheMiddle, bigAtTheBack

    var puddles: [Puddle] {
        switch self {
        case .bigInFront:
            [Puddle(.big, x: 0.60, y: 0.12), Puddle(.middle, x: 0.22, y: 0.16), Puddle(.small, x: 0.38, y: 0.46),
             Puddle(.middle, x: 0.78, y: 0.48)]
        case .bigInTheMiddle:
            [Puddle(.big, x: 0.48, y: 0.28), Puddle(.small, x: 0.16, y: 0.12), Puddle(.middle, x: 0.82, y: 0.14),
             Puddle(.small, x: 0.18, y: 0.50), Puddle(.small, x: 0.80, y: 0.50)]
        case .bigAtTheBack:
            [Puddle(.big, x: 0.34, y: 0.48), Puddle(.middle, x: 0.28, y: 0.12), Puddle(.small, x: 0.60, y: 0.22),
             Puddle(.middle, x: 0.80, y: 0.44)]
        }
    }
}
