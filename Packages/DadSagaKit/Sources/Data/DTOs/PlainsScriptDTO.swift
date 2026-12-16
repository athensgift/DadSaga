/// Wire format of `Games/plains-morning.json` (ADR-0140 §3).
struct PlainsScriptDTO: Decodable, Sendable {
    struct Ways: Decodable, Sendable {
        let allFours: [GameLineDTO]
        let twoFeet: [GameLineDTO]
        let blanket: [GameLineDTO]
    }

    struct Finds: Decodable, Sendable {
        let stick: [GameLineDTO]
        let ant: [GameLineDTO]
        let shadow: [GameLineDTO]
    }

    struct Surprises: Decodable, Sendable {
        let onceRound: [GameLineDTO]
        let drum: [GameLineDTO]
        let lookBack: [GameLineDTO]
    }

    let opening: [GameLineDTO]
    let ways: Ways
    let finds: Finds
    let surprises: Surprises
    let sat: [GameLineDTO]
    let hand: [GameLineDTO]
    let closing: [GameLineDTO]
}
