import CoreGraphics
import DesignSystem

/// What the child's body does for each act on the porch. Its face stays cheeky: it is never upset.
struct NoLandChildActs {
    let cast: NoLandCast
    let time: Double?

    private typealias Pose = NoLandChildArt.Pose
    private var size: ChildFigureArt.Proportions { ChildFigureArt.Proportions(cast.childStage) }
    private func wave(_ seconds: Double) -> Double { time.map { GameMotion.wave($0 / seconds) } ?? 0 }

    /// A point of the canvas, from the ground under the child in its own units.
    private func fromIt(_ point: CGPoint) -> ArtVector {
        let scale = NoLandPorch.figures * NoLandChildArt.scale(cast)
        return ArtVector(x: (point.x - 195) / scale, y: (point.y - NoLandPorch.edge - 3) / scale)
    }

    func pose(_ act: NoLandDressing.Child, boots: Int) -> NoLandChildArt.Pose {
        switch act {
        case .waiting:
            // At the rain, and then up at him.
            return Pose(look: ArtVector(x: 0.5 * wave(5), y: wave(5) > 0 ? -0.7 : 0.1))
        case .refusing(let refusal, let much, let from): return refusing(refusal, much, from: from)
        case .looking:
            let way = wave(1.8)
            return Pose(look: ArtVector(x: abs(way) < 0.3 ? 0 : way, y: abs(way) < 0.3 ? -0.9 : 0.1))
        case .choosing(let answer, let hand, let part): return choosing(answer, hand, part)
        case .holdingOutFoot:
            return Pose(look: ArtVector(x: boots == 0 ? -0.3 : 0.3, y: 0.9), heldOut: min(1, boots), lean: wave(1.2) * 1.5)
        case .refusingHats(let refusals, let part): return refusingHats(refusals, part)
        case .wantingBucket:
            return Pose(right: fromIt(CGPoint(x: 262, y: 212 + wave(0.9) * 3)), look: ArtVector(x: 1, y: 0.5))
        case .keepingFeet: return Pose(look: ArtVector(x: 0, y: -0.8), eyes: .peeking, feetBack: 1)
        case .leaving(let part):
            return Pose(
                stance: .standing,
                // It stands lower and lower, and its hand stays with his.
                right: fromIt(CGPoint(x: NoLandPorch.together.x, y: NoLandPorch.together.y - NoLandPorch.down * part)),
                look: ArtVector(x: 0.3, y: 0.4),
                isLaughing: part > 0.5
            )
        case .wrapped: return Pose(stance: .wrapped, look: ArtVector(x: 0.6 * wave(6), y: 0), isLaughing: true)
        }
    }

    // MARK: The five noes

    private func refusing(_ refusal: NoLandDressing.Refusal, _ share: Double, from: CGPoint?) -> NoLandChildArt.Pose {
        let much = min(1, max(0, share))
        guard much > 0.05 else { return Pose() }
        let isOnRight = (from?.x ?? 240) >= 195
        let side = isOnRight ? 1.0 : -1
        let rest = ArtVector(x: 12, y: -4)
        func towards(_ end: ArtVector) -> ArtVector {
            ArtVector(x: rest.x + (end.x - rest.x) * much, y: rest.y + (end.y - rest.y) * much)
        }
        switch refusal {
        case .palm:
            let flat = towards(ArtVector(x: 29, y: -31)), mirrored = ArtVector(x: -flat.x, y: flat.y)
            return Pose(
                left: side < 0 ? mirrored : nil, right: side > 0 ? flat : nil, palm: much, palmSide: side,
                look: ArtVector(x: side * 0.5, y: -0.2)
            )
        case .head:
            let shake = time == nil ? 0.7 : wave(0.55)
            return Pose(
                eyes: much < 0.9 || wave(2.4) < 0.55 ? .shut : .peeking, headTurn: shake * 15 * much,
                hairLag: -wave(0.55) * 7 * much
            )
        case .noodle:
            return Pose(look: ArtVector(x: 0.2, y: -0.4 * much), headTurn: 17 * much, noodle: much, lean: 7 * much)
        case .elsewhere:
            // It peeks back while the piece is still some way off.
            return Pose(
                left: ArtVector(x: -12 + 19 * much, y: -14 * much - 4), right: ArtVector(x: 12 - 19 * much, y: -11 * much - 4),
                look: ArtVector(x: -side * 0.8 * much, y: -much), eyes: .open, headTurn: -side * 7 * much
            )
        case .coatStand:
            return Pose(left: fromIt(CGPoint(x: 195 - 58 * much, y: 222 - 46 * much)), look: ArtVector(x: -0.9 * much, y: -0.2))
        }
    }

    /// One after the other, and then "no hat" gets its own: two hands pat its own head.
    private func refusingHats(_ refusals: [NoLandDressing.Refusal], _ part: Double) -> NoLandChildArt.Pose {
        func swell(_ start: Double, _ end: Double) -> Double {
            let way = (part - start) / (end - start)
            return min(1, max(0, 5 * way)) * min(1, max(0, 5 * (1 - way)))
        }
        if part < 0.36, let first = refusals.first { return refusing(first, swell(0, 0.36), from: NoLandPorch.hand(.left)) }
        if part < 0.72, let second = refusals.last { return refusing(second, swell(0.36, 0.72), from: NoLandPorch.hand(.right)) }
        let pat = wave(0.35) * 2
        let height = -1 - size.torso.height - 4 - size.headRadius * 1.35
        return Pose(
            left: ArtVector(x: -size.headRadius * 0.93, y: height + pat),
            right: ArtVector(x: size.headRadius * 0.93, y: height - pat),
            look: ArtVector(x: 0, y: -0.5)
        )
    }

    // MARK: Its choice

    private func choosing(_ answer: NoLandDressing.Answer, _ hand: NoLandDressing.Hand, _ part: Double) -> NoLandChildArt.Pose {
        let side = hand == .left ? -1.0 : 1
        func reaching(_ side: Double, _ much: Double) -> NoLandChildArt.Pose {
            let end = fromIt(CGPoint(x: 195 + side * (34 + 34 * much), y: 214 - 24 * much))
            return Pose(
                left: side < 0 ? end : nil, right: side > 0 ? end : nil, look: ArtVector(x: side * 0.9, y: 0.1),
                isLaughing: much > 0.9, lean: side * 5 * much
            )
        }
        switch answer {
        case .reach, .onHand: return reaching(side, min(1, part * 1.6))
        // The other one first.
        case .swap: return part < 0.45 ? reaching(-side, min(1, part * 3)) : reaching(side, min(1, (part - 0.45) * 3))
        case .oneOfEach:
            let much = min(1, part * 1.6)
            return Pose(
                left: reaching(-1, much).left, right: reaching(1, much).right, look: ArtVector(x: 0, y: -0.8),
                isLaughing: much > 0.9
            )
        }
    }
}
