import Domain
import Localization

// MARK: - The screen's words and buttons

extension HarbourEveningViewModel {
    /// The evening as it is now, for the screen.
    var scene: HarbourEveningScene {
        HarbourEveningScene(
            spoken: spoken,
            rehearsals: Rehearsal.allCases.filter(evening.offers).map { rehearsal in
                GameChoice(id: rehearsal.rawValue, title: title(rehearsal), symbol: rehearsal.symbol, isCurrent: false)
            },
            help: help,
            enough: evening.offersEnough ? strings.text("That's enough for tonight") : nil,
            ending: isClosing
                ? GameEnding(another: strings.text("Another evening"), goodNight: strings.text("Good night")) : nil
        )
    }

    /// What he can do now. It stays also when he has done it, until he has had the time to read it.
    var hint: String? {
        if let act = evening.current { return hint(act) }
        return switch evening.stage {
        case .choosing: strings.text("What will you rehearse?")
        case .sea where !isClosing: strings.text("Rest your finger on the picture, or just be there.")
        default: nil
        }
    }

    private var help: GameHelp? {
        guard let hint else { return nil }
        if evening.isDone, isHintRead { return GameHelp(hint: strings.text("Tap the words to go on."), action: nil) }
        return GameHelp(hint: hint, action: evening.isDone ? nil : evening.current.map(action))
    }

    private func hint(_ act: HarbourEvening.Act) -> String {
        switch act {
        case .pull: strings.text("Drag down the picture, again and again: the rope comes with you.")
        case .lower: strings.text("Carry the teddy to the seat with your finger, and let go there.")
        case .straighten: strings.text("Stroke the teddy until it sits straight.")
        case .buckle: strings.text("Slide the straps down until they click.")
        case .liftOut: strings.text("Lift the teddy up and out of the seat.")
        case .take: strings.text("Pull a present out of the cot and let go.")
        case .press: strings.text("Rest your finger on the mattress.")
        case .turnDown: strings.text("Guide the teddy back down, gently.")
        case .call: strings.text("Drag slowly to the right: the light follows.")
        case .verse, .chorus: strings.text("Stroke the picture slowly: the notes follow your finger.")
        }
    }

    private func action(_ act: HarbourEvening.Act) -> String {
        switch act {
        case .pull: strings.text("Pull")
        case .lower: strings.text("Lower it in")
        case .straighten: strings.text("Straighten it")
        case .buckle: strings.text("Strap it in")
        case .liftOut: strings.text("Lift it out")
        case .take: strings.text("Take the next one out")
        case .press: strings.text("Press the mattress")
        case .turnDown: strings.text("Kindly, no")
        case .call: strings.text("Turn the light")
        case .verse, .chorus: strings.text("Sing")
        }
    }

    private var spoken: String {
        switch evening.stage {
        case .crate: strings.text("A little boat with a crate, on the end of your rope.")
        case .choosing: strings.text("You are on the pier at dusk, with the teddy in your arms.")
        case .rehearsing(.seat): strings.text("The car seat in the harbour taxi. It faces backwards.")
        case .rehearsing(.cot) where hands.taken.count < evening.gifts.count:
            strings.text("A cot with presents in it, and a loft beside it.")
        case .rehearsing(.cot): strings.text("The cot, cleared: only its mattress. The presents are in the loft beside it.")
        case .rehearsing(.lamp): strings.text("The harbour lamp turns its light across the mist.")
        case .rehearsing(.song): strings.text("You are singing to the teddy, on the pier.")
        case .sea: strings.text("You and the teddy, by the sea. Every lamp on the pier is lit.")
        }
    }

    private func title(_ rehearsal: Rehearsal) -> String {
        switch rehearsal {
        case .seat: strings.text("Car seat")
        case .cot: strings.text("Cot")
        case .lamp: strings.text("Lamp")
        case .song: strings.text("Sing")
        }
    }
}

private extension Rehearsal {
    var symbol: String {
        switch self {
        case .seat: "car.fill"
        case .cot: "bed.double.fill"
        case .lamp: "lightbulb.max.fill"
        case .song: "music.note"
        }
    }
}
