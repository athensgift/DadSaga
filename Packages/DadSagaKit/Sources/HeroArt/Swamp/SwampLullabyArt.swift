import DesignSystem

/// The dad and the baby of the wordless Swamp, drawn for any moment between two poses: nothing in them jumps from one
/// drawing to another. The baby's head lies in the crook of his arm or in his hand, always (ADR-0133).
///
/// Here is where everything is. The dad's drawing is in `SwampLullabyArt+Dad.swift`, the baby's in `SwampLullabyBaby.swift`.
struct SwampLullabyArt {
    typealias Turn = SwampTurn
    struct Lying { var head: ArtVector, turn, yaw: Double }
    struct Arm { let shoulder, elbow, hand: ArtVector }

    static let dadScale = 2.4, babyScale = 1.3
    /// From his shoulder to his soles, in his own units.
    static let soles = 58.0

    let cast: SwampCast
    let scene: SwampLullaby

    // MARK: The dad

    var bend: Double { Turn.ease(scene.near, 0.3, 1) }
    var lean: Double { scene.sway * 6.5 + bend * 15 }
    var drop: Double { scene.dip * 8 + bend * 14 }
    var feet: ArtVector {
        let way = Turn.ease(scene.near, 0, 0.85)
        return ArtVector(
            x: Turn.mix(SwampLullaby.dadHome, SwampLullaby.dadAtCot, way) + scene.sway * 7, y: SwampLullaby.floor
        )
    }

    /// Where his shadow is.
    var shade: Double { feet.x }

    /// A point of his body, from between his shoulders, in the canvas's units.
    func onDad(_ x: Double, _ y: Double) -> ArtVector {
        let point = Turn.turned(ArtVector(x: x * Self.dadScale, y: (y + drop - Self.soles) * Self.dadScale), lean)
        return ArtVector(x: feet.x + point.x, y: feet.y + point.y)
    }

    // MARK: The baby

    /// Where the middle of its head is, how it is turned, and how far its face is turned up.
    var lying: Lying {
        let bed = SwampLullaby.pillowless
        let inCot = Lying(
            head: ArtVector(x: bed.x, y: bed.y), turn: -90,
            yaw: SwampLullabyBaby.upward + scene.gaze * 6 - scene.alert * 4
        )
        guard !scene.isInCot else { return inCot }
        let way = scene.carried
        let chest = onDad(-18, 11)
        // It swings a little after him, and up at both ends, as in a hammock.
        let inArms = ArtVector(
            x: chest.x + (scene.lag * 15 - scene.sway * 4), y: chest.y - scene.lag * scene.lag * 5 - scene.breath * 0.8
        )
        // Over the rail first, then down.
        let over = Turn.ease(way, 0, 0.72), down = Turn.ease(way, 0.4, 1)
        return Lying(
            head: ArtVector(
                x: Turn.mix(inArms.x, inCot.head.x, over),
                y: Turn.mix(inArms.y, inCot.head.y, down) - 24 * 4 * over * (1 - down) * 0.5
            ),
            turn: Turn.mix(-68 + scene.lag * 5, -90, Turn.ease(way, 0.1, 0.9)),
            yaw: Turn.mix(20 + scene.gaze * 16, inCot.yaw, Turn.ease(way, 0.15, 0.95))
        )
    }

    /// A point of the baby, from the middle of its head, in the canvas's units.
    func onBaby(_ x: Double, _ y: Double) -> ArtVector {
        let lying = lying, scale = Self.babyScale
        let point = Turn.turned(ArtVector(x: x * scale, y: y * scale), lying.turn)
        return ArtVector(x: lying.head.x + point.x, y: lying.head.y + point.y)
    }

    // MARK: His arms

    var leftArm: Arm {
        // The crook of his elbow under its head and his hand under its seat; over the cot, his hand under its head.
        let way = handsWay
        let neck = scene.isInCot ? -15 : Turn.mix(-22, -15, Turn.ease(scene.carried, 0.75, 1))
        let under = Turn.mix(onBaby(-18, 37), onBaby(neck, 4), way)
        let side = onDad(-31, 30 + scene.lag)
        return arm(
            from: onDad(-25, 3), to: Turn.mix(side, under, scene.hands),
            half: Turn.mix(38, Turn.mix(56, 50, way), scene.hands), way: Turn.mix(0.25, 1, scene.hands)
        )
    }

    var rightArm: Arm {
        let way = handsWay
        let under = Turn.mix(onBaby(-13, 43), onBaby(-17, 42), way)
        // With nobody to hold, on the rail.
        let side = ArtVector(x: 205, y: 339)
        return arm(
            from: onDad(25, 3), to: Turn.mix(side, under, scene.hands),
            half: Turn.mix(32, Turn.mix(51, 42, way), scene.hands),
            way: Turn.mix(-0.9, Turn.mix(-1, -0.5, way), scene.hands)
        )
    }

    /// From his arms round it, 0, to his hands under it, 1.
    private var handsWay: Double { scene.isInCot ? 1 : Turn.ease(scene.carried, 0.05, 0.6) }

    /// Two equal halves, bent to the side `way` points to, as long as they need to be.
    private func arm(from shoulder: ArtVector, to hand: ArtVector, half: Double, way: Double) -> Arm {
        let across = hand.x - shoulder.x, down = hand.y - shoulder.y
        let long = max(1, (across * across + down * down).squareRoot())
        let half = max(half, long * 0.515)
        let out = (half * half - long * long / 4).squareRoot() * way
        let elbow = ArtVector(
            x: (shoulder.x + hand.x) / 2 - down / long * out, y: (shoulder.y + hand.y) / 2 + across / long * out
        )
        return Arm(shoulder: shoulder, elbow: elbow, hand: hand)
    }

    /// From the canvas's top left to its middle, where a drawing's own zero is.
    static func centred(_ point: ArtVector) -> ArtVector {
        ArtVector(x: point.x - SwampLullaby.size.width / 2, y: point.y - SwampLullaby.size.height / 2)
    }
}
