import DesignSystem

extension SwampLullabyArt {
    /// The dad, without his arms.
    var dad: ArtNode {
        var pose = HeroPose.rest
        pose.look = scene.dadLook.dx * 1.7
        pose.eyeScale = scene.dadEyes
        pose.sway = -scene.lag * 5 - scene.near * 2
        pose.breath = 1 + scene.breath * 0.008
        let figure = GameDadArt.quiet(cast.dad, pose: pose)
        let parts = figure.children.first { $0.part == "body" }?.children ?? []
        let low: Set = ["cape", "torso", "hipItem", "medals", "legs"]
        // His arms, and what lies over them, are drawn with the baby.
        let drawnLater: Set = ["arm.left", "arm.right", "shoulderItem"]
        let head = parts.filter { !low.contains($0.part) && !drawnLater.contains($0.part) }
        let body = ArtNode.group("body", [
            parts.first { $0.part == "cape" }.map(cape),
            .group("legs", (parts.first { $0.part == "legs" }?.children ?? []).map(leg)),
            .group("torso", parts.filter { ["torso", "hipItem", "medals"].contains($0.part) }, y: drop),
            .group("head", head, x: scene.dadLook.dx * 0.8, y: drop + scene.dadLook.dy * 1.2,
                   rotation: .degrees(-scene.lag * 5 + bend * 5 + scene.dadLook.dx * 2.5, y: -6))
        ].compactMap { $0 }, y: -Self.soles)
        return standing("dad", body)
    }

    /// Something of his where he stands, leaning as he does.
    private func standing(_ name: String, _ body: ArtNode) -> ArtNode {
        let place = Self.centred(feet)
        return .group(name, [body], x: place.x, y: place.y, rotation: .degrees(lean),
                      scale: ArtScale(x: Self.dadScale, y: Self.dadScale))
    }

    /// It hangs straight down from his shoulders, and never under the floor.
    private func cape(_ cape: ArtNode) -> ArtNode {
        let cloth = ArtNode.group(
            "cloth", [cape], rotation: .degrees(-bend * 11, y: -4),
            scale: ArtScale(x: 1 - 0.1 * bend, y: 1 - drop / 52, pivot: ArtVector(x: 0, y: -4))
        )
        return .group("cape", [cloth], y: drop)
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

    /// The baby lies over his arms, and only the hand under its seat is round it.
    var held: ArtNode {
        let baby = SwampLullabyBaby(cast: cast, scene: scene, lying: lying).node
        let onShoulder = cast.dad.equipment.item(in: .shoulder).map { item in
            let cloth = HeroFigureArt.shoulderItem(item, glow: HeroPose.rest.glow)
            return standing("shoulder", .group("body", [cloth], y: drop - Self.soles))
        }
        return .group(
            "held", draw(rightArm, "right") + draw(leftArm, "left") + [onShoulder, baby, fingers].compactMap { $0 }
        )
    }

    private func draw(_ arm: Arm, _ name: String) -> [ArtNode] {
        let style = cast.dad.style, width = style.armWidth * Self.dadScale, sleeve = style.sleeve(cast.dad.skin)
        let shoulder = Self.centred(arm.shoulder), elbow = Self.centred(arm.elbow), hand = Self.centred(arm.hand)
        let back = ArtVector(x: elbow.x - hand.x, y: elbow.y - hand.y)
        let long = max(1, (back.x * back.x + back.y * back.y).squareRoot())
        let cuff = ArtVector(x: hand.x + back.x / long * 14, y: hand.y + back.y / long * 14)
        return [
            .limb("upper.\(name)", from: shoulder, to: elbow, width: width, sleeve),
            .limb("fore.\(name)", from: elbow, to: cuff, width: width, sleeve),
            .shape("palm.\(name)", .circle, 25, 25, .solid(.skin(cast.dad.skin, .base)), x: hand.x, y: hand.y),
            .shape("cuff.\(name)", .capsule, width + 2, 13, .solid(style.cuff), x: cuff.x, y: cuff.y,
                   rotation: .degrees(ArtRotation.fromDown(across: -back.x, down: -back.y)))
        ]
    }

    private var fingers: ArtNode {
        let hand = Self.centred(rightArm.hand), grip = Turn.ease(scene.hands, 0.8, 1)
        let skin = cast.dad.skin, long = 15.0
        return .group("fingers", [-1.0, 0, 1].flatMap { place -> [ArtNode] in
            let across = 9 - abs(place) * 1.5, along = place * 8.2
            return [
                .shape("edge.\(place)", .capsule, long + 1.6, 9.6, .solid(.skin(skin, .shade)), x: across, y: along,
                       opacity: grip),
                .shape("finger.\(place)", .capsule, long, 8, .solid(.skin(skin, .base)), x: across, y: along,
                       opacity: grip)
            ]
        }, x: hand.x, y: hand.y, rotation: .degrees(lying.turn))
    }
}
