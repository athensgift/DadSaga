/// What the dad can try with a crying baby in the Swamp's night (ADR-0133 §1), in the order he sees them: food is the
/// first on the list. The raw values are the keys of the game's script.
public enum Comfort: String, CaseIterable, Hashable, Sendable {
    case feed, nappy, rocking, song, hug

    /// Whether it also brings sleep to a baby who is calm and awake. A clean nappy doesn't, and milk is never shown as
    /// a way to sleep.
    public var lulls: Bool { self != .nappy && self != .feed }
}
