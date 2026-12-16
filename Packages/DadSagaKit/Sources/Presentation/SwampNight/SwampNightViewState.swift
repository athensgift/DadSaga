/// The night as the screen shows it now. How calm the baby is and his gestures change many times a second, so the view
/// model has them apart.
public struct SwampNightScene: Equatable, Sendable {
    /// How the baby is.
    public enum Mood: CaseIterable, Hashable, Sendable {
        case crying, sobbing, sniffling, awake, drowsy, asleep
    }

    public enum Picture: Equatable, Sendable {
        case holding, rocking, singing, hugging, feeding
        /// The nappy, from 0 to 1 of the way to a clean one.
        case changing
        case inCot
    }

    public let mood: Mood
    public let picture: Picture
    /// Notes rise around him: he has begun to sing.
    public let hasNotes: Bool
    /// The picture for VoiceOver: how the baby is.
    public let spoken: String
    public let comforts: [GameChoice<SwampComfort>]
    /// The words on screen have been read, so he can change his mind.
    public let canChoose: Bool
    /// What to do now, and for what he has begun, the button that does it for him.
    public let help: GameHelp?
    /// The button that lays the baby down, once it is drowsy.
    public let layDown: String?
    /// The baby sleeps.
    public let ending: GameEnding?
}

/// What he can do for the baby.
public enum SwampComfort: Hashable, Sendable { case feed, nappy, rock, sing, hug }
