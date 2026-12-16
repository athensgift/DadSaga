/// Who is in a game that draws a child: the dad, and the child whose world is shown. How old it is drawn is the game's.
public struct GamePlayers: Equatable, Sendable {
    let dad: GameDadLook
    let child: CompanionModel
}
