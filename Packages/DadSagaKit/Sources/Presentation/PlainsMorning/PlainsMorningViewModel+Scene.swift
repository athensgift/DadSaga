import Domain
import Localization

// MARK: - The screen's words and buttons

extension PlainsMorningViewModel {
    /// The morning as it is now, for the screen.
    var scene: PlainsMorningScene {
        PlainsMorningScene(
            spoken: spoken,
            ways: (morning.step == .choosing ? PlainsWay.allCases : []).map { way in
                GameChoice(id: way.rawValue, title: title(way), symbol: way.symbol, isCurrent: false)
            },
            help: help,
            ending: morning.step == .bench
                ? GameEnding(another: strings.text("Another morning"), leave: strings.text("Have a good day")) : nil
        )
    }

    private var help: GameHelp? {
        if morning.isDone, isHintRead { return GameHelp(hint: strings.text("Tap the words to go on."), action: nil) }
        let action = canAct ? action : nil
        guard hint != nil || action != nil else { return nil }
        return GameHelp(hint: hint, action: action)
    }

    /// What its button does, in the place of his finger.
    private var action: String? {
        switch morning.step {
        case .grass: strings.text("Check the grass")
        case .walk: strings.text("Go along")
        case .find(.stick): strings.text("Open your palm")
        case .find(.ant): strings.text("Make a bridge")
        case .find(.shadow): strings.text("Move your hand")
        case .holdingOutHand: strings.text("Take the hand")
        case .lift: strings.text("Lift the child up")
        case .choosing, .goingOff, .bench: nil
        }
    }

    private var spoken: String {
        switch morning.step {
        case .grass: strings.text("Early morning, wet grass. The child sits on a blanket, between two pairs of shoes.")
        case .choosing: strings.text("The grass is checked. The child is looking at you.")
        case .walk where morning.isSitting: strings.text("The child has sat down and is looking at you.")
        case .walk: strings.text("The two of you are out on the grass. The child leads.")
        case .find(.stick): strings.text("The child is holding a stick out to you.")
        case .find(.ant): strings.text("An ant with a crumb, in the grass in front of the child.")
        case .find(.shadow): strings.text("The sun is low, and your hand has a long shadow. The child is after it.")
        case .goingOff: strings.text("The child has let go of your finger.")
        case .holdingOutHand: strings.text("The child has turned round and is holding out a hand to you.")
        case .lift: strings.text("By the bench, the child is holding both arms up to you.")
        case .bench: strings.text("The two of you on the bench. In the dew, the way you came.")
        }
    }

    private func title(_ way: PlainsWay) -> String {
        switch way {
        case .allFours: strings.text("On all fours")
        case .twoFeet: strings.text("On two feet")
        case .blanket: strings.text("On the blanket")
        }
    }
}

private extension PlainsWay {
    var symbol: String {
        switch self {
        case .allFours: "hand.raised.fill"
        case .twoFeet: "shoeprints.fill"
        case .blanket: "square.grid.2x2.fill"
        }
    }
}
