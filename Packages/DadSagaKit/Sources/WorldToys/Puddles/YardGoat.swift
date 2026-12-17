import HeroArt

/// The goat behind its fence (ADR-0143 §5): always on its own side. It shakes the water off, and a tap on it, or enough
/// water, sends it into the one puddle it has.
struct YardGoat {
    private enum Act { case calm, shaking(Double), goingIn(Double), comingOut(Double) }

    /// How long it shakes itself, hops in and comes out.
    private static let shake = 1.5, hop = 1.3, wayOut = 0.5
    /// How much of the hop is in the air.
    static let air = 0.4
    /// Dry again after so many seconds.
    private static let dry = 9.0

    private var act = Act.calm
    private var wetness = 0
    private var sinceWet = 0.0

    private var isInItsPuddle: Bool {
        switch act {
        case .calm, .shaking: false
        case .goingIn, .comingOut: true
        }
    }

    /// Water reaches it. The third time it has had enough, and it is its turn. Returns whether it shakes itself.
    mutating func getWet() -> Bool {
        guard !isInItsPuddle else { return false }
        wetness += 1
        sinceWet = 0
        if wetness >= 3 {
            goIn()
            return false
        }
        act = .shaking(0)
        return true
    }

    mutating func goIn() {
        if !isInItsPuddle { act = .goingIn(0) }
    }

    /// Returns whether it lands in its puddle now.
    mutating func tick(_ passed: Double, _ scene: inout NoLandStamping) -> Bool {
        sinceWet += passed
        scene.goatFill = min(1, scene.goatFill + passed * 0.3)
        switch act {
        case .calm:
            scene.goat = wetness > 0 && sinceWet < Self.dry ? .wet(1) : .watching
            if sinceWet >= Self.dry { wetness = 0 }
        case .shaking(let time):
            scene.goat = .wet(min(0.999, time / Self.shake))
            act = time + passed >= Self.shake ? .calm : .shaking(time + passed)
        case .goingIn(let time):
            let now = time + passed
            scene.goat = .goingIn(min(1, now / Self.hop))
            act = now >= Self.hop ? .comingOut(0) : .goingIn(now)
            guard time / Self.hop < Self.air, now / Self.hop >= Self.air else { return false }
            scene.goatFill = 0.5
            return true
        case .comingOut(let time):
            // Out again the way it came.
            scene.goat = .goingIn(Self.air * (1 - min(1, time / Self.wayOut)))
            wetness = 1
            sinceWet = 0
            act = time + passed >= Self.wayOut ? .shaking(0) : .comingOut(time + passed)
        }
        return false
    }
}
