import Domain
import Foundation

/// A finger on the picture. Places and lengths are parts of the drawing's width.
struct Finger: Equatable {
    let startX: Double
    var x: Double
    var y: Double
    /// How long a way it has made, in any direction.
    var travelled = 0.0
    /// Whether it has gone to one side, which a resting thumb's small shakes never add up to.
    var hasMoved = false

    init(x: Double, y: Double) {
        startX = x
        self.x = x
        self.y = y
    }
}

// MARK: - His gestures

/// One for each thing he does, with one hand (ADR-0133 §5): tilt or drag to rock, slide the nappy, stroke as he sings,
/// hold to cuddle, tip the bottle. None is needed, as each has a button that does it. Let go, it waits (ADR-0139 §1).
extension SwampNightViewModel {
    /// The finger is here on the picture, in parts of the drawing's width.
    public func touch(x: Double, y: Double) {
        isHere()
        guard var finger else {
            meter.lift()
            finger = Finger(x: x, y: y)
            return
        }
        let across = x - finger.x
        finger.travelled += (across * across + (y - finger.y) * (y - finger.y)).squareRoot()
        finger.x = x
        finger.y = y
        if abs(x - finger.startX) > 0.03 { finger.hasMoved = true }
        // It takes over from the phone's tilt: a new measure, not a move.
        if finger.hasMoved, self.finger?.hasMoved == false, night.current != .song { meter.lift() }
        self.finger = finger
        // Both nappies go the same way: the old one out, the clean one in.
        if night.current == .nappy { night.change(by: across / Self.nappyWidths) }
    }

    public func touchEnded() {
        guard finger != nil else { return }
        finger = nil
        meter.lift()
    }

    /// The button does a part of what his hand would, at the same pace.
    public func act() {
        isHere()
        guard let comfort = night.current, !night.isDone else { return }
        let whole = SwampNight.seconds(of: comfort)
        owed = min(owed + whole * Self.pressShare, whole * 3 * Self.pressShare)
    }

    /// What his hands do in these `seconds` for what he is doing now, and the picture with them.
    func handling(seconds: Double) -> Handling {
        guard let comfort = night.current, !night.isDone else {
            // The deck comes to rest; the rest of the picture stays as he left it.
            lean(to: 0, seconds: seconds)
            return .still
        }
        let sample = comfort == .rocking || comfort == .feed ? dragged ?? sensor.sample() : nil
        var handling = hand(at: comfort, sample: sample, seconds: seconds)
        let isButton = owed > 0 && handling == .still
        if handling != .abrupt { owed = max(0, owed - seconds) }
        if isButton { handling = .gentle }
        switch comfort {
        case .rocking: rock(handling, isButton: isButton, seconds: seconds)
        case .feed: tip(to: isButton ? 1 : handling == .abrupt ? 0 : tipped, seconds: seconds)
        case .song: sing(handling, seconds: seconds)
        case .hug: holdClose(handling, seconds: seconds)
        case .nappy: break
        }
        if handling == .gentle { gestureSeconds += seconds }
        return handling
    }

    private func hand(at comfort: Comfort, sample: RockingSample?, seconds: Double) -> Handling {
        switch comfort {
        case .rocking, .feed:
            guard let sample else {
                restingTilt = nil
                offLevel = 0
                return meter.rest(seconds: seconds)
            }
            let handling = meter.read(sample, seconds: seconds)
            measure(sample.tilt, seconds: seconds)
            if handling == .abrupt { return .abrupt }
            if comfort == .feed { return tipped > Self.pouring ? .gentle : .still }
            // A hand that only holds the phone sways a little too.
            sinceSwing = dragged != nil || abs(offLevel) > Self.leastSwing ? 0 : sinceSwing + seconds
            return sinceSwing < Self.swingPause ? handling : .still
        case .song:
            guard let finger else { return meter.rest(seconds: seconds) }
            return meter.read(RockingSample(tilt: finger.travelled * Self.strokeDegrees), seconds: seconds)
        case .hug: return finger == nil ? .still : .gentle
        // The nappy moves with the finger itself, in `touch`.
        case .nappy: return .still
        }
    }

    /// His drag as a tilt. A thumb that only rests on the picture isn't one, and leaves the phone's tilt to work.
    private var dragged: RockingSample? {
        guard let finger, finger.hasMoved else { return nil }
        return RockingSample(tilt: (finger.x - finger.startX) * Self.degreesAcross)
    }

    // MARK: Singing and cuddling

    private func sing(_ handling: Handling, seconds: Double) {
        guard handling == .gentle else { return }
        hasSung = true
        if passes(every: Self.noteSeconds, at: 0, seconds: seconds) {
            notes += 1
            taps += 1
        }
    }

    private func holdClose(_ handling: Handling, seconds: Double) {
        let isHolding = handling == .gentle
        if isHeldClose != isHolding {
            isHeldClose = isHolding
            gestureSeconds = 0
        }
        guard isHolding else { return }
        // Two soft taps and a pause, as a heart at rest.
        if passes(every: 1, at: 0.1, seconds: seconds) || passes(every: 1, at: 0.35, seconds: seconds) { taps += 1 }
    }

    /// Whether the gesture reaches, in these `seconds`, the moment `at` of a beat of `length`.
    private func passes(every length: Double, at moment: Double, seconds: Double) -> Bool {
        let before = ((gestureSeconds - moment) / length).rounded(.down)
        let after = ((gestureSeconds + seconds - moment) / length).rounded(.down)
        return after > before
    }

    // MARK: The bottle

    /// Tipped a little to either side and held there, from 0 to 1.
    private var tipped: Double { min(1, abs(offLevel) / Self.pourDegrees) }

    /// How far the phone is from where it rests in his hand. That follows him slowly, and at once while he settles his grip
    /// after the button; not while he holds the bottle tipped. A drag is measured from where it began.
    private func measure(_ tilt: Double, seconds: Double) {
        guard dragged == nil else {
            offLevel = tilt
            // The phone may have moved meanwhile: its rest is measured anew.
            restingTilt = nil
            return
        }
        gripSeconds += seconds
        let resting = gripSeconds < Self.settlingSeconds ? tilt : restingTilt ?? tilt
        offLevel = tilt - resting
        let isPouring = night.current == .feed && tipped > Self.pouring
        restingTilt = isPouring ? resting : resting + offLevel * min(1, seconds / 3)
    }

    private func tip(to target: Double, seconds: Double) { pour += (target - pour) * min(1, seconds * 6) }

    // MARK: Rocking

    /// With the phone, his finger, or the button's one swing.
    private func rock(_ handling: Handling, isButton: Bool, seconds: Double) {
        let swing: Double = if handling != .gentle {
            0
        } else if !isButton {
            offLevel / (dragged == nil ? 2 : 3)
        } else {
            Self.wave(gestureSeconds / (SwampNight.seconds(of: .rocking) * Self.pressShare)) * 5
        }
        lean(to: swing, seconds: seconds)
        tapAtSwingEnd(handling)
    }

    private func lean(to target: Double, seconds: Double) {
        guard sway != target else { return }
        sway += (min(Self.widestSway, max(-Self.widestSway, target)) - sway) * min(1, seconds * 8)
        if abs(sway - target) < 0.01 { sway = target }
    }

    private func tapAtSwingEnd(_ rocking: Handling) {
        guard rocking == .gentle, abs(sway) > 1.5 else { return }
        let side: Double = sway > 0 ? 1 : -1
        if side != swingSide, swingSide != 0 { taps += 1 }
        swingSide = side
    }

    /// From -1 to 1 and back, once every turn.
    private static func wave(_ turns: Double) -> Double { sin(turns * 2 * .pi) }

    /// Nothing of the last gesture is left. The finger may still be down, and goes on from where it is.
    func restHands() {
        meter.reset()
        finger = finger.map { Finger(x: $0.x, y: $0.y) }
        owed = 0
        hasSung = false
        restingTilt = nil
        offLevel = 0
        gripSeconds = 0
        sinceSwing = .infinity
        gestureSeconds = 0
        swingSide = 0
        if sway != 0 { sway = 0 }
        if pour != 0 { pour = 0 }
        if isHeldClose { isHeldClose = false }
    }
}
