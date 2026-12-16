import Domain

/// The morning as the screen's words and buttons show it. The picture changes many times a second, so the view model has
/// it apart.
public struct PlainsMorningScene: Equatable, Sendable {
    /// The picture for VoiceOver: where they are.
    public let spoken: String
    /// How they can set off, while he says.
    public let ways: [GameChoice<PlainsWay>]
    public let help: GameHelp?
    public let ending: GameEnding?
}

/// The last morning, for as long as the app is open: the next one is never the same (ADR-0140 §2). Make one for the whole
/// app. Nothing of it is stored.
@MainActor
public final class LastPlainsMorning {
    var morning: PlainsMorning?

    public init() {}
}
