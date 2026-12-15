/// Wire format of `Games/swamp-night.json` (ADR-0133 §3).
struct SwampScriptDTO: Decodable, Sendable {
    struct Line: Decodable, Sendable {
        let el: String
        let en: String
        var sourceCardID: String?
    }

    struct Reactions: Decodable, Sendable {
        let during: [Line]
        let tried: [Line]
        let answer: [Line]
    }

    struct Comforts: Decodable, Sendable {
        let feed: Reactions
        let nappy: Reactions
        let rocking: Reactions
        let song: Reactions
        let hug: Reactions
    }

    let opening: [Line]
    let comforts: Comforts
    let holding: [Line]
    let gently: [Line]
    let awake: [Line]
    let drowsy: [Line]
    let foundEndings: [Line]
    let unfoundEndings: [Line]
}
