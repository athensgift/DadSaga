/// Wire format of `Games/harbour-evening.json` (ADR-0137 §3).
struct HarbourScriptDTO: Decodable, Sendable {
    struct Seat: Decodable, Sendable {
        let start: [GameLineDTO]
        let gull: [GameLineDTO]
        let lowered: [GameLineDTO]
        let straightened: [GameLineDTO]
        let buckled: [GameLineDTO]
        let liftedOut: [GameLineDTO]
    }

    struct Gifts: Decodable, Sendable {
        let pillow: [GameLineDTO]
        let duvet: [GameLineDTO]
        let bumper: [GameLineDTO]
        let nest: [GameLineDTO]
        let wedge: [GameLineDTO]
        let rabbit: [GameLineDTO]
        let whale: [GameLineDTO]
    }

    struct Cot: Decodable, Sendable {
        let start: [GameLineDTO]
        let gifts: Gifts
        let mattress: [GameLineDTO]
        let turnedDown: [GameLineDTO]
    }

    struct Lamp: Decodable, Sendable {
        let start: [GameLineDTO]
        let food: [GameLineDTO]
        let roughHours: [GameLineDTO]
        let knowsBabies: [GameLineDTO]
    }

    struct Song: Decodable, Sendable {
        let start: [GameLineDTO]
        let verse: [GameLineDTO]
        let chorus: [GameLineDTO]
    }

    let opening: [GameLineDTO]
    let openingBorn: [GameLineDTO]
    let crate: [GameLineDTO]
    let choosing: [GameLineDTO]
    let gently: [GameLineDTO]
    let seat: Seat
    let cot: Cot
    let lamp: Lamp
    let song: Song
    let sea: [GameLineDTO]
    let closing: [GameLineDTO]
}
