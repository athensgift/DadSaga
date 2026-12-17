import CoreGraphics

/// What each part of the night remembers from one tick to the next, beside what is drawn (`SwampLullaby`).
extension Night {
    /// What his finger is doing.
    enum Grip { case open, swaying, carrying, stroking }

    struct Finger {
        let start: CGPoint
        var point: CGPoint
        /// Where it has been lately: a pull down or up is away from here.
        var slow: CGPoint
        var grip = Grip.open
        var held = 0.0
        var isOnBaby = false
        /// The sway as he took hold, and where the finger was.
        var sway = 0.0, anchor: CGPoint
        /// Where he took the baby up or down, and how far it was on its way.
        var carriedFrom = 0.0
        /// Went down out of a sway: it takes a longer pull, so that a slanting sway never lays the baby down.
        var hasSwayed = false
        var lastRing: CGPoint

        init(at point: CGPoint) {
            (start, self.point, slow, anchor, lastRing) = (point, point, point, point, point)
        }
    }

    struct Rocking {
        var speed = 0.0, lagSpeed = 0.0, dipSpeed = 0.0
        /// The end of the sway so far, until it turns.
        var farthest = 0.0
        /// How much he has been rocking lately.
        var activity = 0.0
    }

    /// The baby's way down to the cot, and up from it.
    struct Bedtime {
        /// How far on its way his finger wants it, 0 his chest, 1 the cot.
        var wish = 0.0
        /// In the cot: pulled far enough, he takes it up by himself.
        var isWanted = false
        var isLeaving = false
        /// How long it has been on the sheet.
        var lying = 0.0
        var lastNear = 0.0
    }

    struct Blink { var next: Double, time = 9.0 }
    struct Sight { var point: CGPoint, left: Double }

    struct Faces {
        var baby = Blink(next: 2), dad = Blink(next: 3)
        var yawn = 9.0, yawned = 0
        var giggle = 0.0
        /// Above 0 while the baby wakes.
        var waking = 0.0
        /// What the two of them look at, and for how long.
        var sight: Sight?
    }

    /// From one leaf to another.
    struct Hop { let from, pad: Int; var time = 0.0; let seconds: Double }

    struct Frog {
        var pad: Int
        var hop: Hop?
        /// Touched in the air: from where, for when it lands.
        var next: CGPoint?
        var squash = 0.0, squashSpeed = 0.0
        var awake = 0.0, peeks = 0.0, sings = 9.0

        init(pad: Int) { self.pad = pad }
        /// Where it sits, or will.
        var place: Int { hop?.pad ?? pad }
    }

    struct Firefly {
        let home: CGPoint
        var speed = CGVector.zero, lit = 0.0
    }

    struct Sky {
        /// The fireflies draw a heart while this lasts.
        var heart = 0.0
        var sinceHeart = 99.0, sinceFalling = 99.0, sinceMoon = 9.0
    }

    struct Swim {
        var speed = CGVector(dx: -14, dy: 0)
        var goal = CGPoint(x: 120, y: 520)
        var tail = 0.0
    }
}
