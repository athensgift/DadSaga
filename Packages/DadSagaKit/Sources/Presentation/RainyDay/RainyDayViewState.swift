import Domain

/// The day as the screen's words and buttons show it. The picture changes many times a second, so the view model has it
/// apart.
public struct RainyDayScene: Equatable, Sendable {
    /// The picture for VoiceOver: what the child is at.
    public let spoken: String
    public let help: GameHelp?
    /// The long press, for a dad with a button.
    public let bigSplash: String?
    public let ending: GameEnding?
}

/// The last rainy day, for as long as the app is open: the next one is never the same (ADR-0143 §2). Make one for the whole
/// app. Nothing of it is stored.
@MainActor
public final class LastRainyDay {
    var day: RainyDay?

    public init() {}
}
