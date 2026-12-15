public enum SwampNightState: Equatable, Sendable {
    case loading
    case failed(LoadFailure)
    case playing(SwampNightScene)
}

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
        case changing(progress: Double)
        case inCot
    }

    /// The gesture for what he is doing, and for rocking a button that does it for him.
    public struct Help: Equatable, Sendable {
        public let hint: String
        public let rockOnce: String?
    }

    /// The baby sleeps: he can play another night or leave.
    public struct Ending: Equatable, Sendable {
        public let another: String
        public let goodNight: String
    }

    public let mood: Mood
    public let picture: Picture
    /// The picture for VoiceOver: how the baby is.
    public let spoken: String
    public let comforts: [SwampComfortChoice]
    public let help: Help?
    /// The button that lays the baby down, once it is drowsy.
    public let layDown: String?
    public let ending: Ending?
}

/// What he can do for the baby.
public enum SwampComfort: Hashable, Sendable { case feed, nappy, rock, sing, hug }

/// A button for one of them.
public struct SwampComfortChoice: Equatable, Identifiable, Sendable {
    public let id: SwampComfort
    public let title: String
    public let symbol: String
    /// He is doing it now.
    public let isCurrent: Bool
}

/// What the night says now. Its id changes with every line, so the same words twice are still news.
public struct SwampNightLine: Equatable, Identifiable, Sendable {
    public let id: Int
    public let text: String
}
