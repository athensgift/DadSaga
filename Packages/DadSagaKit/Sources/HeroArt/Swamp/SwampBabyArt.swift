import DesignSystem

/// The baby of the Swamp's night (ADR-0133 §4): the head, hair and look `ChildFigureArt` draws, with a face for each
/// mood, on a body that lies down. Its centre is the centre of the head; the feet are below it.
enum SwampBabyArt {
    enum Body: CaseIterable { case inArms, onBack, onMat }

    /// Every part of the sitting baby that is taken or reworked here.
    static let reliedOnHead = ["head", "hair", "face"]
    static let reliedOnFace = ["eye.left", "eye.right", "blush.left", "blush.right", "mouth"]

    private static let sides: [(name: String, side: Double)] = [("left", -1), ("right", 1)]
    private static let suit = ArtPaint.gradient(.clothes(.baby, .base), .clothes(.baby, .shade))
    private static let sleeve = ArtPaint.solid(.clothes(.baby, .shade))
    /// `ChildFigureArt.Proportions(.baby).headRadius`, which places the eyes.
    private static let radius = ChildFigureArt.Proportions(.baby).headRadius

    static func baby(_ cast: SwampCast, mood: SwampBabyMood, body: Body, pose: HeroPose = .rest) -> ArtNode {
        let limbs = switch body {
        case .inArms: held(cast.childSkin)
        case .onBack: onBack(cast.childSkin)
        case .onMat: onMat(cast.childSkin, pose: pose)
        }
        return .group("baby", limbs + head(cast, mood: mood, body: body, pose: pose))
    }

    // MARK: Head

    /// Ears, face and hair from the child's own drawing, moved so the head's centre is at zero.
    private static func head(_ cast: SwampCast, mood: SwampBabyMood, body: Body, pose: HeroPose) -> [ArtNode] {
        var features = cast.childFeatures
        // Nothing on the head at night, and no glasses in the cot.
        features.accessory = .off
        if body == .onBack { features.glasses = nil }
        let figure = ChildFigureArt.figure(
            stage: .baby, gender: cast.childGender, skin: cast.childSkin, traits: .smile, features: features,
            pose: pose, isCheering: false
        )
        let child = figure.children.first { $0.part == "child" }?.children ?? []
        return child.filter { reliedOnHead.contains($0.part) }.map { part in
            part.placed(part.part).withMood(mood, radius: radius)
        }
    }

    // MARK: Bodies

    /// Curled up in his arms: one arm in front, the other behind.
    private static func held(_ skin: AvatarSkin) -> [ArtNode] {
        legs(spread: 12) + [
            torso,
            .shape("arm", .capsule, 9, 18, sleeve, x: -9, y: 24, rotation: .degrees(50)),
            .shape("hand", .circle, 9, 9, .solid(.skin(skin, .base)), x: -1, y: 18)
        ]
    }

    /// On its back, seen from above: arms up beside the head, legs apart.
    private static func onBack(_ skin: AvatarSkin) -> [ArtNode] {
        legs(spread: 14) + [torso] + arms(skin, lift: 0)
    }

    /// On its back on the mat: the suit open from the waist down, bare legs kicking. The nappy is drawn over it.
    private static func onMat(_ skin: AvatarSkin, pose: HeroPose) -> [ArtNode] {
        sides.flatMap { name, side -> [ArtNode] in
            let kick = side * 24 + pose.sway * 2
            return [
                .group("leg.\(name)", [
                    .shape("thigh", .capsule, 12, 27, .solid(.skin(skin, .base)), y: 11),
                    .shape("foot", .ellipse, 11, 13, .solid(.skin(skin, .shade)), y: 25)
                ], x: side * 9, y: 38, rotation: .degrees(-kick))
            ]
        } + [torso] + arms(skin, lift: pose.sway)
    }

    private static var torso: ArtNode {
        .group("torso", [
            .shape("body", .roundedRectangle(cornerRadius: 15), 34, 36, suit),
            ArtNode(part: "star", content: .symbol("star.fill", pointSize: 10, color: .ink(.highlight, 0.85)))
        ], y: 25)
    }

    private static func legs(spread: Double) -> [ArtNode] {
        sides.flatMap { name, side -> [ArtNode] in
            [
                .shape("leg.\(name)", .capsule, 13, 24, suit, x: side * 8, y: 43, rotation: .degrees(-side * spread)),
                .shape("foot.\(name)", .circle, 11, 11, sleeve, x: side * 11, y: 54)
            ]
        }
    }

    private static func arms(_ skin: AvatarSkin, lift: Double) -> [ArtNode] {
        sides.flatMap { name, side -> [ArtNode] in
            [
                .shape("arm.\(name)", .capsule, 9, 20, sleeve, x: side * 23, y: 10, rotation: .degrees(side * 35)),
                .shape("hand.\(name)", .circle, 9, 9, .solid(.skin(skin, .base)), x: side * 28, y: 1 + side * lift * 0.4)
            ]
        }
    }
}

// MARK: - Faces

private extension ArtNode {
    /// The face with its eyes and mouth for `mood`. Glasses stay where the child's own drawing puts them.
    func withMood(_ mood: SwampBabyMood, radius: Double) -> ArtNode {
        guard part == "face" else { return self }
        var node = self
        for side in [-1.0, 1] {
            let name = side < 0 ? "left" : "right"
            node = node.replacing(["eye.\(name)"]) { SwampFace.eye($0, mood: mood, side: side) }
            node = node.replacing(["blush.\(name)"]) { blush in
                var blush = blush
                if mood.worriesDad {
                    blush.content = .shape(.ellipse, size: ArtSize(width: 9, height: 7), paint: .solid(.ink(.blush, 0.9)))
                }
                return blush
            }
        }
        node = node.replacing(["mouth"]) { _ in SwampFace.mouth(mood) }
        guard case .group(let parts) = node.content else { return node }
        node.content = .group(parts + SwampFace.tears(mood, radius: radius))
        return node
    }
}

/// Eyes, mouth and tears, in the baby's head's units.
private enum SwampFace {
    private static let line = ArtPaint.solid(.ink(.ink))

    static func eye(_ open: ArtNode, mood: SwampBabyMood, side: Double) -> ArtNode {
        var eye = open
        switch mood {
        case .crying:
            // Squeezed shut: > on the left, < on the right.
            eye.scale = nil
            eye.content = .group([
                .shape("top", .capsule, 8, 2.4, line, y: -1.7, rotation: .degrees(side * -24)),
                .shape("bottom", .capsule, 8, 2.4, line, y: 1.7, rotation: .degrees(side * 24)),
                brow(side: side, y: -9)
            ])
        case .sobbing:
            eye.scale = nil
            eye.content = .group(open.children + [brow(side: side, y: -8)])
        case .sniffling:
            break
        case .awake:
            // Wide open; a blink still closes them.
            eye.scale = ArtScale(x: 1.3, y: 1.3 * (open.scale?.y ?? 1))
        case .drowsy:
            eye.scale = nil
            eye.content = .group([
                .shape("eye", .ellipse, 6, 7, line, clip: .rect(x: 0, y: 4, width: 6, height: 3)),
                .shape("lid", .capsule, 7, 1.4, line)
            ])
        case .asleep:
            eye.scale = nil
            eye.content = .group([
                .shape("lid", .ellipseArc(start: 0, end: 0.5), 8, 6, .stroke(.ink(.ink), ArtStroke(width: 2, cap: .round)),
                       y: -2)
            ])
        }
        return eye
    }

    private static func brow(side: Double, y: Double) -> ArtNode {
        .shape("brow", .capsule, 7, 1.8, .solid(.ink(.ink, 0.55)), y: y, rotation: .degrees(side * 18))
    }

    static func mouth(_ mood: SwampBabyMood) -> ArtNode {
        switch mood {
        case .crying:
            .group("mouth", [
                .shape("open", .ellipseArc(start: 0.5, end: 1), 15, 20, .solid(.ink(.ink, 0.9)), y: 5),
                .shape("tongue", .ellipseArc(start: 0.5, end: 1), 8, 6, .solid(.ink(.blush)), y: 5)
            ], y: 12)
        case .sobbing:
            .group("mouth", [
                .shape("open", .ellipseArc(start: 0.5, end: 1), 10, 11, .solid(.ink(.ink, 0.9)), y: 3)
            ], y: 11)
        case .sniffling:
            .group("mouth", [
                .shape("line", .ellipseArc(start: 0.5, end: 1), 8, 5, .stroke(.ink(.ink), ArtStroke(width: 1.8, cap: .round)))
            ], y: 12)
        case .awake:
            .group("mouth", [.shape("round", .ellipse, 5, 5, .solid(.ink(.ink, 0.85)))], y: 11)
        case .drowsy:
            .group("mouth", [
                .shape("line", .ellipseArc(start: 0, end: 0.5), 7, 3, .stroke(.ink(.ink), ArtStroke(width: 1.6, cap: .round)))
            ], y: 9)
        case .asleep:
            .group("mouth", [.shape("round", .ellipse, 4, 3, .solid(.ink(.ink, 0.6)))], y: 10)
        }
    }

    static func tears(_ mood: SwampBabyMood, radius: Double) -> [ArtNode] {
        let shown: [Double] = switch mood {
        case .crying: [-1, 1]
        case .sobbing: [1]
        default: []
        }
        return shown.map { side in
            .shape(side < 0 ? "tear.left" : "tear.right", .ellipse, 4, 6, .solid(.ink(.teal, 0.85)),
                   x: side * radius * 0.76, y: 4)
        }
    }
}
