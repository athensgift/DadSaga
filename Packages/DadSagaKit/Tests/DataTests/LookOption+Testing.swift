import Domain

extension LookOption {
    /// Every option the Domain knows, the dad's and a child's, as valid content names them.
    static let everyOption = LookPart.allCases.flatMap { part in
        part.optionIDs.map { LookOption(part: part, id: $0, title: LocalizedText(el: "x", en: "x")) }
    }
}
