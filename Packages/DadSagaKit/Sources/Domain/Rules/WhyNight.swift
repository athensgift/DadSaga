/// One night in the Kingdom of Why: a child's "why", three answers his hand gives with toys at the night light, and the
/// child's own (ADR-0144 §1).
///
/// Pure, with no clock and no chance of its own: the screen says how much time passed, what he did and when its words have
/// been read. Nothing of his happens without him, and the rules never ask how well he did it (ADR-0006). His hand may run
/// ahead of the words: they catch up, one at a time.
public struct WhyNight: Hashable, Sendable {
    /// The world it is played in.
    public static let worldID = "w4-why-kingdom"

    /// What the words are at.
    public enum Step: Hashable, Sendable {
        /// The child's "why", from 0. It waits for a thing at the light for as long as it takes.
        case why(Int)
        /// What he says about his answer to that one. The last one waits for him to ask.
        case tale(Int)
        /// He has asked "What do you think?", and the child moves the first thing he placed.
        case explaining
        case owl
        /// The child leans back: the end, for as long as he stays.
        case pillow
    }

    /// What just happened, for the screen to say.
    public enum Event: Hashable, Sendable {
        case asked(WhyStep)
        case told(WhyAnswer)
        case explained(WhyEnding)
        case owlSpoke(WhyEnding)
        case leanedBack
    }

    /// In seconds, in one place. Starting values, from the prototype.
    enum Pace {
        /// A thing that has just been let go comes to rest before anything is said about it.
        static let settling = 0.9
        /// The child reaches over, moves the thing and leans back.
        static let explaining = 4.0
    }

    public let story: WhyStory
    public private(set) var step = Step.why(0)
    /// His answers so far, in order.
    public private(set) var way: [WhyAnswer] = []
    /// What lies on each of the rug's two places.
    public private(set) var rug: [WhyThing?]
    /// How far his hand has come with what the last thing asks of it, from 0 to 1.
    public private(set) var work = 1.0
    /// How far the child's explanation has come, from 0 to 1.
    public private(set) var explanation = 0.0
    private var settled = 0.0

    init(story: WhyStory, isSwapped: Bool) {
        self.story = story
        let things = story.start.answers.map(\.thing)
        rug = isSwapped ? things.reversed() : things
    }

    /// Tonight's, never the story of the last one while there is another. `stories` has at least one, and `random` gives a
    /// number from 0 up to, not including, its own.
    public static func next(after last: WhyNight?, from stories: [WhyStory], random: (Int) -> Int) -> WhyNight {
        let others = stories.filter { $0.id != last?.story.id }
        let choices = others.isEmpty ? stories : others
        return WhyNight(story: choices[random(choices.count)], isSwapped: random(2) == 1)
    }

    /// The first "why", before anything has happened.
    public var opening: Event { .asked(story.start) }

    /// The "why" that the next thing at the light answers; `nil` when he has no ideas left or has asked.
    public var open: WhyStep? {
        guard isHisTurn else { return nil }
        return way.isEmpty ? story.start : way.last?.next
    }

    /// What the last thing at the light still asks of his hand.
    public var pending: WhyMove.Work? { isHisTurn && work < 1 ? way.last?.move.work : nil }

    /// "What do you think?" can be asked: from the second "why" on, when all he has answered has been told.
    public var canAskBack: Bool {
        switch step {
        case .why(let index), .tale(let index): index > 0 && way.count == told
        case .explaining, .owl, .pillow: false
        }
    }

    /// How many of his tales have been told, for the owl's eyes.
    public var told: Int {
        switch step {
        case .why(let index): index
        case .tale(let index): index + 1
        case .explaining, .owl, .pillow: way.count
        }
    }

    /// He let `thing` go at the light. The answer is what it does there; `nil` for one that isn't on the rug.
    public mutating func stand(_ thing: WhyThing) -> WhyMove? {
        guard let answer = open?.answer(with: thing), let place = rug.firstIndex(of: thing) else { return nil }
        way.append(answer)
        rug[place] = nil
        // What he left half done stays so: he has gone on.
        work = answer.move.work == nil ? 1 : 0
        settled = 0
        // After the last answer the basket takes what is left.
        if answer.next == nil { rug = [nil, nil] }
        return answer.move
    }

    /// His hand, or a button, did `times` more of what the last thing asks. What he does after that is play.
    public mutating func doWork(times: Int = 1) {
        guard times > 0, let pending else { return }
        work = min(1, work + Double(times) / Double(pending.times))
    }

    /// `seconds` pass. Only what isn't his goes on.
    public mutating func advance(seconds: Double) {
        guard seconds > 0 else { return }
        if work >= 1 { settled += seconds }
        if step == .explaining { explanation = min(1, explanation + seconds / Pace.explaining) }
    }

    /// "What do you think?" The child answers with its hands.
    public mutating func askBack() -> Event? {
        guard canAskBack, let ending else { return nil }
        step = .explaining
        rug = [nil, nil]
        return .explained(ending)
    }

    /// The words on screen have been read: the next can come, if there is something to say.
    public mutating func goOn() -> Event? {
        switch step {
        case .why(let index):
            guard isAnswered(index) else { return nil }
            step = .tale(index)
            return .told(way[index])
        case .tale(let index):
            guard let next = way[index].next else { return nil }
            step = .why(index + 1)
            rollOut(next)
            return .asked(next)
        case .explaining:
            guard explanation >= 1, let ending else { return nil }
            step = .owl
            return .owlSpoke(ending)
        case .owl:
            step = .pillow
            return .leanedBack
        case .pillow: return nil
        }
    }
}

private extension WhyNight {
    var isHisTurn: Bool {
        switch step {
        case .why, .tale: true
        case .explaining, .owl, .pillow: false
        }
    }

    var ending: WhyEnding? { way.first.flatMap { story.endings[$0.thing] } }

    func isAnswered(_ index: Int) -> Bool {
        index < way.count - 1 || (index == way.count - 1 && work >= 1 && settled >= Pace.settling)
    }

    /// The child tips the basket, and the one thing of `step` that isn't out yet rolls onto the free place.
    mutating func rollOut(_ step: WhyStep) {
        let out = Set(rug.compactMap(\.self) + way.map(\.thing))
        guard way.last?.next != nil, let new = step.answers.map(\.thing).first(where: { !out.contains($0) }),
              let free = rug.firstIndex(of: nil) else { return }
        rug[free] = new
    }
}
