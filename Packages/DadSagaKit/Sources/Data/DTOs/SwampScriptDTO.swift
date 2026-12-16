/// Wire format of `Games/swamp-night.json` (ADR-0133 §3).
struct SwampScriptDTO: Decodable, Sendable {
    struct Reactions: Decodable, Sendable {
        let during: [GameLineDTO]
        let tried: [GameLineDTO]
        let answer: [GameLineDTO]
    }

    struct Comforts: Decodable, Sendable {
        let feed: Reactions
        let nappy: Reactions
        let rocking: Reactions
        let song: Reactions
        let hug: Reactions
    }

    let opening: [GameLineDTO]
    let comforts: Comforts
    let holding: [GameLineDTO]
    let gently: [GameLineDTO]
    let awake: [GameLineDTO]
    let drowsy: [GameLineDTO]
    let foundEndings: [GameLineDTO]
    let unfoundEndings: [GameLineDTO]
}
