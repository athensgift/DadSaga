import DesignSystem

/// The dad of the Swamp's night (ADR-0133 §4): his own drawing, with a quiet face, and his arms round the baby.
enum SwampDadArt {
    /// Every part of the standing dad that is replaced or looked for here.
    static let reliedOn = [
        ["body"], ["body", "arm.left"], ["body", "arm.right"], ["body", "head"], mouth, brow("left"), brow("right"),
        eye("left"), eye("right")
    ]
    private static let mouth = ["body", "head", "beard", "mouth"]
    private static func brow(_ side: String) -> [String] { ["body", "head", "brow.\(side)"] }
    private static func eye(_ side: String) -> [String] { ["body", "head", "eye.\(side)"] }

    /// Standing, with the baby in his arms, or beside the cot when `baby` is `nil`. `pour`, from 0 to 1, is how far he
    /// tips the bottle; `nil` for no bottle.
    static func dad(
        _ cast: SwampCast, baby mood: SwampBabyMood?, isHugging: Bool = false, bottle pour: Double? = nil,
        pose: HeroPose = .rest
    ) -> ArtNode {
        var pose = pose
        // He looks at the baby: in his arms on one side, in the cot on the other.
        pose.look = mood == nil ? 1.5 : -1
        pose.pump = 0
        let figure = HeroFigureArt.figure(
            style: cast.style, skin: cast.skin, features: cast.features, equipment: cast.equipment, pose: pose,
            isCheering: false
        )
        let quiet = quietFace(figure, isWorried: mood?.worriesDad ?? false, hasClosedEyes: isHugging)
        guard let mood else { return quiet }
        return quiet.replacing(["body"]) { body in
            var body = body
            var parts = body.children
            // Where his own arms are, so what he wears on his shoulder stays over them.
            let arms = parts.firstIndex { $0.part == "arm.left" } ?? parts.endIndex
            parts.insert(contentsOf: upperArms(cast), at: arms)
            parts.removeAll { $0.part == "arm.left" || $0.part == "arm.right" }
            parts.append(held(cast, mood: mood, isHugging: isHugging, pose: pose))
            parts += underArm(cast)
            if let pour { parts += [bottle(pour: pour)] + feedingArm(cast) } else { parts += overArm(cast) }
            body.content = .group(parts)
            return body
        }
    }

    /// A small closed mouth instead of his everyday wide smile, which would read as laughing at the crying.
    private static func quietFace(_ figure: ArtNode, isWorried: Bool, hasClosedEyes: Bool) -> ArtNode {
        let quiet = figure
            .replacing(mouth) { mouth in
                var mouth = mouth
                // White on a beard; ink where the everyday smile needs an outline too.
                let ink: HeroInk = mouth.children.contains { $0.part == "outline" } ? .ink : .highlight
                mouth.content = .group([
                    .shape("line", .ellipseArc(start: 0, end: 0.5), isWorried ? 7 : 9, isWorried ? 2 : 6,
                           .stroke(.ink(ink), ArtStroke(width: 1.8, cap: .round)), y: -1)
                ])
                return mouth
            }
            .replacing(brow("left")) { $0.turned(isWorried ? -14 : -4) }
            .replacing(brow("right")) { $0.turned(isWorried ? 14 : 4) }
        guard hasClosedEyes else { return quiet }
        return ["left", "right"].reduce(quiet) { figure, side in
            figure.replacing(eye(side)) { open in
                var eye = open
                eye.content = .group([
                    .shape("lid", .ellipseArc(start: 0, end: 0.5), 8, 6,
                           .stroke(.ink(.ink), ArtStroke(width: 2, cap: .round)), y: -1)
                ])
                eye.scale = nil
                return eye
            }
        }
    }

    private static func held(_ cast: SwampCast, mood: SwampBabyMood, isHugging: Bool, pose: HeroPose) -> ArtNode {
        var baby = SwampBabyArt.baby(cast, mood: mood, body: .inArms, pose: pose)
        let scale = isHugging ? 0.6 : 0.56
        baby.scale = ArtScale(x: scale, y: scale)
        baby.rotation = ArtRotation(degrees: isHugging ? -52 : -68)
        baby.offset = ArtVector(x: isHugging ? -13 : -15, y: isHugging ? 2 : 7)
        return baby
    }

    // MARK: Arms

    private static func upperArms(_ cast: SwampCast) -> [ArtNode] {
        let shoulder = cast.style.shoulderOffset + 1
        let sleeve = cast.style.sleeve(cast.skin)
        return [
            .shape("upperArm.left", .capsule, cast.style.armWidth, 26, sleeve, x: -shoulder, y: 9, rotation: .degrees(8)),
            .shape("upperArm.right", .capsule, cast.style.armWidth, 26, sleeve, x: shoulder, y: 9, rotation: .degrees(-8))
        ]
    }

    /// Under the baby, from its head to its seat.
    private static func underArm(_ cast: SwampCast) -> [ArtNode] {
        let width = cast.style.armWidth
        return [
            .shape("forearm.left", .capsule, 40, width, cast.style.sleeve(cast.skin), x: -9, y: 24, rotation: .degrees(4)),
            .shape("wrist.left", .capsule, 6, width + 1, .solid(cast.style.cuff), x: 9, y: 25),
            .shape("palm.left", .circle, 10, 10, .solid(.skin(cast.skin, .base)), x: 15, y: 25)
        ]
    }

    /// Round the baby.
    private static func overArm(_ cast: SwampCast) -> [ArtNode] {
        let width = cast.style.armWidth
        return [
            .shape("forearm.right", .capsule, 22, width, cast.style.sleeve(cast.skin), x: 19, y: 18, rotation: .degrees(-24)),
            .shape("wrist.right", .capsule, 6, width + 1, .solid(cast.style.cuff), x: 10, y: 21, rotation: .degrees(-24)),
            .shape("palm.right", .circle, 10, 10, .solid(.skin(cast.skin, .base)), x: 5, y: 22)
        ]
    }

    /// Up to the bottle.
    private static func feedingArm(_ cast: SwampCast) -> [ArtNode] {
        let width = cast.style.armWidth
        return [
            .shape("forearm.right", .capsule, 20, width, cast.style.sleeve(cast.skin), x: 20, y: 12, rotation: .degrees(38)),
            .shape("wrist.right", .capsule, 6, width + 1, .solid(cast.style.cuff), x: 13, y: 6, rotation: .degrees(38)),
            .shape("palm.right", .circle, 10, 10, .solid(.skin(cast.skin, .base)), x: 9, y: 3)
        ]
    }

    /// Its teat at the baby's mouth; tipped, its other end rises.
    private static func bottle(pour: Double) -> ArtNode {
        let angle = 68 - 18 * min(1, max(0, pour))
        return .group("bottle", [
            .shape("glass", .roundedRectangle(cornerRadius: 4), 11, 20, .solid(.ink(.highlight, 0.95)), y: -18),
            .shape("milk", .roundedRectangle(cornerRadius: 3), 8, 11, .solid(.clothes(.baby, .base)), y: -15),
            .shape("collar", .roundedRectangle(cornerRadius: 1.5), 11, 4, .solid(.ink(.teal)), y: -7),
            .shape("teat", .capsule, 5, 7, .solid(.ink(.blush)), y: -3)
        ], x: -8, y: 8, rotation: .degrees(angle))
    }
}

private extension ArtNode {
    func turned(_ degrees: Double) -> ArtNode {
        var node = self
        node.rotation = ArtRotation(degrees: degrees)
        return node
    }
}
