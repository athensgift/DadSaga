import Domain

/// The night as the screen's words and buttons show it. The picture changes with every frame, so the view model has it
/// apart.
public struct WhyNightScene: Equatable, Sendable {
    /// The picture for VoiceOver: what stands where, and what the child is at.
    public let spoken: String
    public let help: GameHelp?
    /// What lies on the rug, while he owes the child an answer.
    public let things: [GameChoice<WhyThing>]
    /// The button that asks the child, and whether it is all there is left to do.
    public let askBack: AskBack?
    public let ending: GameEnding?

    public struct AskBack: Equatable, Sendable {
        public let title: String
        public let isNext: Bool
    }
}

/// The last night, for as long as the app is open: the next one is another story, while there is another (ADR-0144 §1). Make
/// one for the whole app. Nothing of it is stored.
@MainActor
public final class LastWhyNight {
    var night: WhyNight?

    public init() {}
}
