/// How they set off this morning, as the dad says. Three ways to spend a morning, not three levels: the app never guesses
/// and never keeps it (ADR-0140 §1). The raw values are the keys of the game's script.
public enum PlainsWay: String, CaseIterable, Hashable, Sendable {
    case allFours, twoFeet
    /// The child sits on it and leans where it wants; he slides it.
    case blanket
}

/// What the child stops for, a toy under his finger. The raw values are the keys of the game's script.
public enum PlainsFind: String, CaseIterable, Hashable, Sendable {
    /// It gives it to him, wants it back, and gives it to him again.
    case stick
    /// It walks with its crumb over the blade of grass he holds for it, never on anybody's skin: some ants sting.
    case ant
    /// The shadow of his hand, which can't be caught.
    case shadow
}

/// The one thing of its own the child does on the way. The raw values are the keys of the game's script.
public enum PlainsSurprise: String, CaseIterable, Hashable, Sendable {
    /// All the way round his hand.
    case onceRound
    /// Both palms on the grass.
    case drum
    /// At their two lines in the dew.
    case lookBack
}
