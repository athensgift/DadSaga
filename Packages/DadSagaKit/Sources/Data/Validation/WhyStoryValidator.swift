import Domain

/// A story of the Kingdom of Why that can't be played to its end. Not a `ContentDataError`: those are the catalog's, which
/// Android's validator shares.
struct WhyStoryError: Error, Equatable {
    let storyID: String
    let reason: String
}

/// Checks the stories' shape as they load (ADR-0144 §3): nothing on the rug is ever without its answer, every way has
/// three of them, and every one ends.
enum WhyStoryValidator {
    /// Throws `WhyStoryError`, with the first thing that is wrong.
    static func validate(_ stories: [WhyStory]) throws {
        guard !stories.isEmpty else { throw WhyStoryError(storyID: "", reason: "no story") }
        if let twice = Dictionary(grouping: stories, by: \.id).first(where: { $0.value.count > 1 }) {
            throw WhyStoryError(storyID: twice.key, reason: "an id used twice")
        }
        for story in stories {
            if let reason = flaw(of: story.start, after: [], left: nil) ?? flaw(ofEndings: story) {
                throw WhyStoryError(storyID: story.id, reason: reason)
            }
        }
    }

    /// `left` is the thing of the step before that he didn't take: it is still on the rug.
    private static func flaw(of step: WhyStep, after way: [WhyThing], left: WhyThing?) -> String? {
        let place = (way.isEmpty ? ["start"] : way.map(\.rawValue)).joined(separator: ".")
        let things = step.answers.map(\.thing)
        guard things.count == 2, Set(things).count == 2 else { return "\(place): two things on the rug" }
        guard Set(things).isDisjoint(with: way) else { return "\(place): a thing is used once" }
        if let left, !things.contains(left) { return "\(place): no answer with the \(left.rawValue)" }
        for (answer, other) in zip(step.answers, things.reversed()) {
            let name = "\(place).\(answer.thing.rawValue)"
            guard answer.move.things.contains(answer.thing), answer.move.needs.map(way.contains) ?? true,
                  (answer.move == .stand) == way.isEmpty
            else { return "\(name): can't \(answer.move.rawValue) here" }
            let after = way + [answer.thing]
            guard (answer.next == nil) == (after.count == WhyStory.answers) else { return "\(name): three answers" }
            if let flaw = answer.next.flatMap({ flaw(of: $0, after: after, left: other) }) { return flaw }
        }
        return nil
    }

    /// The child has something to do with whatever came first: only the bucket and the teddy can.
    private static func flaw(ofEndings story: WhyStory) -> String? {
        let first = Set(story.start.answers.map(\.thing))
        return first == Set(story.endings.keys) ? nil : "endings: one for each first thing"
    }
}
