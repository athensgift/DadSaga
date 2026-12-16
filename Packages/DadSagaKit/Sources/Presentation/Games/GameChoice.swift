/// A button for one of the things he can do in a game.
public struct GameChoice<ID: Hashable & Sendable>: Equatable, Identifiable, Sendable {
    public let id: ID
    public let title: String
    public let symbol: String
    /// He is doing it now.
    public let isCurrent: Bool
}
