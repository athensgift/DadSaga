import DesignSystem

/// The dad and the baby of the wordless Swamp, drawn for any moment between two poses: nothing in them jumps from one
/// drawing to another. The baby's head lies in the crook of his arm or in his hand, always (ADR-0133).
struct SwampLullabyArt {
    let cast: SwampCast
    let scene: SwampLullaby

    private typealias Turn = SwampTurn
    private static let dadScale = 2.4, babyScale = 1.3
    /// From his shoulder to his soles, in his own units.
    private static let soles = 58.0
    /// How far its face turns up as it lies on its back: all of it stays in sight.
    private static let upward = 63.0

    // MARK: Where everything is, in the canvas's units

    private var bend: Double { Turn.ease(scene.near, 0.3, 1) }
    private var lean: Double { scene.sway * 6.5 + bend * 15 }
    private var drop: Double { scene.dip * 8 + bend * 14 }
    private var feet: ArtVector {
        ArtVector(
            x: Turn.mix(SwampLullaby.dadHome, SwampLullaby.dadAtCot, Turn.ease(scene.near, 0, 0.85)) + scene.sway * 7,
            y: SwampLullaby.floor
        )
    }

    /// Where his shadow is.
    var shade: Double { feet.x }

    private func onDad(_ x: Double, _ y: Double) -> ArtVector {
        let point = Turn.turned(ArtVector(x: x * Self.dadScale, y: (y + drop - Self.soles) * Self.dadScale), lean)
        return ArtVector(x: feet.x + point.x, y: feet.y + point.y)
    }

    private struct Lying { var head: ArtVector; var turn, yaw: Double }

    private var lying: Lying {
        let inCot = Lying(
            head: ArtVector(x: SwampLullaby.pillowless.x, y: SwampLullaby.pillowless.y), turn: -90, yaw: Self.upward + scene.gaze * 6 - scene.alert * 4
        )
        guard !scene.isInCot else { return inCot }
        let way = scene.carried
        let chest = onDad(-18, 11)
        // It swings a little after him, and up at both ends, as in a hammock.
        let inArms = ArtVector(x: chest.x + (scene.lag * 15 - scene.sway * 4), y: chest.y - scene.lag * scene.lag * 5 - scene.breath * 0.8)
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

    private func onBaby(_ x: Double, _ y: Double) -> ArtVector {
        let lying = lying, point = Turn.turned(ArtVector(x: x * Self.babyScale, y: y * Self.babyScale), lying.turn)
        return ArtVector(x: lying.head.x + point.x, y: lying.head.y + point.y)
    }

    private static func centred(_ point: ArtVector) -> ArtVector {
        ArtVector(x: point.x - SwampLullaby.size.width / 2, y: point.y - SwampLullaby.size.height / 2)
    }

    // MARK: The dad, without his arms

    var dad: ArtNode {
        var pose = HeroPose.rest
        pose.look = scene.dadLook.dx * 1.7
        pose.eyeScale = scene.dadEyes
        pose.sway = -scene.lag * 5 - scene.near * 2
        pose.breath = 1 + scene.breath * 0.008
        let figure = GameDadArt.quiet(cast.dad, pose: pose)
        let parts = figure.children.first { $0.part == "body" }?.children ?? []
        let low: Set = ["cape", "torso", "medals", "legs"]
        var behind: [ArtNode] = [], head: [ArtNode] = [], legs: [ArtNode] = []
        for part in parts where part.part != "arm.left" && part.part != "arm.right" {
            if part.part == "legs" { legs = part.children } else if low.contains(part.part) { behind.append(part) } else { head.append(part) }
        }
        let body = ArtNode.group("body", [
            behind.first { $0.part == "cape" }.map(cape),
            .group("legs", legs.map(leg)),
            .group("torso", behind.filter { $0.part != "cape" }, y: drop),
            .group("head", head, x: scene.dadLook.dx * 0.8, y: drop + scene.dadLook.dy * 1.2,
                   rotation: .degrees(-scene.lag * 5 + bend * 5 + scene.dadLook.dx * 2.5, y: -6))
        ].compactMap { $0 }, y: -Self.soles)
        let at = Self.centred(feet)
        return .group("dad", [body], x: at.x, y: at.y, rotation: .degrees(lean), scale: ArtScale(x: Self.dadScale, y: Self.dadScale))
    }

    /// It hangs straight down from his shoulders, and never under the floor.
    private func cape(_ cape: ArtNode) -> ArtNode {
        .group("cape", [.group("cloth", [cape], rotation: .degrees(-bend * 11, y: -4), scale: ArtScale(x: 1 - 0.1 * bend, y: 1 - drop / 52, pivot: ArtVector(x: 0, y: -4)))],
               y: drop)
    }

    /// His trousers shorten as he bends; a foot rises as he steps, or as his weight leaves it.
    private func leg(_ part: ArtNode) -> ArtNode {
        var part = part
        let isLeft = part.part.hasSuffix("left")
        let step = max(0, GameMotion.wave(scene.steps / 2 + (isLeft ? 0 : 0.5))) * scene.stride * 6
        let rest = max(0, (isLeft ? scene.sway : -scene.sway) - 0.3) * 4
        let rise = step + rest
        if part.part.hasPrefix("trouser"), case let .shape(shape, size, paint) = part.content {
            let height = max(6, size.height - drop - rise + 4)
            part.content = .shape(shape, size: ArtSize(width: size.width, height: height), paint: paint)
            part.offset.y = 51 - rise - height / 2
        } else {
            // His shoes stay flat on the floor.
            part.offset.y -= rise + part.offset.x * lean * 0.0175
            part.rotation = .degrees(-lean)
        }
        return part
    }

    // MARK: His arms and the baby

    private struct Arm { let shoulder, elbow, hand: ArtVector }

    /// Two equal halves, bent to the side `way` points to, as long as they need to be.
    private func arm(from shoulder: ArtVector, to hand: ArtVector, half: Double, way: Double) -> Arm {
        let dx = hand.x - shoulder.x, dy = hand.y - shoulder.y, long = max(1, (dx * dx + dy * dy).squareRoot())
        let half = max(half, long * 0.515)
        let out = (half * half - long * long / 4).squareRoot() * way
        return Arm(
            shoulder: shoulder, elbow: ArtVector(x: (shoulder.x + hand.x) / 2 - dy / long * out, y: (shoulder.y + hand.y) / 2 + dx / long * out),
            hand: hand
        )
    }

    private var leftArm: Arm {
        // The crook of his elbow under its head and his hand under its seat; over the cot, his hand under its head.
        let way = scene.isInCot ? 1 : Turn.ease(scene.carried, 0.05, 0.6)
        let under = Turn.mix(onBaby(-18, 37), onBaby(scene.isInCot ? -15 : Turn.mix(-22, -15, Turn.ease(scene.carried, 0.75, 1)), 4), way)
        let side = onDad(-31, 30 + scene.lag)
        return arm(from: onDad(-25, 3), to: Turn.mix(side, under, scene.hands), half: Turn.mix(38, Turn.mix(56, 50, way), scene.hands),
                   way: Turn.mix(0.25, 1, scene.hands))
    }

    private var rightArm: Arm {
        let way = scene.isInCot ? 1 : Turn.ease(scene.carried, 0.05, 0.6)
        let under = Turn.mix(onBaby(-13, 43), onBaby(-17, 42), way)
        // With nobody to hold, on the rail.
        let side = ArtVector(x: 205, y: 339)
        return arm(from: onDad(25, 3), to: Turn.mix(side, under, scene.hands), half: Turn.mix(32, Turn.mix(51, 42, way), scene.hands),
                   way: Turn.mix(-0.9, Turn.mix(-1, -0.5, way), scene.hands))
    }

    private func draw(_ arm: Arm, _ name: String) -> [ArtNode] {
        let style = cast.dad.style, width = style.armWidth * Self.dadScale
        let shoulder = Self.centred(arm.shoulder), elbow = Self.centred(arm.elbow), hand = Self.centred(arm.hand)
        let back = ArtVector(x: elbow.x - hand.x, y: elbow.y - hand.y), long = max(1, (back.x * back.x + back.y * back.y).squareRoot())
        let cuff = ArtVector(x: hand.x + back.x / long * 14, y: hand.y + back.y / long * 14)
        return [
            .limb("upper.\(name)", from: shoulder, to: elbow, width: width, style.sleeve(cast.dad.skin)),
            .limb("fore.\(name)", from: elbow, to: cuff, width: width, style.sleeve(cast.dad.skin)),
            .shape("palm.\(name)", .circle, 25, 25, .solid(.skin(cast.dad.skin, .base)), x: hand.x, y: hand.y),
            .shape("cuff.\(name)", .capsule, width + 2, 13, .solid(style.cuff), x: cuff.x, y: cuff.y,
                   rotation: .degrees(ArtRotation.fromDown(across: -back.x, down: -back.y)))
        ]
    }

    /// The baby lies over his arms, and only the hand under its seat is round it.
    var held: ArtNode {
        let right = rightArm, hand = Self.centred(right.hand), grip = Turn.ease(scene.hands, 0.8, 1)
        let skin = cast.dad.skin, long = 15.0
        let fingers = ArtNode.group("fingers", [-1.0, 0, 1].flatMap { place -> [ArtNode] in
            let across = 9 - abs(place) * 1.5, along = place * 8.2
            return [
                .shape("edge.\(place)", .capsule, long + 1.6, 9.6, .solid(.skin(skin, .shade)), x: across, y: along, opacity: grip),
                .shape("finger.\(place)", .capsule, long, 8, .solid(.skin(skin, .base)), x: across, y: along, opacity: grip)
            ]
        }, x: hand.x, y: hand.y, rotation: .degrees(lying.turn))
        return .group("held", draw(right, "right") + draw(leftArm, "left") + [baby, fingers])
    }

    // MARK: The baby

    private var baby: ArtNode {
        let lying = lying, at = Self.centred(lying.head)
        return .group("baby", body(yaw: lying.yaw) + [head(yaw: lying.yaw)], x: at.x, y: at.y, rotation: .degrees(lying.turn),
                      scale: ArtScale(x: Self.babyScale, y: Self.babyScale))
    }

    private static let suit = ArtPaint.gradient(.clothes(.baby, .base), .clothes(.baby, .shade))
    private static let sleeve = ArtPaint.solid(.clothes(.baby, .shade))

    /// `yaw`: 0 facing us, 90 facing up as it lies on its back.
    private func body(yaw: Double) -> [ArtNode] {
        let flat = min(1, yaw / Self.upward), lively = scene.kick
        let back = -6.5 * flat
        let skin = ArtPaint.solid(.skin(cast.childSkin, .base))
        func leg(_ name: String, _ side: Double) -> [ArtNode] {
            let beat = GameMotion.wave(scene.wave + (side < 0 ? 0 : 0.45)) * lively
            let hip = ArtVector(x: side * 7 * (1 - flat) + back, y: 38)
            let knee = Turn.mix(ArtVector(x: side * 12, y: 49 - beat * 2), ArtVector(x: 9 + side * 2 + beat * 5, y: 50 - beat * 3), flat)
            let foot = Turn.mix(ArtVector(x: side * 9 + beat * 2, y: 61 - beat * 4), ArtVector(x: -14 + side * 2 + max(0, beat) * 18, y: 62 + beat * 2), flat)
            let paint = side < 0 ? Self.suit : Self.sleeve
            return [
                .limb("thigh.\(name)", from: hip, to: knee, width: 14, paint), .limb("shin.\(name)", from: knee, to: foot, width: 12, paint),
                .shape("foot.\(name)", .circle, 12.5, 12.5, Self.sleeve, x: foot.x, y: foot.y)
            ]
        }
        func arm(_ name: String, _ side: Double) -> [ArtNode] {
            let beat = GameMotion.wave(scene.wave * 0.8 + (side < 0 ? 0.3 : 0)) * lively
            let shoulder = ArtVector(x: 15 * Turn.sine(side * 90 + yaw) + back * 0.5, y: 18)
            let up = side < 0
                ? Turn.mix(ArtVector(x: -20 + beat * 2, y: 5 + beat * 5), ArtVector(x: 25 + beat * 4, y: 18 + beat * 6), flat)
                : ArtVector(x: 27 + beat * 3, y: 8 + beat * 6)
            let rest = side < 0 ? ArtVector(x: -1 + back * 0.4, y: 31) : ArtVector(x: 10, y: 29)
            let hand = Turn.mix(rest, up, min(1, lively * 1.15))
            return [
                .limb("arm.\(name)", from: shoulder, to: hand, width: 9.5, Self.sleeve),
                .shape("hand.\(name)", .circle, 9.5, 9.5, skin, x: hand.x, y: hand.y)
            ]
        }
        let facing = Turn.cosine(yaw)
        return leg("far", 1) + arm("far", 1) + [
            .shape("torso", .roundedRectangle(cornerRadius: 15), 34 - 2 * flat + scene.breath * 0.9, 38, Self.suit, x: back, y: 26),
            ArtNode(part: "star", content: .symbol("star.fill", pointSize: 10, color: .ink(.highlight, 0.85)),
                    scale: ArtScale(x: max(0.05, facing), y: 1), offset: ArtVector(x: back + 15 * Turn.sine(yaw), y: 25),
                    opacity: max(0, min(1, facing * 3)))
        ] + leg("near", -1) + arm("near", -1)
    }

    /// A ball with a face on it: what is further round it is narrower, and then out of sight.
    private func head(yaw: Double) -> ArtNode {
        let radius = ChildFigureArt.Proportions(.baby).headRadius
        let skin = ArtPaint.solid(.skin(cast.childSkin, .base)), shade = ArtPaint.solid(.skin(cast.childSkin, .shade))
        // As wide as the ball is at that height, so that nothing stands past its edge.
        func across(_ degrees: Double, _ y: Double = 0) -> (x: Double, width: Double) {
            ((radius * radius - y * y).squareRoot() * Turn.sine(degrees + yaw), max(0, Turn.cosine(degrees + yaw)))
        }
        func shown(_ width: Double) -> Double { min(1, max(0, width - 0.3) * 5) }
        var behind: [ArtNode] = [], front: [ArtNode] = []
        for side in [-1.0, 1] {
            let name = side < 0 ? "near" : "far", ear = across(side * 90)
            let node = ArtNode.shape("ear.\(name)", .ellipse, 7, 9, shade, x: ear.x, y: 2)
            if ear.width > 0.02 { front.append(node) } else { behind.append(node) }
            let blush = across(side * 44, 9)
            front.append(.shape("blush.\(name)", .ellipse, 9 * blush.width, 6.5, .solid(.ink(.blush, 0.55)), x: blush.x * 0.92, y: 9,
                                opacity: shown(blush.width)))
            front.append(eye(name, side, across(side * 25 + scene.gaze * 4), shown))
        }
        let nose = across(0), mouth = across(0, 12.5)
        front.append(.shape("nose", .ellipse, 4.5 * max(0.3, nose.width), 3.4, shade, x: nose.x * 0.98, y: 6, opacity: 0.55 * shown(nose.width)))
        let open = scene.yawn
        front.append(.group("mouth", [
            .shape("line", .ellipseArc(start: 0, end: 0.5), 8, 2 + 5 * scene.smile, .stroke(.ink(.ink), ArtStroke(width: 1.7, cap: .round)),
                   y: -1.2 * scene.smile, opacity: 1 - min(1, open * 4)),
            .shape("open", .ellipse, 4 + 5 * open, 2 + 10 * open, .solid(.ink(.ink, 0.88)), opacity: min(1, open * 4)),
            .shape("tongue", .ellipse, 5 * open, 4 * open, .solid(.ink(.blush)), y: 3 * open, opacity: min(1, open * 2))
        ], x: mouth.x * 0.9, y: 12.5 + open * 1.5, scale: ArtScale(x: max(0.3, mouth.width), y: 1)))
        // Its hair is a soft cap, over the top as it faces us and round the back as it lies: the face is a smaller ball
        // that touches the chin, so the line between them is always round.
        let side = Turn.sine(yaw), thick = 4 + side
        let toward = ArtVector(x: side, y: 1 - 0.55 * side), long = (toward.x * toward.x + toward.y * toward.y).squareRoot()
        let way = ArtVector(x: toward.x / long, y: toward.y / long), outer = radius + 0.7, face = radius - thick
        let hair = ArtPaint.solid(.hair(cast.childFeatures.hairColor?.tone ?? cast.childSkin.naturalHair.tones.hair))
        let tufts = [-1.0, 0, 1].map { place -> ArtNode in
            let turn = place * 17 - 24 * side
            return .shape("tuft.\(place)", .capsule, 5, 11, hair, x: outer * Turn.sine(turn), y: -outer * Turn.cosine(turn),
                          rotation: .degrees(turn + place * 12 + scene.lag * 3))
        }
        return .group("head", behind + tufts + [
            .shape("hair", .circle, outer * 2, outer * 2, hair, x: -way.x * 1.4, y: -way.y * 1.4),
            .shape("nose.edge", .ellipse, 8, 6, skin, x: nose.x * 0.98, y: 5),
            // Its jaw is bare too, down to the neck.
            .shape("jaw", .circle, face * 2, face * 2, skin, x: thick * 0.1, y: thick),
            .shape("skull", .circle, face * 2, face * 2, skin, x: way.x * thick, y: way.y * thick)
        ] + front, rotation: .degrees(scene.yawn * -7 + scene.alert * 3))
    }

    private func eye(_ name: String, _ side: Double, _ at: (x: Double, width: Double), _ shown: (Double) -> Double) -> ArtNode {
        let open = min(1.15, max(0, scene.eyes)), high = 10.5, wide = 8.5
        let shut = 1 - min(1, open), cut = high * shut
        let ink = ArtPaint.solid(.ink(.ink))
        let size = max(1, open)
        return .group("eye.\(name)", [
            .shape("ball", .ellipse, wide, high, ink, clip: .rect(x: 0, y: cut, width: wide, height: high - cut)),
            .shape("glint", .circle, 3, 3, .solid(.ink(.highlight)), x: 1.3 + scene.gaze, y: -2 + cut * 0.4, opacity: min(1, max(0, (open - 0.35) * 4))),
            .shape("spark", .circle, 1.5, 1.5, .solid(.ink(.highlight, 0.8)), x: -1.5 + scene.gaze, y: 2.4, opacity: min(1, max(0, (open - 0.2) * 4))),
            // The lid comes down, and at the end is all there is.
            .shape("lid", .ellipseArc(start: 0, end: 0.5), wide + 1.6, 1.2 + 4.8 * shut * shut, .stroke(.ink(.ink), ArtStroke(width: 1.9, cap: .round)),
                   y: -high / 2 + cut * (1 - 0.3 * shut * shut), opacity: min(1, max(0, (1.02 - open) * 5))),
            .shape("brow", .capsule, 7, 1.5, .solid(.hair(cast.childFeatures.hairColor?.tone ?? cast.childSkin.naturalHair.tones.hair)), y: -9 - scene.alert * 2.5 + (1 - min(1, open)) * 1.5,
                   rotation: .degrees(side * (5 - scene.alert * 8)), opacity: min(1, max(0, at.width - 0.5) * 4) * min(1, max(0, open * 2)))
        ], x: at.x, y: 0.5, scale: ArtScale(x: max(0.2, at.width) * size, y: size)).seen(shown(at.width))
    }
}

private extension ArtNode {
    /// Opacity is the leaves' own.
    func seen(_ part: Double) -> ArtNode {
        guard part < 1 else { return self }
        var node = self
        node.content = .group(children.map { child in
            var child = child
            child.opacity *= part
            return child
        })
        return node
    }
}
