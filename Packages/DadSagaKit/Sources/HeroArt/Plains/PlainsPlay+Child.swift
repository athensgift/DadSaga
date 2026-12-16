import DesignSystem

/// What the child does with its body at each step.
extension PlainsPlay {
    var childPose: PlainsChildArt.Pose {
        var pose = PlainsChildArt.Pose()
        pose.side = moment.heading < 0 ? -1 : 1
        pose.look = lookAtHim
        switch moment.act {
        case .grass: break
        case .walking(_, let moves):
            pose.stance = stance(moves: isTogether && moves)
            guard isTogether else { break }
            pose.look = ArtVector(x: moment.heading, y: -0.2)
            pose.lean = lean
            hold(&pose)
        case .sitting(let sit): self.sit(sit, &pose)
        case .onceRound(let part, let middle):
            pose.stance = stance(moves: true)
            let next = PlainsLawn.onceRound(middle, from: moment.child, progress: min(1, part + 0.02))
            let before = PlainsLawn.onceRound(middle, from: moment.child, progress: max(0, part - 0.02))
            pose.side = next.x < before.x ? -1 : 1
            pose.look = ArtVector(x: pose.side * 0.8, y: 0)
            pose.isLaughing = true
        case .drum(let part):
            let height = drumHeight(part)
            pose.left = ArtVector(x: -25, y: -5 - height)
            pose.right = ArtVector(x: 25, y: -5 - height)
            pose.look = ArtVector(x: 0, y: 0.5)
            pose.isLaughing = true
        case .lookingBack:
            pose.stance = stance(moves: false)
            // Over its shoulder, down at the lines.
            pose.look = ArtVector(x: -pose.side, y: 0.75)
            hold(&pose)
        case .stick(let part): giveStick(part, &pose)
        case .ant:
            if let ant { pose.look = look(at: ant.point) }
        case .shadow: chase(&pose)
        case .goingOff(let part):
            pose.look = ArtVector(x: moment.heading, y: -0.1)
            pose.stance = stance(moves: part < 1)
            if moment.way == .blanket { leanOut(min(1, max(0, part)), &pose) }
        case .holdingOutHand: holdOut(&pose)
        case .lift, .bench: break
        }
        return pose
    }

    /// Its hand round his finger, under its shoulder. On all fours and on the blanket it needs its hands.
    func hold(_ pose: inout PlainsChildArt.Pose) {
        guard moment.way == .twoFeet, moment.hand != nil else { return }
        if side < 0 { pose.left = heldOut(pose.stance) } else { pose.right = heldOut(pose.stance) }
    }

    /// Where a hand it holds out is, from the ground under it.
    func heldOut(_ stance: PlainsChildArt.Stance) -> ArtVector {
        ArtVector(x: side * 33, y: PlainsChildArt.shoulder(cast, stance) + 10)
    }

    func sit(_ sit: PlainsStage.Sit, _ pose: inout PlainsChildArt.Pose) {
        switch sit {
        case .looking: break
        case .patting:
            pose.right = ArtVector(x: 30, y: -5 - 5 * max(0, beat))
        case .toes:
            pose.left = ArtVector(x: -20, y: -9)
            pose.right = ArtVector(x: 20, y: -9)
        }
    }

    /// Three beats: its palms come down together.
    func drumHeight(_ part: Double) -> Double {
        let beat = GameMotion.cycle(min(0.999, max(0, part)) * 3)
        return 4 * beat * (1 - beat) * 17
    }

    func leanOut(_ part: Double, _ pose: inout PlainsChildArt.Pose) {
        let side = pose.side
        pose.lean = 13 * side * part
        let near = ArtVector(x: side * (12 + 18 * part), y: -12 + 10 * part)
        let far = ArtVector(x: side * (-8 + 15 * part), y: -12 + 10 * part)
        pose.left = side < 0 ? near : far
        pose.right = side < 0 ? far : near
        pose.look = ArtVector(x: side, y: 0.6)
    }

    func holdOut(_ pose: inout PlainsChildArt.Pose) {
        pose.stance = moment.way == .twoFeet ? .standing(stride: nil) : .sitting
        if side < 0 { pose.left = heldOut(pose.stance) } else { pose.right = heldOut(pose.stance) }
        pose.look = moment.hand == nil ? ArtVector(x: side * 0.25, y: 0.1) : lookAtHim
    }

    /// With its palm after the shadow, as far as its arm goes.
    func chase(_ pose: inout PlainsChildArt.Pose) {
        guard let shadow else { return }
        let across = (shadow.point.x + 8 - childPoint.x) / (childScale * PlainsChildArt.scale(cast))
        let reach = min(32, max(22, abs(across)))
        let hand = ArtVector(x: across < 0 ? -reach : reach, y: -3 - 8 * max(0, beat))
        if across < 0 { pose.left = hand } else { pose.right = hand }
        pose.look = look(at: shadow.point)
        pose.lean = across < 0 ? -5 : 5
        pose.isLaughing = true
    }
}
