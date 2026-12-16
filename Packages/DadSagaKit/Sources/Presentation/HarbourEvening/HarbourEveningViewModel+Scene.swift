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
            ending: evening.stage == .ended
                ? GameEnding(another: strings.text("Another evening"), goodNight: strings.text("Good night")) : nil
        )
    }

    private var help: GameHelp? {
        guard let act = evening.current else {
            return evening.stage == .sea
                ? GameHelp(hint: strings.text("Rest your finger on the picture, or just be there."), action: nil) : nil
        }
        return GameHelp(hint: hint(act), action: action(act))
    }

    // One for each act, and nothing else.
    // swiftlint:disable:next cyclomatic_complexity
    private func hint(_ act: HarbourEvening.Act) -> String {
        switch act {
        case .pull: strings.text("Drag down the picture, again and again: the rope comes with you.")
        case .lower: strings.text("Carry the teddy with your finger, and let go over the seat.")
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

    // swiftlint:disable:next cyclomatic_complexity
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
        case .rehearsing(.cot):
            hands.taken.count < evening.gifts.count
                ? strings.text("A cot with presents in it, and a loft beside it.")
                : strings.text("The cot, empty. The presents are in the loft beside it.")
        case .rehearsing(.lamp): strings.text("The harbour lamp turns its light across the mist.")
        case .rehearsing(.song): strings.text("You are singing to the teddy, on the pier.")
        case .sea, .ended: strings.text("You and the teddy, by the sea. Every lamp on the pier is lit.")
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
        case .lamp: "light.beacon.max.fill"
        case .song: "music.note"
        }
    }
}
