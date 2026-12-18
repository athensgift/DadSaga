import CoreGraphics

/// What flies on the wall: the birds of his hands, and the leaves, drops and notes that the shadows shed.
extension Theatre {
    // MARK: His hands on the wall

    func hatch(at point: CGPoint) {
        hasFlown = true
        tap(.light(0.5))
        scene.birds.append(Bird(place: wing(point)))
        perches.append(nil)
        flapped = Int(scene.time * 2)
    }

    /// Over his finger, where he sees it, and on the wall wherever he touches.
    private func wing(_ point: CGPoint) -> CGPoint {
        let down = point.y < 330 ? point.y - 34 : 296 + (point.y - 330) * 0.15
        return CGPoint(x: point.x.held(92, room.width - 92), y: max(room.top + 52, down))
    }

    /// Off his hand it sits in the tree, if one grows, or flies away over the wall's top.
    func freeBird() {
        guard !perches.isEmpty else { return }
        let left = Self.twigs.indices.filter { spot in !perches.contains(spot) }
        if scene.pieces[Prop.stick.rawValue].figure.life > 0.6, let spot = left.first { perches[perches.count - 1] = spot }
        tap(.soft(0.4))
        onlooker.seeBirdGo()
    }

    private static let twigs = [CGPoint(x: 4, y: -147), CGPoint(x: -29, y: -135), CGPoint(x: 37, y: -134)]

    func fly(_ seconds: Double, _ next: inout Scene) {
        let isOnWall = if let finger, case .bird = finger.holding { true } else { false }
        let tree = next.pieces[Prop.stick.rawValue]
        for index in next.birds.indices {
            var bird = next.birds[index]
            let atHand = isOnWall && index == next.birds.count - 1 ? finger?.point : nil
            if tree.figure.life < 0.5 || tree.light < 0.5 { perches[index] = nil }
            let before = bird.place
            let (size, perched) = go(&bird, atHand, perches[index], tree, seconds)
            let speed = CGVector(dx: (bird.place.x - before.x) / seconds, dy: (bird.place.y - before.y) / seconds)
            if atHand != nil || perches[index] != nil { bird.speed = CGVector(dx: speed.dx * 0.4, dy: speed.dy * 0.4) }
            // A hand at rest on the wall is still with Reduce Motion.
            let pace = mix(isCalm ? 0 : 1.5, 3.1, min(1, hypot(speed.dx, speed.dy) / 420))
            bird.size += (size - bird.size) * share(atHand != nil ? 13 : 5, seconds)
            bird.perched += (perched - bird.perched) * share(9, seconds)
            bird.bend = (bird.bend + pace * seconds).truncatingRemainder(dividingBy: 1)
            bird.flap = sin(bird.bend * 2 * .pi)
            bird.turn += ((speed.dx * 0.03).held(-20, 20) * (1 - bird.perched) - bird.turn) * share(8, seconds)
            if atHand != nil, bird.flap > 0.9, Int(next.time * 2.5) != flapped {
                flapped = Int(next.time * 2.5)
                tap(.soft(0.28))
            }
            next.birds[index] = bird
        }
        for index in next.birds.indices.reversed() where !(isOnWall && index == next.birds.count - 1) {
            let place = next.birds[index].place
            if place.y < room.top - 90 || place.x > room.width + 90 {
                next.birds.remove(at: index)
                perches.remove(at: index)
            }
        }
    }

    /// One step of a bird's way, and how large and how much at rest it is there.
    private func go(
        _ bird: inout Bird, _ hand: CGPoint?, _ perch: Int?, _ tree: Piece, _ seconds: Double
    ) -> (size: Double, perched: Double) {
        if let hand {
            bird.place = mix(bird.place, wing(hand), share(26, seconds))
            return (1.12, 0)
        }
        if let perch {
            let twig = Self.twigs[perch], goal = tree.shadow.moved(twig.x * tree.size, twig.y * tree.size)
            let left = far(bird.place, goal), perched = 1 - ease(left, 4, 46)
            bird.place = mix(bird.place, goal, share(left > 60 ? 3.2 : 5.5, seconds))
            return (mix(0.7, 0.62 * tree.size, perched), perched)
        }
        // Away over the top, quicker and quicker.
        bird.speed.dx += (170 - bird.speed.dx) * share(1.6, seconds)
        bird.speed.dy += (-230 - bird.speed.dy) * share(1.4, seconds)
        bird.place = bird.place.moved(bird.speed.dx * seconds, bird.speed.dy * seconds)
        return (0.75, 0)
    }

    // MARK: Leaves, drops and notes

    func shed(_ kind: Mark.Kind, from index: Int) {
        let piece = scene.pieces[index], size = piece.size
        func any(_ low: Double, _ high: Double) -> Double { low + (high - low) * chance() }
        let mark: Mark = switch kind {
        case .leaf: Mark(
            kind: kind, place: piece.shadow.moved(any(-36, 36) * size, any(-100, -70) * size),
            speed: CGVector(dx: any(-14, 14), dy: 16), size: size * any(0.8, 1.1), seconds: any(2.6, 3.6)
        )
        case .drop: Mark(
            kind: kind, place: piece.shadow.moved(any(-60, 60) * size, -10 * size),
            speed: CGVector(dx: any(-70, 70), dy: any(-330, -190)), size: size * any(0.7, 1.2), seconds: 1.1
        )
        case .note: Mark(
            kind: kind, place: piece.shadow.moved(Ink.trunkEnd.x * size, (Ink.trunkEnd.y - 8) * size),
            speed: CGVector(dx: any(-30, 26), dy: any(-66, -44)), size: size * any(0.62, 0.95), seconds: any(1.7, 2.3)
        )
        }
        fresh.append(mark)
    }

    func drift(_ seconds: Double, _ next: inout Scene) {
        next.marks.append(contentsOf: fresh)
        fresh = []
        for index in next.marks.indices {
            var mark = next.marks[index]
            mark.age += seconds
            switch mark.kind {
            case .leaf:
                let across = mark.speed.dx + 46 * sin(mark.age * 3.4 + mark.speed.dx)
                mark.place = mark.place.moved(across * seconds, (24 + 14 * cos(mark.age * 6.8)) * mark.size * 0.8 * seconds)
            case .drop:
                mark.speed.dy += 620 * seconds
                mark.place = mark.place.moved(mark.speed.dx * seconds, mark.speed.dy * seconds)
            case .note:
                mark.place = mark.place.moved((mark.speed.dx + 26 * sin(mark.age * 4)) * seconds, mark.speed.dy * seconds)
            }
            mark.place.x = mark.place.x.held(14, room.width - 14)
            next.marks[index] = mark
        }
        next.marks.removeAll { $0.age >= $0.seconds || $0.place.y > Room.wall + 20 }
        if next.marks.count > 26 { next.marks.removeFirst(next.marks.count - 26) }
    }
}
