import CoreGraphics
import HeroArt

/// The child in its bed, all that moves it: it looks at what is new on the wall, laughs, claps, points and waves.
struct Onlooker {
    /// With Reduce Motion it doesn't point by itself.
    var isCalm = false
    private var look = PointSpring(.zero)
    private var leftHand = PointSpring(CGPoint(x: -12, y: -5))
    private var rightHand = PointSpring(CGPoint(x: 12, y: -5))
    private var joy = Spring(0)
    private var lean = Spring(0)
    private var bump = Spring(0)
    /// Seconds since it began to clap, to wave, and to look at what it likes.
    private var claps = 9.0
    private var waves = 9.0
    private var looks = 0.0
    private var favourite: Int?

    // MARK: What it sees

    /// Something came alive, or two met.
    mutating func cheer(_ index: Int, _ much: Double) {
        claps = 0
        favourite = index
        joy.speed += much
    }

    mutating func seeTrick(_ index: Int) {
        favourite = index
        looks = 0
        joy.speed += 4
    }

    mutating func seeBirdGo() { joy.speed += 3 }

    /// He touched it.
    mutating func wave() {
        waves = 0
        bump.speed += 5
        joy.speed += 5
    }

    // MARK: Time

    mutating func watch(
        _ scene: Theatre.Scene, _ holding: Theatre.Holding?, in room: Room, chance: () -> Double, _ seconds: Double
    ) -> WhyToyChild.Pose {
        claps += seconds
        waves += seconds
        looks += seconds
        let living = scene.pieces.filter { $0.figure.life > 0.7 && $0.light > 0.5 }
        // With nothing new it looks at each of them in turn.
        if looks > 4.2 {
            looks = 0
            let others = living.filter { $0.prop.rawValue != favourite }, next = others.isEmpty ? living : others
            favourite = next.isEmpty ? nil : next[Int(chance() * Double(next.count))].prop.rawValue
        }
        let isMoving = switch holding {
        case .toy, .bird: true
        case .shadow, .friend, nil: false
        }
        let goal = goal(scene, holding)
        turn(to: goal, in: room, seconds)
        let sway = 1.2 * sin(scene.beat) * (living.isEmpty ? 0 : 1)
        lean.step(to: (isMoving ? 7 : living.isEmpty ? 1.5 : 4) + sway, 1.1, 0.8, seconds)
        joy.step(to: claps < 1.7 || waves < 1.2 ? 1 : isMoving || !living.isEmpty ? 0.42 : 0.1, 1.6, 0.8, seconds)
        bump.step(to: 0, 2.4, 0.3, seconds)
        moveHands(pointingAt: isMoving || isCalm || living.isEmpty ? nil : goal, in: room, seconds)
        return pose(scene)
    }

    private func pose(_ scene: Theatre.Scene) -> WhyToyChild.Pose {
        var pose = WhyToyChild.Pose()
        pose.look = look.point
        pose.joy = joy.value.held(0, 1)
        pose.left = leftHand.point
        pose.right = rightHand.point
        pose.tilt = lean.value + bump.value * 8
        pose.time = scene.time
        pose.airTime = scene.airTime
        return pose
    }

    /// What it looks at: what he moves, or what it likes on the wall.
    private func goal(_ scene: Theatre.Scene, _ holding: Theatre.Holding?) -> CGPoint? {
        if case let .toy(index, _) = holding {
            let piece = scene.pieces[index]
            return piece.light > 0.4 ? piece.shadow.moved(0, -40 * piece.size) : piece.place.moved(0, -30)
        }
        if case .bird = holding, let bird = scene.birds.last { return bird.place }
        guard let favourite, scene.pieces[favourite].light > 0.5 else { return nil }
        return scene.pieces[favourite].shadow.moved(0, -50 * scene.pieces[favourite].size)
    }

    private mutating func turn(to goal: CGPoint?, in room: Room, _ seconds: Double) {
        let face = room.seat.moved(0, -76)
        let wish = goal.map { CGPoint(x: (($0.x - face.x) / 130).held(-1, 1), y: (($0.y - face.y) / 150).held(-1, 1)) }
        look.step(to: waves < 1.4 ? CGPoint(x: 0.1, y: 0.2) : wish ?? CGPoint(x: 0.35, y: 0.25), 2, 0.9, seconds)
    }

    private mutating func moveHands(pointingAt goal: CGPoint?, in room: Room, _ seconds: Double) {
        var left = CGPoint(x: -13, y: -5), right = CGPoint(x: 13, y: -5), pace = 3.0
        if waves < 1.3 {
            right = CGPoint(x: 25 + 5 * sin(waves * 15), y: -42)
        } else if claps > 0.15, claps < 1.7 {
            let open = 1.5 + 8 * abs(sin(claps * 8.4))
            left = CGPoint(x: -open + 2, y: -17)
            right = CGPoint(x: open + 2, y: -18)
            pace = 8
        } else if looks > 0.9, looks < 3.1, let goal {
            // With the arm of that side, so that it never crosses its face.
            let isLeft = goal.x < room.seat.x, shoulder = CGPoint(
                x: isLeft ? -WhyToyChild.shoulder.x : WhyToyChild.shoulder.x, y: WhyToyChild.shoulder.y
            )
            let from = room.seat.moved(shoulder.x * 1.7, shoulder.y * 1.7), way = max(1, far(goal, from))
            let hand = CGPoint(x: shoulder.x + (goal.x - from.x) / way * 27, y: shoulder.y + (goal.y - from.y) / way * 27)
            if isLeft { left = hand } else { right = hand }
        }
        leftHand.step(to: left, pace, 0.85, seconds)
        rightHand.step(to: right, pace, 0.85, seconds)
    }
}
