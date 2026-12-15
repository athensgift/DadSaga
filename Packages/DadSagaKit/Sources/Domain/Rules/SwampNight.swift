/// One night in the Swamp: the baby cries and the dad finds out what it wants (ADR-0133 §1).
///
/// Pure, with no clock: the screen says how much time passed. Calm only rises, whatever he does, and being held is
/// enough in the end, so every night ends with the baby in its cot and none can be lost (ADR-0006).
public struct SwampNight: Hashable, Sendable {
    /// The world it is played in.
    public static let worldID = "w1-swamp"

    public enum Stage: Hashable, Sendable {
        case crying
        /// Not crying, not sleeping either.
        case awake
        /// Heavy eyelids: time for the cot.
        case drowsy
        /// Asleep on its back, in its own cot.
        case inCot
    }

    /// How the baby is, as its face shows it.
    public enum Mood: CaseIterable, Hashable, Sendable {
        case crying, sobbing, sniffling, awake, drowsy, asleep
    }

    /// What just happened, for the screen to say.
    public enum Event: Hashable, Sendable {
        /// That wasn't it, and the baby is a little calmer.
        case tried(Comfort)
        /// The crying stopped: with tonight's answer, or by itself in his arms.
        case settled(found: Comfort?)
        /// The phone moved abruptly; the swaying waits.
        case gently
        case drowsy
        case asleep
    }

    /// The speed of the night, in one place. Starting values, to be tuned when the owner plays.
    enum Pace {
        /// Where each stage ends, of a calm from 0 to 1.
        static let settled = 0.6
        static let sleepy = 0.9
        /// Seconds each stage takes when he only holds the baby.
        static let crying = 60.0
        static let awake = 25.0
        static let drowsy = 10.0
        /// Seconds from awake to heavy eyelids when he also rocks, sings or cuddles.
        static let lulled = 15.0
        /// What a comfort that isn't the answer brings, the first time and after that.
        static let firstTry = 0.1
        static let laterTry = 0.03
        /// As far as they can bring it: he has a moment to see how the baby took it before the crying stops by itself.
        static let triesUpTo = 0.56

        /// With no gesture of his, whatever he started goes on by itself, more slowly. The nappy barely moves: it is his
        /// finger's to slide.
        static func byItself(_ comfort: Comfort) -> Double { comfort == .nappy ? 0.2 : 0.5 }

        /// Seconds a comfort takes, with his gesture, before the baby shows how it took it.
        static func length(of comfort: Comfort) -> Double {
            switch comfort {
            case .feed, .rocking: 8
            case .nappy: 5
            case .song: 10
            case .hug: 6
            }
        }
    }

    /// What the baby wants tonight.
    public let need: Comfort
    public private(set) var stage = Stage.crying
    /// 0 when the night starts, 1 asleep. It never falls.
    public private(set) var calm = 0.0
    /// What he is doing; `nil` while he only holds the baby.
    public private(set) var current: Comfort?
    /// Whether it was he who found what the baby wanted.
    public private(set) var isFound = false
    private var elapsed = 0.0
    private var tried: Set<Comfort> = []
    private var isAbrupt = false
    /// Whether the current comfort began while the baby still had crying to do: only then is it waited for.
    private var isWaitedFor = false

    public init(need: Comfort) {
        self.need = need
    }

    /// What tonight's baby may want, never the same twice in a row.
    public static func needs(after last: Comfort?) -> [Comfort] {
        Comfort.allCases.filter { $0 != last }
    }

    public var mood: Mood {
        switch stage {
        case .crying where calm < Pace.settled / 3: .crying
        case .crying where calm < Pace.settled * 2 / 3: .sobbing
        case .crying: .sniffling
        case .awake: .awake
        case .drowsy: .drowsy
        case .inCot: .asleep
        }
    }

    /// How far what he is doing has come while the baby cries, from 0 to 1.
    public var progress: Double {
        guard stage == .crying, let current else { return 0 }
        return min(1, elapsed / Pace.length(of: current))
    }

    /// Whether he can start `comfort` now.
    public func offers(_ comfort: Comfort) -> Bool {
        switch stage {
        case .crying: true
        case .awake: comfort.lulls
        case .drowsy, .inCot: false
        }
    }

    /// He starts something, dropping what he was doing. Doing it already changes nothing.
    public mutating func start(_ comfort: Comfort) {
        guard offers(comfort), comfort != current else { return }
        current = comfort
        elapsed = 0
        isAbrupt = false
        isWaitedFor = calm < Pace.settled
    }

    /// The nappy moves with his finger: `part` of the whole change, from 0 to 1.
    public mutating func change(by part: Double) {
        guard current == .nappy, stage == .crying, part > 0 else { return }
        elapsed += part * Pace.length(of: .nappy)
    }

    /// `seconds` pass. `handling` is his gesture for what he is doing, and counts only while he does something.
    public mutating func advance(seconds: Double, handling: Handling = .still) -> [Event] {
        guard seconds > 0 else { return [] }
        var events: [Event] = []
        if current != nil {
            if handling == .abrupt, !isAbrupt { events.append(.gently) }
            isAbrupt = handling == .abrupt
        }
        switch stage {
        case .crying: events += cry(seconds: seconds, handling: handling)
        case .awake: events += lull(seconds: seconds, handling: handling)
        case .drowsy:
            calm = min(1, calm + seconds * (1 - Pace.sleepy) / Pace.drowsy)
            if calm >= 1 { events += layDown() }
        case .inCot: break
        }
        return events
    }

    /// Into the cot, on its back. Only a drowsy baby is laid down.
    public mutating func layDown() -> [Event] {
        guard stage == .drowsy else { return [] }
        calm = 1
        stage = .inCot
        return [.asleep]
    }

    private mutating func cry(seconds: Double, handling: Handling) -> [Event] {
        calm = min(Pace.settled, calm + seconds * Pace.settled / Pace.crying)
        if let comfort = current {
            elapsed += seconds * pace(of: comfort, handling)
            if elapsed >= Pace.length(of: comfort) {
                if comfort == need { return settle(found: comfort) }
                let soothing = tried.insert(comfort).inserted ? Pace.firstTry : Pace.laterTry
                calm = max(calm, min(Pace.triesUpTo, calm + soothing))
                current = nil
                return [.tried(comfort)]
            }
            // Held long enough to calm down by itself, but he is doing the very thing it wanted, or is halfway through
            // a nappy or a bottle: that ends first. One begun after that isn't waited for, or changing his mind could
            // hold the night open forever.
            if isWaitedFor, !isAbrupt, comfort == need || comfort == .nappy || comfort == .feed { return [] }
        }
        return calm >= Pace.settled ? settle(found: nil) : []
    }

    private func pace(of comfort: Comfort, _ handling: Handling) -> Double {
        switch handling {
        case .gentle: 1
        case .still: Pace.byItself(comfort)
        case .abrupt: 0
        }
    }

    private mutating func settle(found: Comfort?) -> [Event] {
        calm = Pace.settled
        stage = .awake
        isFound = found != nil
        current = nil
        isAbrupt = false
        return [.settled(found: found)]
    }

    private mutating func lull(seconds: Double, handling: Handling) -> [Event] {
        let lulling = current.map { pace(of: $0, handling) } ?? 0
        let rate = 1 / Pace.awake + (1 / Pace.lulled - 1 / Pace.awake) * lulling
        calm = min(Pace.sleepy, calm + seconds * (Pace.sleepy - Pace.settled) * rate)
        guard calm >= Pace.sleepy else { return [] }
        stage = .drowsy
        current = nil
        isAbrupt = false
        return [.drowsy]
    }
}
