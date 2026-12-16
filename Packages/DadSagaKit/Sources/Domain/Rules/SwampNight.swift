/// One night in the Swamp: the baby cries and the dad finds out what it wants (ADR-0133 §1).
///
/// Pure, with no clock: the screen says how much time passed, and when its words have been read. The baby calms because it
/// is held, and that only rises, so no night can be lost (ADR-0006). What the dad does goes on only under his hand, and
/// what he lets go half way stays as he left it (ADR-0139 §1).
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
        /// The crying grew softer while he only held the baby.
        case eased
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
        /// As far as they can bring it: he has the time to read how the baby took it, and to try something else, before the
        /// crying stops by itself.
        static let triesUpTo = 0.45
    }

    /// Seconds of his gesture a comfort takes before the baby shows how it took it.
    public static func seconds(of comfort: Comfort) -> Double {
        switch comfort {
        case .feed, .rocking: 8
        case .nappy: 5
        case .song: 10
        case .hug: 6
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
        return min(1, elapsed / Self.seconds(of: current))
    }

    /// He has done all of it, and the baby shows how it took it at `goOn()`.
    public var isDone: Bool { progress >= 1 }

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
        guard offers(comfort), comfort != current, !isDone else { return }
        current = comfort
        elapsed = 0
        isAbrupt = false
    }

    /// The nappy moves with his finger: `part` of the whole change, from 0 to 1.
    public mutating func change(by part: Double) {
        guard current == .nappy, stage == .crying, part > 0 else { return }
        elapsed += part * Self.seconds(of: .nappy)
    }

    /// `seconds` pass. `handling` is his gesture for what he is doing, and counts only while he does something: with none,
    /// only the baby's calm rises.
    public mutating func advance(seconds: Double, handling: Handling = .still) -> Event? {
        guard seconds > 0 else { return nil }
        let before = mood
        let isAtIt = current != nil && handling == .gentle
        let wasAbrupt = isAbrupt
        isAbrupt = current != nil && !isDone && handling == .abrupt
        switch stage {
        case .crying:
            calm = min(Pace.settled, calm + seconds * Pace.settled / Pace.crying)
            if isAtIt { elapsed += seconds }
        case .awake:
            let rate = 1 / (isAtIt ? Pace.lulled : Pace.awake)
            calm = min(Pace.sleepy, calm + seconds * (Pace.sleepy - Pace.settled) * rate)
        case .drowsy: calm = min(1, calm + seconds * (1 - Pace.sleepy) / Pace.drowsy)
        case .inCot: break
        }
        if isAbrupt, !wasAbrupt { return .gently }
        return current == nil && mood != before ? .eased : nil
    }

    /// The words on screen have been read: how the baby took what he did, or what being held has brought. What he began and
    /// left half way isn't taken from his hands while the baby cries. Once it is awake, all he can do is hold it some way,
    /// and it may grow drowsy in any.
    public mutating func goOn() -> Event? {
        switch stage {
        case .crying:
            guard let comfort = current else { return calm >= Pace.settled ? settle(found: nil) : nil }
            guard isDone else { return nil }
            if comfort == need { return settle(found: comfort) }
            let soothing = tried.insert(comfort).inserted ? Pace.firstTry : Pace.laterTry
            calm = max(calm, min(Pace.triesUpTo, calm + soothing))
            current = nil
            return .tried(comfort)
        case .awake:
            guard calm >= Pace.sleepy else { return nil }
            stage = .drowsy
            current = nil
            return .drowsy
        case .drowsy, .inCot: return nil
        }
    }

    /// He lays it in the cot, on its back. Only a drowsy baby is laid down.
    public mutating func layDown() -> Event? {
        guard stage == .drowsy else { return nil }
        calm = 1
        stage = .inCot
        return .asleep
    }

    private mutating func settle(found: Comfort?) -> Event {
        calm = Pace.settled
        stage = .awake
        isFound = found != nil
        current = nil
        return .settled(found: found)
    }
}
