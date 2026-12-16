import Domain

extension WhyScriptDTO {
    /// Throws `WhyStoryError` for a thing or a movement the game doesn't have.
    func toDomain() throws -> WhyScript {
        WhyScript(stories: try stories.map { try $0.toDomain() }, pillow: pillow.map { $0.toDomain() })
    }
}

private extension WhyScriptDTO.Story {
    func toDomain() throws -> WhyStory {
        let endings = try endings.map { thing, ending in
            (try WhyScriptDTO.thing(thing, in: id), ending.toDomain())
        }
        return WhyStory(id: id, start: try start.toDomain(in: id), endings: Dictionary(uniqueKeysWithValues: endings))
    }
}

private extension WhyScriptDTO.Step {
    func toDomain(in story: String) throws -> WhyStep {
        WhyStep(question: why.toDomain(), answers: try answers.map { try $0.toDomain(in: story) })
    }
}

private extension WhyScriptDTO.Answer {
    func toDomain(in story: String) throws -> WhyAnswer {
        guard let move = WhyMove(rawValue: move) else {
            throw WhyStoryError(storyID: story, reason: "no movement \(move)")
        }
        return WhyAnswer(
            thing: try WhyScriptDTO.thing(thing, in: story),
            move: move,
            tale: tale.toDomain(),
            next: try next?.toDomain(in: story)
        )
    }
}

private extension WhyScriptDTO.Ending {
    func toDomain() -> WhyEnding {
        WhyEnding(explanation: explanation.toDomain(), fact: fact.toDomain(), factSource: factSource)
    }
}

private extension WhyScriptDTO {
    static func thing(_ name: String, in story: String) throws -> WhyThing {
        guard let thing = WhyThing(rawValue: name) else {
            throw WhyStoryError(storyID: story, reason: "no thing \(name)")
        }
        return thing
    }
}
