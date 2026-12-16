/// Where a game is, for the screen: its script being read, not read, or a scene of it (ADR-0136 §1).
public enum GameState<Scene: Equatable & Sendable>: Equatable, Sendable {
    case loading
    case failed(LoadFailure)
    case playing(Scene)
}

/// What the screen around the picture reads of a game and tells it (ADR-0136 §2). The rules, the words and the gestures
/// are each game's own: this is no engine, and nothing here knows what the game is about.
@MainActor
protocol PlayableGame: AnyObject {
    associatedtype Scene: Equatable & Sendable

    var state: GameState<Scene> { get }
    var line: NarratedLine? { get }
    /// Goes up for each soft tap on the phone.
    var taps: Int { get }
    /// Whether it hasn't ended yet: the screen stays on.
    var isPlaying: Bool { get }
    var closeTitle: String { get }

    func onAppear() async
    /// `seconds` passed on screen.
    func tick(seconds: Double)
    /// The app left the screen, or is back.
    func appIsActive(_ isActive: Bool)
    func close()
}
