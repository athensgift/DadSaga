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
/// hold to cuddle, tip the bottle. None is needed: with no gesture it goes on by itself, more slowly.
extension SwampNightViewModel {
    /// The finger is here on the picture, in parts of the drawing's width.
    public func touch(x: Double, y: Double) {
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

    /// One gentle swing, for a dad who neither tilts nor drags.
    public func rockOnce() {
        guard night.current == .rocking else { return }
        swingLeft = Self.swingSeconds
    }

    /// What his hands do in these `seconds` for what he is doing now.
    func handling(seconds: Double) -> Handling {
        switch night.current {
        case .rocking: rock(seconds: seconds)
        case .feed: tipBottle(seconds: seconds)
        case .song: stroke(seconds: seconds)
        case .hug: holdClose(seconds: seconds)
        // The nappy moves with the finger itself, in `touch`.
        case .nappy, nil: .still
        }
    }

    /// His drag as a tilt. A thumb that only rests on the picture isn't one, and leaves the phone's tilt to work.
    private var dragged: RockingSample? {
        guard let finger, finger.hasMoved else { return nil }
        return RockingSample(tilt: (finger.x - finger.startX) * Self.degreesAcross)
    }

    // MARK: Singing

    private func stroke(seconds: Double) -> Handling {
        guard let finger else { return meter.rest(seconds: seconds) }
        let stroke = meter.read(RockingSample(tilt: finger.travelled * Self.strokeDegrees), seconds: seconds)
        guard stroke == .gentle else { return stroke }
        if passes(every: Self.noteSeconds, at: 0, seconds: seconds) {
            notes += 1
            taps += 1
        }
        gestureSeconds += seconds
        return .gentle
    }

    // MARK: Cuddling

    private func holdClose(seconds: Double) -> Handling {
        let isHolding = finger != nil
        if isHeldClose != isHolding {
            isHeldClose = isHolding
            gestureSeconds = 0
        }
        guard isHolding else { return .still }
        // Two soft taps and a pause, as a heart at rest.
        if passes(every: 1, at: 0.1, seconds: seconds) || passes(every: 1, at: 0.35, seconds: seconds) { taps += 1 }
        gestureSeconds += seconds
        return .gentle
    }

    /// Whether the gesture reaches, in these `seconds`, the moment `at` of a beat of `length`.
    private func passes(every length: Double, at moment: Double, seconds: Double) -> Bool {
        let before = ((gestureSeconds - moment) / length).rounded(.down)
        let after = ((gestureSeconds + seconds - moment) / length).rounded(.down)
        return after > before
    }

    // MARK: The bottle

    /// Tipped a little to either side and held there: how far is his own, from where the phone was as he began.
    private func tipBottle(seconds: Double) -> Handling {
        let drag = dragged
        let sample = drag ?? sensor.sample()
        var handling = Handling.still
        var tipped = 0.0
        if let sample {
            handling = meter.read(sample, seconds: seconds)
            if drag == nil, restingTilt == nil { restingTilt = sample.tilt }
            let resting = drag == nil ? restingTilt ?? sample.tilt : 0
            tipped = min(1, abs(sample.tilt - resting) / Self.pourDegrees)
        } else {
            handling = meter.rest(seconds: seconds)
            restingTilt = nil
        }
        if handling == .abrupt { tipped = 0 }
        pour += (tipped - pour) * min(1, seconds * 6)
        if handling == .abrupt { return .abrupt }
        return tipped > 0.6 ? .gentle : .still
    }

    // MARK: Rocking

    private func rock(seconds: Double) -> Handling {
        rockingSeconds += seconds
        let sample = dragged ?? sensor.sample()
        var rocking = Handling.still
        if let sample {
            rocking = meter.read(sample, seconds: seconds)
        } else {
            rocking = meter.rest(seconds: seconds)
            restingTilt = nil
        }
        // "Rock once" swings by itself; a hand that moves abruptly still stops it.
        let isSwinging = swingLeft > 0
        swingLeft = max(0, swingLeft - seconds)
        if isSwinging, rocking == .still { rocking = .gentle }

        let lean: Double = if rocking == .abrupt {
            0
        } else if isSwinging {
            Self.wave(1 - swingLeft / Self.swingSeconds) * 5
        } else if rocking == .gentle, let sample {
            leaning(sample.tilt, seconds: seconds)
        } else {
            // Sitting still, the hero rocks by himself.
            Self.wave(rockingSeconds / 4) * 2
        }
        sway += (min(Self.widestSway, max(-Self.widestSway, lean)) - sway) * min(1, seconds * 8)
        tapAtSwingEnd(rocking)
        return rocking
    }

    /// How far the phone leans from where it rests in his hand, which follows him slowly.
    private func leaning(_ tilt: Double, seconds: Double) -> Double {
        if dragged != nil { return tilt / 3 }
        let resting = restingTilt ?? tilt
        restingTilt = resting + (tilt - resting) * min(1, seconds / 3)
        return (tilt - resting) / 2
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
        swingLeft = 0
        restingTilt = nil
        rockingSeconds = 0
        gestureSeconds = 0
        swingSide = 0
        if sway != 0 { sway = 0 }
        if pour != 0 { pour = 0 }
        if isHeldClose { isHeldClose = false }
    }
}
