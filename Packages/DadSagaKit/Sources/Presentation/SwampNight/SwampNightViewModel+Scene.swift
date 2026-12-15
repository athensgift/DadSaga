import Domain
import Localization

// MARK: - What the screen shows

extension SwampNightViewModel {
    /// The night as it is now, for the screen.
    var scene: SwampNightScene {
        let isAsleep = night.stage == .inCot
        return SwampNightScene(
            mood: SwampNightScene.Mood(night.mood),
            picture: picture,
            spoken: spoken,
            comforts: Comfort.allCases.filter(night.offers).map { comfort in
                SwampComfortChoice(
                    id: .init(comfort), title: title(comfort), symbol: comfort.symbol, isCurrent: night.current == comfort
                )
            },
            help: night.current.map(help),
            layDown: night.stage == .drowsy ? strings.text("Into the cot") : nil,
            ending: isAsleep
                ? SwampNightScene.Ending(another: strings.text("Another night"), goodNight: strings.text("Good night"))
                : nil
        )
    }

    private var picture: SwampNightScene.Picture {
        if night.stage == .inCot { return .inCot }
        return switch night.current {
        case nil: .holding
        case .rocking: .rocking
        case .song: .singing
        case .hug: .hugging
        case .feed: .feeding
        case .nappy: .changing(progress: night.progress)
        }
    }

    /// The gesture, as he can make it on this device.
    private func help(_ comfort: Comfort) -> SwampNightScene.Help {
        let hint = switch comfort {
        case .rocking where sensor.isAvailable:
            strings.text("Tilt the phone gently from side to side, or drag slowly across the picture.")
        case .rocking: strings.text("Drag slowly across the picture, from side to side.")
        case .feed where sensor.isAvailable: strings.text("Tilt the phone a little to one side and hold it there.")
        case .feed: strings.text("Drag a little to one side of the picture and hold it there.")
        case .nappy: strings.text("Slide the old nappy to the right, then bring in the clean one the same way.")
        case .song: strings.text("Stroke the picture slowly: the notes follow your finger.")
        case .hug: strings.text("Rest your finger on the picture and hold them close.")
        }
        return SwampNightScene.Help(hint: hint, rockOnce: comfort == .rocking ? strings.text("Rock once") : nil)
    }

    private var spoken: String {
        if night.current == .feed { return strings.text("The baby is drinking from the bottle.") }
        return switch night.mood {
        case .crying: strings.text("The baby is crying.")
        case .sobbing: strings.text("The baby is crying more softly.")
        case .sniffling: strings.text("The baby is sniffling.")
        case .awake: strings.text("The baby is wide awake, looking at you.")
        case .drowsy: strings.text("The baby's eyes are closing.")
        case .asleep: strings.text("The baby is asleep on its back, in its cot.")
        }
    }

    private func title(_ comfort: Comfort) -> String {
        switch comfort {
        case .feed: strings.text("Bottle")
        case .rocking: strings.text("Rock")
        case .nappy: strings.text("Nappy")
        case .song: strings.text("Sing")
        case .hug: strings.text("Cuddle")
        }
    }
}

private extension Comfort {
    var symbol: String {
        switch self {
        case .feed: "waterbottle.fill"
        case .rocking: "water.waves"
        case .nappy: "sparkles"
        case .song: "music.note"
        case .hug: "heart.fill"
        }
    }
}

extension SwampComfort {
    init(_ comfort: Comfort) {
        self = switch comfort {
        case .feed: .feed
        case .rocking: .rock
        case .nappy: .nappy
        case .song: .sing
        case .hug: .hug
        }
    }

    var comfort: Comfort {
        switch self {
        case .feed: .feed
        case .rock: .rocking
        case .nappy: .nappy
        case .sing: .song
        case .hug: .hug
        }
    }
}

private extension SwampNightScene.Mood {
    init(_ mood: SwampNight.Mood) {
        self = switch mood {
        case .crying: .crying
        case .sobbing: .sobbing
        case .sniffling: .sniffling
        case .awake: .awake
        case .drowsy: .drowsy
        case .asleep: .asleep
        }
    }
}
