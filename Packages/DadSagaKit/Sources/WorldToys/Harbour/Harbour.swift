import Foundation
import HeroArt
import Observation

/// Dusk in a small harbour. His finger is light on the water, and whatever it passes wakes.
///
/// Its state is changed only here and in the `Harbour+…` files, each about one thing.
@MainActor @Observable
final class Harbour: Toy {
    /// The only thing the picture watches: one more for every frame.
    private(set) var frame = 0
    var dad = HarbourWaitingDad.Pose()
    /// How much light falls on him, in fiftieths.
    var dadLight = 0.0

    @ObservationIgnored var tap: (Tap) -> Void = { _ in }
    @ObservationIgnored var isCalm = false
    @ObservationIgnored let sea = Sea()
    @ObservationIgnored let painter = SeaPainter()
    @ObservationIgnored var map = HarbourMap(size: .zero)

    @ObservationIgnored var lanterns: [HarbourLantern] = []
    @ObservationIgnored var houses: [HarbourHouse] = []
    @ObservationIgnored var windows: [HarbourWindow] = []
    @ObservationIgnored var stars: [HarbourStar] = []
    @ObservationIgnored var boats: [HarbourBoat] = []
    @ObservationIgnored var drops: [HarbourDrop] = []
    @ObservationIgnored var shoal: [HarbourFish] = []
    @ObservationIgnored var gull = Gull()

    @ObservationIgnored private(set) var time = 0.0
    /// The time of all that moves by itself, such as the breeze and his breath: it stands still when he asks for calm.
    @ObservationIgnored private(set) var breeze = 0.0
    @ObservationIgnored var finger = HarbourFinger()
    @ObservationIgnored var evening = HarbourEvening()
    @ObservationIgnored var hint = HarbourHint()
    @ObservationIgnored var voyage = HarbourVoyage()
    @ObservationIgnored var mood = HarbourMood()
    /// Since a wave broke on the pier, and since a fish leapt.
    @ObservationIgnored var sinceWave = 9.0
    @ObservationIgnored var sinceLeap = 9.0

    // MARK: His finger

    /// What his finger lands on.
    private enum Thing { case gull, teddysBoat, boat(Int), dad, lantern(Int), lighthouse, nothing }

    func touch(at point: CGPoint) {
        finger.idle = 0
        guard !finger.isDown else {
            finger.light = point
            return
        }
        finger.isDown = true
        finger.held = 0
        finger.velocity = .zero
        finger.last = point
        finger.light = point
        finger.power = max(finger.power, 0.55)
        land(point)
    }

    /// The first moment of a touch: what is under it answers.
    private func land(_ point: CGPoint) {
        answer(thing(under: point), point)
        guard map.isWater(point) else { return }
        let unit = map.unit
        sea.press(at: point, radius: 30 * unit, kick: -230)
        if sinceLeap > 2.5, shoal.contains(where: { $0.leap == nil && away($0.place, point) < 50 * unit }) { leap(near: point) }
    }

    private func thing(under point: CGPoint) -> Thing {
        let unit = map.unit, boat = voyage.boat.place, size = map.depth(boat.y)
        if away(gull.place, point, y: -24 * unit * gull.size) < 34 * unit * max(0.7, gull.size) { return .gull }
        if voyage.teddy != .away, away(boat, point, y: -34 * size * unit) < 54 * size * unit { return .teddysBoat }
        if let index = boats.firstIndex(where: {
            away($0.place, point, y: -14 * map.depth($0.place.y) * unit) < 34 * unit
        }) { return .boat(index) }
        if map.dadArea.contains(point) { return .dad }
        if let index = lanterns.firstIndex(where: { away(map.lampPlace($0), point) < 30 * unit }) { return .lantern(index) }
        return away(map.lamp, point, y: 30 * unit) < 46 * unit ? .lighthouse : .nothing
    }

    private func answer(_ thing: Thing, _ point: CGPoint) {
        switch thing {
        case .gull:
            tap(.light(0.8))
            gull.startle()
        case .teddysBoat: touchTeddysBoat()
        case .boat(let index):
            boats[index].heave.speed += 95
            boats[index].roll.speed += boats[index].place.x < point.x ? 2.4 : -2.4
            wake(boat: index)
            tap(.medium(0.6))
        case .dad: touchDad()
        case .lantern(let index):
            lanterns[index].speed += point.x < map.lampPlace(lanterns[index]).x ? 3.4 : -3.4
            wake(lantern: index)
        case .lighthouse:
            _ = evening.tower.wake(for: 26)
            tap(.medium(0.7))
        case .nothing: tap(.light(0.6))
        }
    }

    func lift() {
        guard finger.isDown else { return }
        catchUp()
        let pace = finger.pace, light = finger.light
        if pace > 430 * map.unit, map.isWater(light) {
            // Flung: a wave runs on where his finger was going.
            let way = CGVector(dx: finger.velocity.dx / pace, dy: finger.velocity.dy / pace)
            sea.roll(from: light, along: way, length: 62 * map.unit, height: min(13, 6 + pace / 220))
            tap(.medium(min(1, 0.5 + pace / 4000)))
        } else if finger.held > 1.1, map.isWater(light) {
            leap(near: light)
        }
        finger.isDown = false
    }

    /// The end of his way, if he let go before a frame saw it: a quick pull counts where he let go.
    private func catchUp() {
        let start = finger.last, way = CGVector(dx: finger.light.x - start.x, dy: finger.light.y - start.y)
        guard hypot(way.dx, way.dy) > 0 else { return }
        finger.last = finger.light
        let frame = 1.0 / 60, velocity = CGVector(dx: way.dx / frame, dy: way.dy / frame)
        // It never slows down what the frames have seen.
        if hypot(velocity.dx, velocity.dy) > finger.pace { finger.velocity = velocity }
        part(from: start, along: way, in: frame)
        wakeWhatIsNear(frame)
    }

    func lose() { finger.isDown = false }

    // MARK: Time

    func tick(_ seconds: Double) {
        guard map.size.width > 10 else { return }
        let seconds = min(seconds, 1 / 20)
        time += seconds
        if !isCalm { breeze += seconds }
        finger.idle += seconds
        sinceWave += seconds
        sinceLeap += seconds
        stir(seconds)
        sea.tick(seconds)
        glow(seconds)
        float(seconds)
        darken(seconds)
        swing(seconds)
        swim(seconds)
        breakOnPier()
        rain(seconds)
        fly(seconds)
        carry(seconds)
        feel(seconds)
        call(seconds)
        painter.draw(sea, look: seaLook, lights: lights)
        frame &+= 1
    }

    private func fly(_ seconds: Double) {
        let light = finger.power > 0.3 ? finger.light : nil
        gull.isCalm = isCalm
        gull.tick(seconds, light: light, isHeld: finger.isDown, perch: { perch($0) }, map: map)
        guard gull.hasLanded else { return }
        tap(.soft(0.4))
        gull.hasLanded = false
    }

    // MARK: For all of it

    /// How far `one`, moved down by `y`, is from `other`.
    func away(_ one: CGPoint, _ other: CGPoint, y: Double = 0) -> Double { hypot(one.x - other.x, one.y + y - other.y) }

    /// 0 to 1, always the same for the same two numbers.
    func chance(_ index: Int, _ salt: Int) -> Double {
        let mixed = sin(Double(index) * 12.9898 + Double(salt) * 78.233) * 43758.5453
        return mixed - mixed.rounded(.down)
    }
}
