/// Wire format of one line in a game's script, `Games/*.json` (ADR-0136 §1).
struct GameLineDTO: Decodable, Sendable {
    let el: String
    let en: String
    var sourceCardID: String?
}
