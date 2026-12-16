import DesignSystem

/// The dad of the worlds' games (ADR-0136 §1): his own drawing with a quiet face. What his arms do is each game's.
enum GameDadArt {
    /// Every part of his face that is replaced here.
    static let reliedOn = [mouth, brow("left"), brow("right"), eye("left"), eye("right")]
    private static let mouth = ["body", "head", "beard", "mouth"]
    private static func brow(_ side: String) -> [String] { ["body", "head", "brow.\(side)"] }
    private static func eye(_ side: String) -> [String] { ["body", "head", "eye.\(side)"] }

    /// Standing in `pose`, with a small closed mouth instead of his everyday wide smile, which would read as laughing
    /// at whoever he is looking after.
    static func quiet(
        _ dad: GameDad, isWorried: Bool = false, hasClosedEyes: Bool = false, pose: HeroPose
    ) -> ArtNode {
        let figure = HeroFigureArt.figure(
            style: dad.style, skin: dad.skin, features: dad.features, equipment: dad.equipment, pose: pose,
            isCheering: false
        )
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

    /// The same, with nothing in his hands: whatever he carries every day would be in the way.
    static func withFreeHands(_ dad: GameDad, pose: HeroPose) -> ArtNode {
        ["arm.left", "arm.right"].reduce(quiet(dad, pose: pose)) { figure, arm in
            figure.replacing(["body", arm, "hand"]) { hand in
                var hand = hand
                hand.content = .group(hand.children.filter { $0.part != "held" })
                return hand
            }
        }
    }
}

private extension ArtNode {
    func turned(_ degrees: Double) -> ArtNode {
        var node = self
        node.rotation = ArtRotation(degrees: degrees)
        return node
    }
}
