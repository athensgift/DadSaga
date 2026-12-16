import Domain

extension GameLineDTO {
    func toDomain() -> GameLine {
        GameLine(text: LocalizedText(el: el, en: en), sourceCardID: sourceCardID)
    }
}
