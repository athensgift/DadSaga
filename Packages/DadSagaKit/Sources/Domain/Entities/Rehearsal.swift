/// What the dad can rehearse with the teddy in the Harbour's evening (ADR-0137 §1), in the order he sees them. The raw
/// values are the keys of the game's script.
public enum Rehearsal: String, CaseIterable, Hashable, Sendable {
    /// The car seat, in the harbour taxi.
    case seat
    /// The cot full of gifts.
    case cot
    /// The harbour lamp that calls his people.
    case lamp
    case song
}

/// What somebody kindly put in the cot and doesn't stay there (`q-w0-sleep-space`). The raw values are the keys of the
/// game's script.
public enum HarbourGift: String, CaseIterable, Hashable, Sendable {
    case pillow, duvet, bumper
    /// The gull moves into it.
    case nest
    case wedge
    /// The two soft toys.
    case rabbit, whale
}

/// Who answers the harbour lamp, in the order the boats glow (`q-w0-your-team`). The raw values are the keys of the
/// game's script.
public enum HarbourHelper: String, CaseIterable, Hashable, Sendable {
    case food, roughHours, knowsBabies
}
