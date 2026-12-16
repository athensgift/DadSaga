/// One line a game says, shown over its picture and read by VoiceOver (ADR-0136 §1).
public struct GameLine: Hashable, Sendable {
    public let text: LocalizedText
    /// The card a line about health or safety comes from; `nil` for a line that states nothing of the kind.
    public let sourceCardID: String?

    public init(text: LocalizedText, sourceCardID: String? = nil) {
        self.text = text
        self.sourceCardID = sourceCardID
    }
}
