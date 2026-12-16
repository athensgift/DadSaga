import Domain

/// Who is in the Harbour's evening: the dad, and nobody else. No child is drawn, so it is for any dad (ADR-0137 §1).
public struct HarbourPlayer: Equatable, Sendable {
    let dad: GameDadLook
    /// Only the first line asks.
    let isChildBorn: Bool
}

/// The evening as the screen's words and buttons show it. The picture changes many times a second, so the view model has
/// it apart.
public struct HarbourEveningScene: Equatable, Sendable {
    /// The picture for VoiceOver: where they are.
    public let spoken: String
    /// What is left to rehearse, while he can choose.
    public let rehearsals: [GameChoice<String>]
    public let help: GameHelp?
    /// The button that goes straight to the sea.
    public let enough: String?
    public let ending: GameEnding?
}

/// The last evening, for as long as the app is open: the next one is never the same (ADR-0137 §2). Make one for the whole
/// app. Nothing of it is stored.
@MainActor
public final class LastHarbourEvening {
    var evening: HarbourEvening?

    public init() {}
}
