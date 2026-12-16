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
    /// Goes up for each firm one, such as a buckle that shuts.
    var clicks: Int { get }
    /// Whether the phone must not lock by itself now.
    var keepsScreenOn: Bool { get }
    var closeTitle: String { get }
    /// What a tap on the line does once he has read it, for VoiceOver.
    var goOnTitle: String { get }

    func onAppear() async
    /// `seconds` passed on screen.
    func tick(seconds: Double)
    /// He has read the line.
    func goOn()
    /// The app left the screen, or is back.
    func appIsActive(_ isActive: Bool)
    func close()
}

extension PlayableGame {
    /// Left alone for so many seconds, the phone may lock as usual.
    static var untouchedSeconds: Double { 120 }
    var clicks: Int { 0 }
}

/// What to do with his finger now, and a button that does it for him.
public struct GameHelp: Equatable, Sendable {
    /// `nil` where the line says it already.
    public let hint: String?
    public let action: String?
}

/// The game is over: he can play another or leave.
public struct GameEnding: Equatable, Sendable {
    public let another: String
    public let leave: String
}
