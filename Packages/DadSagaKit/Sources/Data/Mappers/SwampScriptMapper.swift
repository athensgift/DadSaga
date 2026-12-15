import Domain

extension SwampScriptDTO {
    func toDomain() -> SwampScript {
        SwampScript(
            opening: opening.map { $0.toDomain() },
            comforts: [
                .feed: comforts.feed.toDomain(),
                .nappy: comforts.nappy.toDomain(),
                .rocking: comforts.rocking.toDomain(),
                .song: comforts.song.toDomain(),
                .hug: comforts.hug.toDomain()
            ],
            holding: holding.map { $0.toDomain() },
            gently: gently.map { $0.toDomain() },
            awake: awake.map { $0.toDomain() },
            drowsy: drowsy.map { $0.toDomain() },
            foundEndings: foundEndings.map { $0.toDomain() },
            unfoundEndings: unfoundEndings.map { $0.toDomain() }
        )
    }
}

private extension SwampScriptDTO.Line {
    func toDomain() -> SwampLine {
        SwampLine(text: LocalizedText(el: el, en: en), sourceCardID: sourceCardID)
    }
}

private extension SwampScriptDTO.Reactions {
    func toDomain() -> SwampScript.Reactions {
        SwampScript.Reactions(
            during: during.map { $0.toDomain() }, tried: tried.map { $0.toDomain() }, answer: answer.map { $0.toDomain() }
        )
    }
}
