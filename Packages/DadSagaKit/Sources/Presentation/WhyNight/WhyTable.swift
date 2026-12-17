import CoreGraphics
import Domain
import Foundation
import HeroArt

/// The toys of the night under his finger (ADR-0144 §6): where each one is, how it swings and falls, its shadow and the dark
/// that follows the bucket. The story is Domain's `WhyNight`, which this asks what a thing let go at the light does.
/// Places are in the room's units (`WhyRoom`), y down.
///
/// A value moved by `frame(_:)` with every frame of the screen, so it has no clock and a test can play it.
struct WhyTable {
    enum Place: Equatable { case basket, rug(Int), light, held }

    struct Item {
        var place = Place.basket
        /// The middle of its foot, and where that is going.
        var spot = WhyPlaceSpring(WhyRoom.basket)
        var goal = WhyRoom.basket
        var pace = 2.4
        /// Degrees.
        var turn = WhySpring(0), turnGoal = 0.0
        /// 1 is upside down.
        var flip = WhySpring(0), flipGoal = 0.0
        /// It goes where another thing goes: on its head, over it or against its side.
        var partner: WhyThing?
        var offset = CGPoint.zero
        var legs = WhySpring(0)
        var isLit = false
        /// When it was let go at the light.
        var stoodAt = 0.0
        /// Under Reduce Motion it fades in where it has gone.
        var fade = 1.0
    }

    /// Each is felt once: the screen taps the phone for it.
    enum Touch: Equatable { case soft, firm }

    /// Something the music box or a knock leaves in the air.
    struct Mark {
        var kind: WhyPicture.MarkKind
        let from: CGPoint
        let isRising: Bool
        let side: Double
        var age = 0.0
    }

    var night: WhyNight
    /// Reduce Motion: nothing swings or slides by itself; a thing fades where it goes and the handle turns in quarters.
    var isResting = false
    var items: [WhyThing: Item] = Dictionary(uniqueKeysWithValues: WhyThing.allCases.map { ($0, Item()) })
    var time = 0.0
    var touches: [Touch] = []

    // His finger.
    var holding: WhyThing?
    var lastAngle: Double?
    /// This touch began where there is nothing to take.
    var hasMissed = false
    /// Where this touch began, and whether it has gone anywhere since: a tap is not an answer.
    var began: CGPoint?
    var hasTravelled = false
    var errand: WhyErrand?
    var stickAt = StickAt.nothing
    var lastTip = CGPoint.zero

    // The music box.
    /// Radians.
    var handle = WhySpring(0), handleGoal = 0.0
    var ticked = 0.0
    var wound = 0
    var marks: [Mark] = []
    var lastSmallNote = 0.0
    var ears = WhySpring(0)

    // The room.
    var dark = WhySpring(0)
    var stars = [Double](repeating: 0, count: WhyPicture.starCount)
    var eyes = [WhySpring(1), WhySpring(1)]
    var basketTip = WhySpring(0)
    var ring = 0.0
    var ringAt = WhyRoom.window

    // The child's own move.
    var lean = WhySpring(0)
    var hand: WhyPlaceSpring?
    /// The teddy wore the bucket as it began.
    var takesHatOff = false
    var isTeddyTurned = false, turned = WhySpring(0)
    var landing: (thing: WhyThing, at: Double)?

    enum StickAt { case nothing, bucket, table, handle }

    init(_ night: WhyNight, isResting: Bool = false) {
        self.night = night
        self.isResting = isResting
        for (place, thing) in night.rug.enumerated() {
            guard let thing else { continue }
            items[thing]?.place = .rug(place)
            items[thing]?.spot = WhyPlaceSpring(WhyRoom.rug[place])
            items[thing]?.goal = WhyRoom.rug[place]
        }
    }

    // MARK: What the story does

    /// The words have been read.
    mutating func goOn() -> WhyNight.Event? {
        let event = night.goOn()
        if event != nil { layOut() }
        return event
    }

    mutating func askBack() -> WhyNight.Event? {
        let event = night.askBack()
        guard event != nil else { return nil }
        errand = nil
        letGo()
        layOut()
        return event
    }

    /// The rug as the story has it: what is new rolls out of the basket, and what is left over goes back in.
    private mutating func layOut() {
        for thing in WhyThing.allCases where holding != thing {
            guard let item = items[thing] else { continue }
            if let place = night.rug.firstIndex(of: thing) {
                guard item.place == .basket else { continue }
                send(thing, to: WhyRoom.rug[place], pace: 0.9)
                items[thing]?.place = .rug(place)
                items[thing]?.turn.speed = isResting ? 0 : 900
                basketTip.speed += 6
            } else if case .rug = item.place {
                send(thing, to: WhyRoom.basket, pace: 2.4)
                items[thing]?.place = .basket
                basketTip.speed += 2
            }
        }
    }

    /// It sets off for `goal`; under Reduce Motion it is there, and fades in.
    mutating func send(_ thing: WhyThing, to goal: CGPoint, pace: Double) {
        items[thing]?.goal = goal
        items[thing]?.pace = pace
        guard isResting else { return }
        items[thing]?.spot = WhyPlaceSpring(goal)
        items[thing]?.fade = 0
    }

    /// What has been felt since it was last asked.
    mutating func feel() -> [Touch] {
        defer { touches.removeAll() }
        return touches
    }

    func isAtLight(_ thing: WhyThing) -> Bool { items[thing]?.place == .light }
    func place(of thing: WhyThing) -> CGPoint { items[thing]?.spot.place ?? .zero }
    var isBoxCovered: Bool { items[.bucket]?.partner == .musicBox }
    /// The middle of the handle's circle.
    var axle: CGPoint { place(of: .musicBox).moved(WhyPicture.axle.x, WhyPicture.axle.y) }

    /// The middle of a thing that stands.
    func middle(_ thing: WhyThing) -> CGPoint {
        let height = switch thing {
        case .teddy: 30.0
        case .bucket: 22.0
        case .musicBox: 17.0
        case .stick: 5.0
        }
        return place(of: thing).moved(0, -height)
    }

    // MARK: Time

    /// `seconds` passed on screen.
    mutating func frame(_ seconds: Double) {
        let seconds = seconds.clamped(0, 0.1)
        guard seconds > 0 else { return }
        time += seconds
        runErrand(seconds)
        if let landing, time > landing.at {
            self.landing = nil
            touches.append(.soft)
        }
        explain(seconds)
        for thing in WhyThing.allCases { move(thing, seconds) }
        liftTheHat()
        useStick(seconds)
        playMusic(seconds)
        light(seconds)
        look(seconds)
    }

    private mutating func move(_ thing: WhyThing, _ seconds: Double) {
        guard var item = items[thing] else { return }
        if let partner = item.partner {
            item.goal = place(of: partner).moved(item.offset.x, item.offset.y)
            // Once it is there it goes where the other goes.
            if item.spot.place.distance(to: item.goal) < 5 { item.pace = 12 }
        }
        let before = item.spot.place
        let isHeld = item.place == .held
        if isResting {
            item.spot = WhyPlaceSpring(item.goal)
        } else {
            item.spot.step(to: item.goal, pace: item.pace, damping: item.pace > 8 ? 0.9 : 0.78, seconds: seconds)
        }
        let across = isResting ? 0 : (item.spot.place.x - before.x) / seconds
        let turn = item.turnGoal + lean(of: thing, item) + (isHeld && thing != .stick ? (across * 0.03).clamped(-22, 22) : 0)
        if isResting {
            item.turn.rest(at: turn)
            item.flip.rest(at: item.flipGoal)
        } else {
            item.legs.step(
                to: isHeld ? (-across * 0.12).clamped(-40, 40) : 0, pace: 1.5, damping: 0.25, seconds: seconds
            )
            item.turn.step(to: turn, pace: isHeld ? 3 : 1.7, damping: isHeld ? 0.5 : 0.62, seconds: seconds)
            item.flip.step(to: item.flipGoal, pace: 2.6, damping: 0.9, seconds: seconds)
        }
        item.fade = min(1, item.fade + seconds / 0.45)
        let isLit = item.spot.place.y < WhyRoom.floor - 14
        // He feels it come into the light.
        if isHeld, isLit, !item.isLit { touches.append(.soft) }
        item.isLit = isLit
        items[thing] = item
    }

    /// How far the teddy is over: against the bucket it sits first, and then slides down. With the bucket gone it has nothing to
    /// lean on.
    private func lean(of thing: WhyThing, _ item: Item) -> Double {
        guard thing == .teddy, item.place == .light else { return 0 }
        if item.partner == .bucket { return time - item.stoodAt > 0.75 ? 46 : 0 }
        if liesFlat { return 84 }
        return isDancing && !isResting ? 15 * sin(handle.value) : 0
    }

    private var liesFlat: Bool { hasDone(.lieDown) && items[.teddy]?.partner == nil }
    private var isDancing: Bool { hasDone(.dance) && !isTeddyTurned }
    func hasDone(_ move: WhyMove) -> Bool { night.way.contains { $0.move == move } }
}
