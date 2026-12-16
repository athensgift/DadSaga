/// The words of the Kingdom of Why's nights (ADR-0144 §3): its stories, and what comes if he stays. A new story is words
/// alone. The Data layer checks them when it loads the script.
public struct WhyScript: Hashable, Sendable {
    public let stories: [WhyStory]
    /// The child leans back on its pillow. True of any night.
    public let pillow: [GameLine]

    public init(stories: [WhyStory], pillow: [GameLine]) {
        self.stories = stories
        self.pillow = pillow
    }

    /// What can be said about `event`.
    public func lines(for event: WhyNight.Event) -> [GameLine] {
        switch event {
        case .asked(let step): [step.question]
        case .told(let answer): [answer.tale]
        case .explained(let ending): [ending.explanation]
        case .owlSpoke(let ending): [ending.fact]
        case .leanedBack: pillow
        }
    }

    /// Every pool of lines, with a name for an error or a test to point at: a line of a story has the way that leads to it.
    public var pools: [(name: String, lines: [GameLine])] {
        stories.flatMap { story in
            Self.pools(of: story.start, named: story.id)
                + WhyThing.allCases.flatMap { first in
                    story.endings[first].map {
                        [
                            ("\(story.id).\(first.rawValue).explanation", [$0.explanation]),
                            ("\(story.id).\(first.rawValue).fact", [$0.fact])
                        ]
                    } ?? []
                }
        } + [("pillow", pillow)]
    }

    private static func pools(of step: WhyStep, named name: String) -> [(name: String, lines: [GameLine])] {
        [("\(name).why", [step.question])] + step.answers.flatMap { answer in
            let name = "\(name).\(answer.thing.rawValue)"
            return [("\(name).tale", [answer.tale])] + (answer.next.map { pools(of: $0, named: name) } ?? [])
        }
    }
}
