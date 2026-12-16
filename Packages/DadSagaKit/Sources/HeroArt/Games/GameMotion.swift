/// How a game's scene moves with time. No sine: HeroArt's lint keeps them out (ADR-0093).
enum GameMotion {
    /// A smooth wave from -1 to 1, once every turn.
    static func wave(_ turns: Double) -> Double {
        let place = turns - turns.rounded(.down)
        return place < 0.5 ? 16 * place * (0.5 - place) : -16 * (place - 0.5) * (1 - place)
    }

    /// 0 to 1, starting over every turn.
    static func cycle(_ turns: Double) -> Double { turns - turns.rounded(.down) }
}
