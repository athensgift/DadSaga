/// Home's one-line way into the game of the world it shows (ADR-0136 §3).
public struct GameInvitation: Equatable, Sendable {
    /// Which game, with whoever is in it.
    public enum Game: Equatable, Sendable {
        case harbour(GameDadLook)
        case swamp(GamePlayers)
        case plains(GamePlayers)
        case noLand(GamePlayers)
        case whyKingdom(GamePlayers)
    }

    /// Also the open game's name, for VoiceOver.
    public let title: String
    public let detail: String
    /// An SF Symbol of the game's hour.
    public let symbol: String
    /// The open game's only button.
    public let closeTitle: String
    public let game: Game
}
