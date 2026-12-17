import Domain
import Localization

// MARK: - The screen's words and buttons

extension RainyDayViewModel {
    /// The day as it is now, for the screen.
    var scene: RainyDayScene {
        RainyDayScene(
            spoken: spoken,
            help: help,
            bigSplash: day.step == .yard && canAct ? strings.text("One, two, three") : nil,
            ending: day.step == .porch
                ? GameEnding(another: strings.text("Another rainy day"), leave: strings.text("Have a good day")) : nil
        )
    }

    /// There is something for him to do.
    var canAct: Bool {
        switch day.step {
        case .boots, .hats: !day.isAnswering
        case .puttingOn: day.bootsOn < 2
        case .bucket: !day.hasBucket
        case .yard: !day.areAllEmpty
        case .goingOut, .goatsPuddle, .porch: false
        }
    }

    private var help: GameHelp? {
        if waitsForWords { return GameHelp(hint: strings.text("Tap the words to go on."), action: nil) }
        let action = canAct ? action : nil
        guard hint != nil || action != nil else { return nil }
        return GameHelp(hint: hint, action: action)
    }

    /// What its button does, in the place of his finger.
    private var action: String? {
        switch day.step {
        case .boots, .hats: strings.text("Hold out both")
        case .puttingOn: strings.text("Put on a boot")
        case .bucket: strings.text("Give them the bucket")
        case .yard: strings.text("Into a puddle")
        case .goingOut, .goatsPuddle, .porch: nil
        }
    }

    private var spoken: String {
        switch day.step {
        case .boots where day.isAnswering: strings.text("You're holding out both pairs of boots. The child is looking at them.")
        case .boots:
            strings.text("The porch, in the rain. The child sits on the step in a raincoat. Two pairs of boots wait on the rack.")
        case .puttingOn where day.bootsOn == 2: strings.text("The child wears the boots, on the wrong feet.")
        case .puttingOn: strings.text("The child is holding out a foot for the next boot.")
        case .hats where day.isAnswering: strings.text("You're holding out both hats. The child is looking at them.")
        case .hats: strings.text("The child wears the boots, on the wrong feet. A woolly hat and a rain hat hang on the posts.")
        case .bucket where day.hasBucket, .goingOut:
            strings.text("The child wears the beach bucket, tipped back off the face, and is holding a hand out to you.")
        case .bucket: strings.text("The goat has the woolly hat. The child is looking at the beach bucket.")
        case .yard where day.areAllEmpty: strings.text("The puddles are only mud now.")
        case .yard:
            strings.text("The yard, full of puddles. The two of you are side by side. The goat watches from behind its fence.")
        case .goatsPuddle: strings.text("The goat is at the one puddle on its own side.")
        case .porch:
            strings.text("Back on the porch. The child is wrapped in a towel, and the wet things hang by the door.")
        }
    }
}
