import CoreGraphics
import Domain
import Foundation
import HeroArt

/// What isn't his and goes on by itself: the light, the owl's eyes, where the child looks, and its own move at the end.
extension WhyTable {
    /// Seconds into the child's explanation.
    private var explained: Double { night.explanation * Self.explaining }
    /// As long as the rules give it.
    private static let explaining = 4.0

    /// How much of the light falls on something with its foot here: none on the rug, none high under the ceiling.
    static func light(at foot: CGPoint) -> Double {
        ((WhyRoom.floor - 6 - foot.y) / 42).eased * ((foot.y - 70) / 60).eased
    }

    mutating func light(_ seconds: Double) {
        guard let bucket = items[.bucket] else { return }
        var goal = 0.0
        if bucket.place == .light || bucket.place == .held {
            let near = ((bucket.spot.place.x - 236) / (WhyRoom.nearest - 236)).clamped(0, 1)
            // A hat, or a bucket beside the teddy, makes no night.
            let isTheNight = bucket.place == .held || night.way.first?.thing == .bucket
            goal = 0.28.towards(0.70, by: near) * Self.light(at: bucket.spot.place) * (isTheNight ? 1 : 0.25)
        }
        // Over more than half a second, however fast his thumb is: nothing ever flashes.
        dark.step(to: goal, pace: 0.75, damping: 1, seconds: seconds)
        dark.value = dark.value.clamped(0, 0.7)
        for index in stars.indices {
            let light = max(dark.value / 0.7, index < wound ? 1 : 0)
            stars[index] += (light - stars[index]) * (1 - exp(-seconds * 2.4))
        }
        // Lower after each tale. One opens when the child begins, and both for the owl's own line.
        let sleepy = [1, 0.74, 0.5, 0.3][min(night.told, 3)]
        let open: [Double] = switch night.step {
        case .why, .tale: [sleepy, sleepy]
        case .explaining: [1, sleepy]
        case .owl, .pillow: [1, 1]
        }
        for side in eyes.indices {
            if isResting { eyes[side].rest(at: open[side]) } else {
                eyes[side].step(to: open[side], pace: 1, damping: 0.9, seconds: seconds)
            }
        }
    }

    // MARK: The child's look

    /// What the "why" is about: what he has just done.
    private var asksAbout: CGPoint? {
        guard case .why(let index) = night.step, night.way.count <= index else { return nil }
        guard let last = night.way.last else { return WhyRoom.window }
        return switch last.move {
        case .lieDown: teddysEyes
        case .windUp: axle
        case .dance: middle(.teddy)
        default: middle(last.thing)
        }
    }

    private var teddysEyes: CGPoint {
        let turn = (items[.teddy]?.turn.value ?? 0) * .pi / 180
        return place(of: .teddy).moved(43 * sin(turn), -43 * cos(turn))
    }

    /// Where the child's eyes are; `nil` for him.
    var gaze: CGPoint? {
        if let holding, items[holding]?.place == .held { return middle(holding) }
        return switch night.step {
        case .why: asksAbout
        case .tale: nil
        case .explaining: hand?.place
        case .owl: WhyRoom.owl
        // One more look.
        case .pillow: WhyRoom.window
        }
    }

    mutating func look(_ seconds: Double) {
        let goal = night.step == .pillow ? WhyRoom.window : asksAbout
        if let goal { ringAt = goal }
        ring += ((goal == nil ? 0 : 1) - ring) * (1 - exp(-seconds * 3))
    }

    // MARK: The child's explanation

    /// It leans over to the table and moves the first thing he placed. The rest stays as he left it, but for what leaned on it.
    mutating func explain(_ seconds: Double) {
        let isReaching = night.step == .explaining && explained < 3.4
        if isResting { lean.rest(at: isReaching ? 1 : 0) } else {
            lean.step(to: isReaching ? 1 : 0, pace: 0.8, damping: 0.85, seconds: seconds)
        }
        turned.step(to: isTeddyTurned ? 1 : 0, pace: 0.9, damping: 0.95, seconds: seconds)
        guard isReaching, let first = night.way.first?.thing else {
            hand?.step(to: CGPoint(x: 190, y: 246), pace: 1.5, damping: 0.9, seconds: seconds)
            if lean.value < 0.12 { hand = nil }
            return
        }
        let goal = first == .bucket ? pushTheBucket() : turnTheTeddy()
        var hand = hand ?? WhyPlaceSpring(CGPoint(x: 190, y: 246))
        // As far as its arm goes; a pushed bucket goes the rest of the way by itself.
        hand.step(to: CGPoint(x: min(goal.x, 300), y: goal.y), pace: 1.5, damping: 0.9, seconds: seconds)
        self.hand = isResting ? WhyPlaceSpring(CGPoint(x: min(goal.x, 300), y: goal.y)) : hand
    }

    /// Right up to the owl, in front of it.
    private mutating func pushTheBucket() -> CGPoint {
        if explained > 1.1 {
            items[.bucket]?.goal.x = WhyRoom.nearest
            items[.bucket]?.pace = 0.7
            if items[.teddy]?.partner == .bucket {
                // Flat on its side it is longer, and it is cloth: a little back from the light.
                let there = place(of: .teddy)
                items[.teddy]?.goal = CGPoint(x: min(there.x, WhyRoom.nearestCloth - 24), y: there.y)
                items[.teddy]?.partner = nil
                items[.teddy]?.pace = 2
            }
        }
        return place(of: .bucket).moved(-24, -24)
    }

    /// The hat off, if it wears one; then round, to face the owl.
    private mutating func turnTheTeddy() -> CGPoint {
        let teddy = place(of: .teddy), face = teddy.moved(-16, -28)
        let wearsHat = items[.bucket]?.partner == .teddy
        if wearsHat { takesHatOff = true }
        guard wearsHat || (takesHatOff && explained < 2) else {
            if explained > (takesHatOff ? 2.3 : 1.3) { isTeddyTurned = true }
            return face
        }
        if wearsHat, explained > 1.1 {
            items[.bucket]?.partner = nil
            items[.bucket]?.flipGoal = 0
            send(.bucket, to: besideTheTeddy, pace: 1.2)
        }
        return middle(.bucket).moved(-20, 0)
    }
}
