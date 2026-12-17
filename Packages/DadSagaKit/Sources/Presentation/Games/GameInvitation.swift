/// Home's one-line way into the game of the world it shows (ADR-0136 §3).
public struct GameInvitation: Equatable, Sendable {
    /// Which game, with whoever is in it.
    public enum Game: Equatable, Sendable {
        case harbourEvening(HarbourPlayer)
        case plainsMorning(GamePlayers)
        case rainyDay(GamePlayers)
        case swampNight(GamePlayers)
        case whyNight(GamePlayers)
    }

    public let title: String
    public let detail: String
    /// An SF Symbol of the game's hour.
    public let symbol: String
    public let game: Game
}
