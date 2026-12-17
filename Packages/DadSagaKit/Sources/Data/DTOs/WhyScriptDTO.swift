import Foundation

/// Wire format of `Games/why-night.json` (ADR-0144 §3).
struct WhyScriptDTO: Decodable, Sendable {
    struct Story: Decodable, Sendable {
        let id: String
        let start: Step
        let endings: [String: Ending]
    }

    struct Step: Decodable, Sendable {
        let why: GameLineDTO
        let answers: [Answer]
    }

    struct Answer: Decodable, Sendable {
        let thing: String
        let move: String
        let tale: GameLineDTO
        let next: Step?
    }

    struct Ending: Decodable, Sendable {
        let explanation: GameLineDTO
        let fact: GameLineDTO
        let factSource: URL
    }

    let stories: [Story]
    let pillow: [GameLineDTO]
}
