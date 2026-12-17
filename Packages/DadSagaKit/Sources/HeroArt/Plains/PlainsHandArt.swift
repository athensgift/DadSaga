import DesignSystem

/// The dad's hand as he sees it himself: his own skin, cuff and sleeve, from the bottom of the picture (ADR-0140 §2). At
/// zero is the tip of its first finger, the one next to the child, and the fingers point up.
/// Pinched, it is what he holds.
enum PlainsHandArt {
    enum Shape: Equatable, CaseIterable {
        /// Open, the palm on the grass or beside the child.
        case open
        /// One finger for the child to hold.
        case finger
        /// Its palm up, for what the child gives him.
        case palm
        /// Between his finger and his thumb: a bottle top, or a blade of grass.
        case pinch
    }

    /// Where the sleeve ends: under the screen, not only under the picture, also when his hand is small, at the back of the
    /// lawn. Below the picture the lawn goes on behind the words, and an end would be seen there.
    static let sleeveEnd = 3600.0

    /// `isLeft`: the child is on its right, so its first finger is the rightmost. `hasArm`: with his sleeve; its shadow
    /// is the hand's alone.
    static func hand(
        _ dad: GameDad, _ shape: Shape, isLeft: Bool = false, degrees: Double = 0,
        hasArm: Bool = true, holding thing: ArtNode? = nil
    ) -> ArtNode {
        let base = ArtPaint.solid(.skin(dad.skin, .base)), shade = ArtPaint.solid(.skin(dad.skin, .shade))
        let width = dad.style.armWidth * 2.5
        let fingers = fingers(shape)
        let palm: [ArtNode] = [
            .shape("wrist", .roundedRectangle(cornerRadius: 10), 24, 40, base, x: 16.5, y: 70),
            .shape("palm", .roundedRectangle(cornerRadius: 14), 40, 36, base, x: 16.5, y: 49)
        ]
        var inside: [ArtNode] = fingers.dropFirst().dropLast().enumerated().map { index, finger in
            // The line between two fingers that are closed.
            .limb("crease.\(index)", from: ArtVector(x: finger.from.x - 5.3, y: finger.from.y + 4),
                  to: ArtVector(x: finger.from.x - 5.3, y: finger.from.y - 4), width: 1.2, shade)
        }
        if shape == .palm {
            inside = [
                .shape("hollow", .ellipse, 24, 18, .solid(.skin(dad.skin, .shade)), x: 17, y: 50, opacity: 0.55)
            ]
        }
        let thumb = fingers[fingers.count - 1]
        let skin: [ArtNode] = palm + fingers.dropLast().enumerated().map { index, finger in
            .limb("finger.\(index)", from: finger.from, to: finger.tip, width: finger.width, base)
        }
        let arm: [ArtNode] = hasArm ? [
            .limb("sleeve", from: ArtVector(x: 16.5, y: 92), to: ArtVector(x: 16.5, y: sleeveEnd), width: width,
                  dad.style.sleeve(dad.skin)),
            .shape("cuff", .roundedRectangle(cornerRadius: 6), width + 4, 14, .solid(dad.style.cuff), x: 16.5, y: 86)
        ] : []
        let held = thing.map { [$0.placed($0.part, x: -6, y: 17)] } ?? []
        let parts: [ArtNode] = arm + [
            .group("skin", skin, effects: [.outline(width: 1.1, color: .skin(dad.skin, .shade))]),
            .group("lines", inside)
        ] + held + [
            .group("thumb", [
                .limb("thumb", from: thumb.from, to: thumb.tip, width: thumb.width, base)
            ], effects: [.outline(width: 1.1, color: .skin(dad.skin, .shade))]),
            // Where the thumb grows out of the hand.
            .shape("ball", .ellipse, 15, 18, base, x: 6.5, y: 55)
        ]
        // Pinched, what he holds is at zero, between his finger and his thumb.
        let grip = shape == .pinch ? ArtVector(x: 6, y: -17) : .zero
        return .group("hand", [.group("grip", parts, x: grip.x, y: grip.y)],
                      rotation: .degrees(degrees), scale: ArtScale(x: isLeft ? -1 : 1, y: 1))
    }

    private struct Finger {
        let from, tip: ArtVector
        let width: Double

        init(_ fromX: Double, _ fromY: Double, _ toX: Double, _ toY: Double, _ width: Double) {
            from = ArtVector(x: fromX, y: fromY)
            tip = ArtVector(x: toX, y: toY)
            self.width = width
        }
    }

    /// Four fingers, the first one first, then the thumb.
    private static func fingers(_ shape: Shape) -> [Finger] {
        switch shape {
        case .open, .palm:
            [
                Finger(2, 34, -2, 5, 10.5), Finger(12.5, 32, 13, -1, 10.5), Finger(23, 34, 26.5, 3, 10.5),
                Finger(32, 39, 40, 14, 9), Finger(3, 56, -14, 36, 11)
            ]
        case .finger:
            [
                Finger(2, 34, 0, 5, 10.5), Finger(12.5, 34, 12.5, 27, 10.5), Finger(23, 36, 23, 30, 10.5),
                Finger(32, 40, 32, 35, 9), Finger(3, 56, 10, 42, 11)
            ]
        case .pinch:
            [
                Finger(3, 36, -2, 14, 10.5), Finger(12.5, 34, 11, 22, 10.5), Finger(23, 36, 23, 28, 10.5),
                Finger(32, 40, 32, 34, 9), Finger(3, 56, -9, 24, 10.5)
            ]
        }
    }
}

/// His own knee as he sees it, with his pocket. The mouth of the pocket is at zero.
enum PlainsPocketArt {
    /// `thing`: what is in it, its top out.
    static func lap(_ dad: GameDad, holding thing: ArtNode?) -> ArtNode {
        let trousers = ArtPaint.solid(dad.style.trousers)
        let isStick = thing?.part == "stick"
        var thing = thing
        if isStick { thing?.rotation = .degrees(-74) }
        thing?.offset = ArtVector(x: 0, y: isStick ? -8 : -3)
        let sewn = ArtShape.unevenRoundedRectangle(topLeading: 3, bottomLeading: 13, bottomTrailing: 13, topTrailing: 3)
        return .group("lap", [
            .shape("knee", .roundedRectangle(cornerRadius: 40), 96, 300, trousers, x: 12, y: 122, rotation: .degrees(8)),
            .shape("kneeEdge", .roundedRectangle(cornerRadius: 40), 96, 300,
                   .strokeBorder(.ink(.ink, 0.2), ArtStroke(width: 1.5)), x: 12, y: 122, rotation: .degrees(8)),
            .shape("mouth", .ellipse, 44, 10, .solid(.ink(.ink, 0.55)))
        ] + [thing].compactMap { $0 } + [
            .shape("pocket", sewn, 46, 44, trousers, y: 23),
            .shape("shade", sewn, 46, 44, .solid(.ink(.ink, 0.12)), y: 23),
            .shape("stitches", sewn, 39, 37,
                   .stroke(.ink(.highlight, 0.6), ArtStroke(width: 1.3, dash: [3.5, 2.5])), y: 23)
        ])
    }
}
