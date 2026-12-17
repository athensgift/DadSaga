import Domain
import Foundation
import Localization

// MARK: - The screen's words and buttons

extension WhyNightViewModel {
    /// The night as it is now, for the screen.
    func scene(_ night: WhyNight) -> WhyNightScene {
        let things = canAnswer(night) ? night.rug.compactMap(\.self) : []
        return WhyNightScene(
            spoken: spoken(night),
            help: hint(night).map { GameHelp(hint: $0, action: night.pending.map(action)) },
            things: things.map { GameChoice(id: $0, title: name($0), symbol: $0.symbol, isCurrent: false) },
            askBack: night.canAskBack
                ? WhyNightScene.AskBack(title: strings.text("What do you think?"), isNext: isAllSaid(night)) : nil,
            ending: isClosing
                ? GameEnding(another: strings.text("Another night"), leave: strings.text("Good night")) : nil
        )
    }

    /// A "why" waits for him.
    private func canAnswer(_ night: WhyNight) -> Bool {
        guard case .why(let index) = night.step else { return false }
        return night.way.count <= index
    }

    /// He has answered three times: the child's turn.
    private func isAllSaid(_ night: WhyNight) -> Bool { night.way.count == WhyStory.answers && night.pending == nil }

    /// What his finger can do now.
    func hint(_ night: WhyNight) -> String? {
        if let pending = night.pending {
            return switch pending {
            case .turnHandle: strings.text("Turn the handle round and round with your finger.")
            case .knock: strings.text("Knock on the bucket with the stick.")
            case .pushHandle: strings.text("Push the handle with the end of the stick.")
            }
        }
        return canAnswer(night) ? strings.text("Carry one of the toys to the light.") : nil
    }

    private func action(_ work: WhyMove.Work) -> String {
        switch work {
        case .turnHandle: strings.text("Turn the handle")
        case .knock: strings.text("Knock, knock")
        case .pushHandle: strings.text("Push the handle")
        }
    }

    // MARK: The picture for VoiceOver

    private func spoken(_ night: WhyNight) -> String {
        let atLight = night.way.map { name($0.thing) }, onRug = night.rug.compactMap(\.self).map(name)
        return [
            strings.text("The child's room at night. An owl night light glows on the table by the bed."),
            atLight.isEmpty ? nil : strings.text("In the light: \(list(atLight))."),
            onRug.isEmpty ? nil : strings.text("On the rug: \(list(onRug))."),
            childsMove(night)
        ].compactMap(\.self).joined(separator: " ")
    }

    private func childsMove(_ night: WhyNight) -> String? {
        switch night.step {
        case .why, .tale: nil
        case .explaining: strings.text("The child reaches over to the table.")
        case .owl: strings.text("The child looks at the owl.")
        case .pillow: strings.text("The child leans back on the pillow.")
        }
    }

    private func list(_ names: [String]) -> String { names.formatted(.list(type: .and).locale(locale)) }

    private func name(_ thing: WhyThing) -> String {
        switch thing {
        case .bucket: strings.text("Bucket")
        case .teddy: strings.text("Teddy")
        case .musicBox: strings.text("Music box")
        case .stick: strings.text("Stick")
        }
    }
}

private extension WhyThing {
    var symbol: String {
        switch self {
        case .bucket: "cylinder.fill"
        case .teddy: "teddybear.fill"
        case .musicBox: "music.note"
        case .stick: "line.diagonal"
        }
    }
}
