/// Wire format of `Games/rainy-day.json` (ADR-0143 §3).
struct RainScriptDTO: Decodable, Sendable {
    struct Refusals: Decodable, Sendable {
        let palm: [GameLineDTO]
        let head: [GameLineDTO]
        let noodle: [GameLineDTO]
        let elsewhere: [GameLineDTO]
        let coatStand: [GameLineDTO]
    }

    struct Chose: Decodable, Sendable {
        let reach: [GameLineDTO]
        let onHand: [GameLineDTO]
        let swap: [GameLineDTO]
        let oneOfEach: [GameLineDTO]
    }

    let opening: [GameLineDTO]
    let refusals: Refusals
    let keptFeet: [GameLineDTO]
    let chose: Chose
    let bootsOn: [GameLineDTO]
    let refusedHats: [GameLineDTO]
    let bucketOn: [GameLineDTO]
    let firstSplash: [GameLineDTO]
    let goatWet: [GameLineDTO]
    let together: [GameLineDTO]
    let preferredAnother: [GameLineDTO]
    let goatsTurn: [GameLineDTO]
    let closing: [GameLineDTO]
}
