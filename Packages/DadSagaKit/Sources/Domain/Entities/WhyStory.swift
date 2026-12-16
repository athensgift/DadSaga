import Foundation

/// The four things of the night, in the order they come out of the toy basket. The raw values are the keys of the game's
/// script.
public enum WhyThing: String, CaseIterable, Hashable, Sendable {
    case bucket, teddy, musicBox, stick
}

/// What a thing does at the light. The raw values are the keys of the game's script: a story that names one nobody drew
/// doesn't load.
public enum WhyMove: String, CaseIterable, Hashable, Sendable {
    /// The bucket or the teddy, in front of the light.
    case stand
    /// The bucket on the teddy's head.
    case hat
    /// The bucket over the music box.
    case cover
    /// The teddy sits, then slides down against the bucket, its eyes open.
    case lieDown
    /// The teddy sits with a paw on the music box's handle.
    case holdHandle
    case play
    /// With each turn of the handle a star comes out.
    case windUp
    /// With each turn of the handle the teddy sways.
    case dance
    /// The stick, on the bucket.
    case knock
    /// The stick pushes the handle.
    case turnFromAfar

    /// What his hand still has to do once the thing is at the light.
    public enum Work: CaseIterable, Hashable, Sendable {
        case turnHandle, knock, pushHandle

        /// Quarters of one full turn, knocks, or pushes.
        public var times: Int { self == .knock ? 2 : 4 }
    }

    public var work: Work? {
        switch self {
        case .stand, .hat, .cover, .lieDown: nil
        case .holdHandle, .play, .windUp, .dance: .turnHandle
        case .knock: .knock
        case .turnFromAfar: .pushHandle
        }
    }

    public var things: [WhyThing] {
        switch self {
        case .stand: [.bucket, .teddy]
        case .hat, .cover: [.bucket]
        case .lieDown, .holdHandle: [.teddy]
        case .play, .windUp, .dance: [.musicBox]
        case .knock, .turnFromAfar: [.stick]
        }
    }

    /// What has to stand at the light already.
    public var needs: WhyThing? {
        switch self {
        case .stand, .play: nil
        case .hat, .dance: .teddy
        case .lieDown, .windUp, .knock: .bucket
        case .cover, .holdHandle, .turnFromAfar: .musicBox
        }
    }
}

/// One "why" with what can answer it: the two things on the rug.
public struct WhyStep: Hashable, Sendable {
    public let question: GameLine
    public let answers: [WhyAnswer]

    public init(question: GameLine, answers: [WhyAnswer]) {
        self.question = question
        self.answers = answers
    }

    public func answer(with thing: WhyThing) -> WhyAnswer? { answers.first { $0.thing == thing } }
}

/// A thing at the light, the tale he makes of it, and the next "why", which is about what he just did.
public struct WhyAnswer: Hashable, Sendable {
    public let thing: WhyThing
    public let move: WhyMove
    public let tale: GameLine
    /// `nil` after the last answer: he has no ideas left.
    public let next: WhyStep?

    public init(thing: WhyThing, move: WhyMove, tale: GameLine, next: WhyStep?) {
        self.thing = thing
        self.move = move
        self.tale = tale
        self.next = next
    }
}

/// The child's explanation, by the first thing he placed, and the one true thing of the night.
public struct WhyEnding: Hashable, Sendable {
    public let explanation: GameLine
    /// The owl's, and the real answer to the night's first question.
    public let fact: GameLine
    /// Where the fact was checked. No card says it, so its source stands here and not on the line (ADR-0144 §3).
    public let factSource: URL

    public init(explanation: GameLine, fact: GameLine, factSource: URL) {
        self.explanation = explanation
        self.fact = fact
        self.factSource = factSource
    }
}

/// One night's "why": a tree of eight ways, three answers each.
public struct WhyStory: Hashable, Identifiable, Sendable {
    /// How many answers he has in him.
    public static let answers = 3

    public let id: String
    public let start: WhyStep
    /// One for each thing that can come first.
    public let endings: [WhyThing: WhyEnding]

    public init(id: String, start: WhyStep, endings: [WhyThing: WhyEnding]) {
        self.id = id
        self.start = start
        self.endings = endings
    }

    /// Every way through it, each as its answers in order.
    public var ways: [[WhyAnswer]] { Self.ways(from: start) }

    private static func ways(from step: WhyStep) -> [[WhyAnswer]] {
        step.answers.flatMap { answer in
            answer.next.map { ways(from: $0).map { [answer] + $0 } } ?? [[answer]]
        }
    }
}
