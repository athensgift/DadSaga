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

    /// Standing, with the baby in his arms, or beside the cot when `baby` is `nil`.
    static func dad(
        _ cast: SwampCast, baby mood: SwampBabyMood?, isHugging: Bool = false, pose: HeroPose = .rest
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
            parts += [held(cast, mood: mood, isHugging: isHugging, pose: pose)] + forearms(cast)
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

    /// One under the baby from head to seat, the other round it.
    private static func forearms(_ cast: SwampCast) -> [ArtNode] {
        let width = cast.style.armWidth
        let sleeve = cast.style.sleeve(cast.skin)
        let hand = ArtPaint.solid(.skin(cast.skin, .base))
        return [
            .shape("forearm.left", .capsule, 40, width, sleeve, x: -9, y: 24, rotation: .degrees(4)),
            .shape("wrist.left", .capsule, 6, width + 1, .solid(cast.style.cuff), x: 9, y: 25),
            .shape("palm.left", .circle, 10, 10, hand, x: 15, y: 25),
            .shape("forearm.right", .capsule, 22, width, sleeve, x: 19, y: 18, rotation: .degrees(-24)),
            .shape("wrist.right", .capsule, 6, width + 1, .solid(cast.style.cuff), x: 10, y: 21, rotation: .degrees(-24)),
            .shape("palm.right", .circle, 10, 10, hand, x: 5, y: 22)
        ]
    }
}

private extension ArtNode {
    func turned(_ degrees: Double) -> ArtNode {
        var node = self
        node.rotation = ArtRotation(degrees: degrees)
        return node
    }
}
