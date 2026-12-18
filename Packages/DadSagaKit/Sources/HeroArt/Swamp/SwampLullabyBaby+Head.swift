import DesignSystem

/// Its head is a ball with a face on it: what is further round it is narrower, and then out of sight.
extension SwampLullabyBaby {
    /// Where something of the face is on the ball: how far across, and how much of its width is seen.
    struct Place {
        let x, width: Double
        var shown: Double { min(1, max(0, width - 0.3) * 5) }
    }

    static let radius = ChildFigureArt.Proportions(.baby).headRadius

    private var skin: ArtPaint { .solid(.skin(cast.childSkin, .base)) }
    private var shade: ArtPaint { .solid(.skin(cast.childSkin, .shade)) }
    private var hairColor: ArtColor { .hair(cast.childFeatures.hairColor?.tone ?? cast.childSkin.naturalHair.tones.hair) }
    private var hairPaint: ArtPaint { .solid(hairColor) }

    /// `degrees` from the middle of the face, and at the height `y` as wide as the ball is there, so that nothing stands
    /// past its edge.
    func place(_ degrees: Double, _ y: Double = 0) -> Place {
        Place(
            x: (Self.radius * Self.radius - y * y).squareRoot() * Turn.sine(degrees + yaw),
            width: max(0, Turn.cosine(degrees + yaw))
        )
    }

    var head: ArtNode {
        let nose = place(0), ears = [-1.0, 1].map(ear)
        let bridge = ArtNode.shape("nose", .ellipse, 4.5 * max(0.3, nose.width), 3.4, shade, x: nose.x * 0.98, y: 6,
                                   opacity: 0.55 * nose.shown)
        let sides = [-1.0, 1].enumerated().flatMap { index, side in
            (ears[index].isInFront ? [ears[index].node] : []) + [blush(side), eye(side)]
        }
        return .group(
            "head", ears.filter { !$0.isInFront }.map(\.node) + skull + sides + [bridge, mouth, glasses].compactMap { $0 },
            rotation: .degrees(scene.yawn * -7 + scene.alert * 3)
        )
    }

    /// The hair it has on home: a baby has no other.
    private var hair: ChildFeatures.Hair {
        let hair = cast.childFeatures.hair ?? .standard(.baby, cast.childGender)
        return ChildFeatures.Hair.ofABaby.contains(hair) ? hair : .short
    }

    private var skull: [ArtNode] {
        let side = Turn.sine(yaw)
        guard hair != .little else {
            // One curl, on top as it faces us and further back as it lies.
            let turn = -24 * side, out = Self.radius - 1
            return [
                .shape("skull", .circle, Self.radius * 2, Self.radius * 2, skin),
                .shape("curl", .ellipseArc(start: 0.1, end: 0.8), 8, 8, curlPaint, x: out * Turn.sine(turn),
                       y: -out * Turn.cosine(turn), rotation: .degrees(turn + scene.lag * 3))
            ]
        }
        return capped(side)
    }

    private var curlPaint: ArtPaint { .stroke(hairColor, ArtStroke(width: 2.5, cap: .round)) }

    /// Its hair is a soft cap, over the top as it faces us and round the back as it lies: the face is a smaller ball
    /// that touches the chin, so the line between them is always round.
    private func capped(_ side: Double) -> [ArtNode] {
        let thick = 4 + side, toward = ArtVector(x: side, y: 1 - 0.55 * side)
        let long = (toward.x * toward.x + toward.y * toward.y).squareRoot()
        let way = ArtVector(x: toward.x / long, y: toward.y / long)
        let outer = Self.radius + 0.7, face = Self.radius - thick
        return (hair == .short ? tufts(outer, side) : []) + [
            .shape("hair", .circle, outer * 2, outer * 2, hairPaint, x: -way.x * 1.4, y: -way.y * 1.4),
            .shape("nose.edge", .ellipse, 8, 6, skin, x: place(0).x * 0.98, y: 5),
            // Its jaw is bare too, down to the neck.
            .shape("jaw", .circle, face * 2, face * 2, skin, x: thick * 0.1, y: thick),
            .shape("skull", .circle, face * 2, face * 2, skin, x: way.x * thick, y: way.y * thick)
        ] + (hair == .curly ? curls(away: way) : [])
    }

    private func tufts(_ outer: Double, _ side: Double) -> [ArtNode] {
        [-1.0, 0, 1].map { place in
            let turn = place * 17 - 24 * side
            return .shape("tuft.\(place)", .capsule, 5, 11, hairPaint, x: outer * Turn.sine(turn),
                          y: -outer * Turn.cosine(turn), rotation: .degrees(turn + place * 12 + scene.lag * 3))
        }
    }

    /// Round the middle of the hair, which is away from the face.
    private func curls(away way: ArtVector) -> [ArtNode] {
        (-3...3).map { index in
            let turn = Turn.turned(ArtVector(x: -way.x, y: -way.y), Double(index) * 23)
            return .shape("curl.\(index)", .circle, Self.radius * 0.6, Self.radius * 0.6, hairPaint,
                          x: turn.x * Self.radius * 0.88, y: turn.y * Self.radius * 0.88)
        }
    }

    /// In his arms and awake: they come off as it gets sleepy, and it is never laid down with them.
    private var glasses: ArtNode? {
        let worn = (1 - Turn.ease(scene.sleep, 0.25, 0.45)) * (1 - Turn.ease(scene.carried, 0, 0.08))
        guard let glasses = cast.childFeatures.glasses, !scene.isInCot, worn > 0 else { return nil }
        let (rim, high): (ArtShape, Double) = switch glasses {
        case .round: (.circle, 12.5)
        case .square: (.roundedRectangle(cornerRadius: 2.5), 11)
        }
        let eyes = [-1.0, 1].map { place($0 * 25 + scene.gaze * 4) }
        return .group("glasses", zip(["near", "far"], eyes).map { name, eye in
            .shape("rim.\(name)", rim, 12.5, high, .stroke(.ink(.ink), ArtStroke(width: 1.6)), x: eye.x, y: 0.5,
                   scale: ArtScale(x: max(0.2, eye.width), y: 1), opacity: eye.shown)
        } + [bridge(eyes)]).seen(worn)
    }

    private func bridge(_ eyes: [Place]) -> ArtNode {
        let from = eyes[0].x + 6.25 * eyes[0].width, end = eyes[1].x - 6.25 * eyes[1].width
        return .shape("bridge", .rectangle, max(0, end - from), 1.6, .solid(.ink(.ink)), x: (from + end) / 2, y: 0.5)
    }

    private static func name(_ side: Double) -> String { side < 0 ? "near" : "far" }

    private func ear(_ side: Double) -> (node: ArtNode, isInFront: Bool) {
        let ear = place(side * 90)
        return (.shape("ear.\(Self.name(side))", .ellipse, 7, 9, shade, x: ear.x, y: 2), ear.width > 0.02)
    }

    private func blush(_ side: Double) -> ArtNode {
        let blush = place(side * 44, 9)
        return .shape("blush.\(Self.name(side))", .ellipse, 9 * blush.width, 6.5, .solid(.ink(.blush, 0.55)),
                      x: blush.x * 0.92, y: 9, opacity: blush.shown)
    }

    private var mouth: ArtNode {
        let mouth = place(0, 12.5), open = scene.yawn
        return .group("mouth", [
            .shape("line", .ellipseArc(start: 0, end: 0.5), 8, 2 + 5 * scene.smile,
                   .stroke(.ink(.ink), ArtStroke(width: 1.7, cap: .round)), y: -1.2 * scene.smile,
                   opacity: 1 - min(1, open * 4)),
            .shape("open", .ellipse, 4 + 5 * open, 2 + 10 * open, .solid(.ink(.ink, 0.88)), opacity: min(1, open * 4)),
            .shape("tongue", .ellipse, 5 * open, 4 * open, .solid(.ink(.blush)), y: 3 * open, opacity: min(1, open * 2))
        ], x: mouth.x * 0.9, y: 12.5 + open * 1.5, scale: ArtScale(x: max(0.3, mouth.width), y: 1))
    }

    private func eye(_ side: Double) -> ArtNode {
        let place = place(side * 25 + scene.gaze * 4)
        let open = min(1.15, max(0, scene.eyes)), high = 10.5, wide = 8.5
        let shut = 1 - min(1, open), cut = high * shut
        let size = max(1, open)
        return .group("eye.\(Self.name(side))", [
            .shape("ball", .ellipse, wide, high, .solid(.ink(.ink)),
                   clip: .rect(x: 0, y: cut, width: wide, height: high - cut)),
            .shape("glint", .circle, 3, 3, .solid(.ink(.highlight)), x: 1.3 + scene.gaze, y: -2 + cut * 0.4,
                   opacity: min(1, max(0, (open - 0.35) * 4))),
            .shape("spark", .circle, 1.5, 1.5, .solid(.ink(.highlight, 0.8)), x: -1.5 + scene.gaze, y: 2.4,
                   opacity: min(1, max(0, (open - 0.2) * 4))),
            // The lid comes down, and at the end is all there is.
            .shape("lid", .ellipseArc(start: 0, end: 0.5), wide + 1.6, 1.2 + 4.8 * shut * shut,
                   .stroke(.ink(.ink), ArtStroke(width: 1.9, cap: .round)),
                   y: -high / 2 + cut * (1 - 0.3 * shut * shut), opacity: min(1, max(0, (1.02 - open) * 5))),
            .shape("brow", .capsule, 7, 1.5, hairPaint, y: -9 - scene.alert * 2.5 + (1 - min(1, open)) * 1.5,
                   rotation: .degrees(side * (5 - scene.alert * 8)),
                   opacity: min(1, max(0, place.width - 0.5) * 4) * min(1, max(0, open * 2)))
        ], x: place.x, y: 0.5, scale: ArtScale(x: max(0.2, place.width) * size, y: size)).seen(place.shown)
    }
}

extension ArtNode {
    /// A group's leaves, all seen only in `part`: opacity is theirs alone.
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
