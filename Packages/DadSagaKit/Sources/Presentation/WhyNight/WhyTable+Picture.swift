import CoreGraphics
import Domain
import Foundation
import HeroArt

/// The table as it is drawn.
extension WhyTable {
    var picture: WhyPicture {
        var picture = WhyPicture()
        picture.items = WhyThing.allCases.filter(isOut).sorted { depth($0) < depth($1) }.compactMap(drawn)
        picture.teddy.hang = items[.teddy]?.place == .held ? 1 : 0
        picture.teddy.legs = items[.teddy]?.legs.value ?? 0
        picture.teddy.ears = ears.value.clamped(-28, 28)
        picture.teddy.turned = turned.value.clamped(0, 1)
        picture.teddy.holdsHandle = items[.teddy]?.partner == .musicBox
        picture.knob = CGPoint(x: 13 * cos(handle.value), y: 13 * sin(handle.value))
        picture.isBoxCovered = isBoxCovered
        picture.dark = dark.value
        picture.darkEdge = place(of: .bucket).x - 4
        picture.stars = stars
        picture.eyes = eyes.map(\.value)
        picture.basketTip = isResting ? 0 : basketTip.value.clamped(-0.4, 1)
        picture.gaze = gaze
        picture.ring = ringAt
        picture.ringOpacity = ring
        picture.lean = lean.value.clamped(0, 1.1)
        picture.hand = hand?.place
        picture.marks = marks.map(drawn)
        return picture
    }

    private func isOut(_ thing: WhyThing) -> Bool {
        items[thing]?.place != .basket || place(of: thing).distance(to: WhyRoom.basket) > 6
    }

    private func depth(_ thing: WhyThing) -> Double {
        guard let item = items[thing] else { return 0 }
        if let partner = item.partner { return thing == .bucket ? depth(partner) + 0.5 : depth(partner) + 0.4 }
        return item.goal.y + (thing == .bucket ? 0 : 0.2)
    }

    private func drawn(_ thing: WhyThing) -> WhyPicture.Item? {
        guard let item = items[thing] else { return nil }
        let foot = item.spot.place
        let fromBasket = min(1, foot.distance(to: WhyRoom.basket) / 46)
        return switch item.place {
        case .basket, .rug:
            WhyPicture.Item(
                thing: thing.art, place: .rug, foot: foot, turn: item.turn.value, flip: item.flip.value,
                opacity: item.fade * fromBasket
            )
        case .light:
            WhyPicture.Item(
                thing: thing.art, place: .table, foot: foot, turn: item.turn.value, flip: item.flip.value, light: 1,
                root: item.partner.map(place), opacity: item.fade
            )
        case .held:
            WhyPicture.Item(
                thing: thing.art, place: .hand, foot: foot, turn: item.turn.value, flip: item.flip.value,
                light: Self.light(at: foot), opacity: item.fade
            )
        }
    }

    private func drawn(_ mark: Mark) -> WhyPicture.Mark {
        let rise = isResting || mark.kind == .knock ? 0 : (mark.isRising ? -62.0 : 34) * mark.age
        let side = isResting ? 0 : mark.side * 22 * mark.age + (mark.kind == .knock ? 0 : 5 * sin(mark.age * 8))
        return WhyPicture.Mark(kind: mark.kind, place: mark.from.moved(side, rise), age: mark.age)
    }
}

private extension WhyThing {
    var art: WhyPicture.Thing {
        switch self {
        case .bucket: .bucket
        case .teddy: .teddy
        case .musicBox: .musicBox
        case .stick: .stick
        }
    }
}
