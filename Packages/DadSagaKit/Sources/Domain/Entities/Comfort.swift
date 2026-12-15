/// What the dad can try with a crying baby in the Swamp's night (ADR-0133 §1). The raw values are the keys of the
/// game's script.
public enum Comfort: String, CaseIterable, Hashable, Sendable {
    case rocking, nappy, song, hug

    /// Whether it also brings sleep to a baby who is calm and awake. A clean nappy doesn't.
    public var lulls: Bool { self != .nappy }
}
