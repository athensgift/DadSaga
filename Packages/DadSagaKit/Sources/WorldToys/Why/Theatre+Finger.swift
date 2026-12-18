import CoreGraphics

/// What his finger finds, and what comes of it as it lets go.
extension Theatre {
    /// What lies under his finger answers at once.
    func take(at point: CGPoint) -> Holding {
        let toys = scene.pieces.indices.filter {
            let piece = scene.pieces[$0], middle = CGPoint(x: piece.place.x, y: piece.place.y - piece.lift - 32)
            return abs(point.x - middle.x) < 44 && abs(point.y - middle.y) < 48
        }
        if let index = toys.min(by: { away(point, $0) < away(point, $1) }) { return pick(index, at: point) }
        if far(point, room.owl) < 40 {
            wink = 0
            tap(.soft(0.5))
            return .friend
        }
        let face = CGPoint(x: room.seat.x, y: room.seat.y - 60)
        if abs(point.x - face.x) < 42, abs(point.y - face.y) < 58 {
            onlooker.wave()
            tap(.light(0.5))
            return .friend
        }
        if let index = shadow(at: point) {
            doTrick(index)
            return .shadow
        }
        hatch(at: point)
        return .bird
    }

    private func pick(_ index: Int, at point: CGPoint) -> Holding {
        let place = scene.pieces[index].place
        tap(.light(0.6))
        note(index)
        if bodies[index].left != nil {
            bodies[index].left = nil
            bodies[index].from = PieceBody.Cast(scene.pieces[index])
            bodies[index].change = 0
        }
        bodies[index].origin = bodies[index].goal
        bodies[index].give.speed += 5
        bodies[index].isAir = false
        bodies[index].fall = 0
        bodies[index].hold = Spring(scene.pieces[index].lift)
        return .toy(index, grip: CGPoint(x: place.x - point.x, y: place.y - point.y))
    }

    private func away(_ point: CGPoint, _ index: Int) -> Double {
        far(point, CGPoint(x: scene.pieces[index].place.x, y: scene.pieces[index].place.y - 32))
    }

    /// The living shadow under a point of the wall; who rides is in front.
    private func shadow(at point: CGPoint) -> Int? {
        let frontFirst: [Prop] = [.teddy, .box, .bucket, .ball, .stick]
        return frontFirst.map(\.rawValue).first { index in
            let piece = scene.pieces[index]
            guard piece.figure.life > 0.5, piece.light > 0.5 else { return false }
            let across = (point.x - piece.shadow.x) / piece.size, above = (piece.shadow.y - point.y) / piece.size
            return switch piece.prop {
            case .teddy: abs(across) < 26 && (0...90).contains(above)
            case .box: abs(across) < 52 && (0...90).contains(above)
            case .bucket: abs(across) < 52 && (0...112).contains(above)
            case .stick: abs(across) < 48 && (0...132).contains(above)
            case .ball: abs(across) < 44 && (0...220).contains(above)
            }
        }
    }

    private func doTrick(_ index: Int) {
        tap(.medium(0.55))
        note(index)
        bodies[index].give.speed += 6
        if bodies[index].trick == nil { bodies[index].trick = 0 } else { bodies[index].again = true }
        onlooker.seeTrick(index)
        switch scene.pieces[index].prop {
        case .stick: for _ in 0..<5 { shed(.leaf, from: index) }
        case .bucket: for _ in 0..<7 { shed(.drop, from: index) }
        case .box: for _ in 0..<3 { shed(.note, from: index) }
        case .teddy, .ball: break
        }
    }

    // MARK: Letting go

    func letGo(_ finger: Finger) {
        switch finger.holding {
        case let .toy(index, grip):
            if finger.hasMoved || finger.held >= 0.35 {
                // Where his finger is, which a quick throw leaves the toy behind.
                drop(index, at: finger.point.moved(grip.x, grip.y))
            } else if scene.pieces[index].place.y > Room.rug {
                leap(index)
            } else {
                bodies[index].isAir = true
                if scene.pieces[index].figure.life > 0.4 { doTrick(index) }
            }
        case .bird: freeBird()
        case .friend, .shadow: break
        }
    }

    /// The system took the touch away. The toy goes back where he took it from; a bird just flies away.
    func cancel(_ finger: Finger) {
        guard case let .toy(index, _) = finger.holding else { return }
        let prop = scene.pieces[index].prop, home = room.homes(prop)
        bodies[index].isAir = true
        bodies[index].fall = 0
        let origin = bodies[index].origin
        bodies[index].goal = home
        guard origin.y < Room.rug else { return }
        bodies[index].goal = free(prop, near: origin) ?? home
        if shadowsAlone > Self.most { bodies[index].goal = home }
    }

    private func drop(_ index: Int, at place: CGPoint) {
        let piece = scene.pieces[index], prop = piece.prop
        bodies[index].isAir = true
        bodies[index].fall = 0
        guard place.y <= Room.rug - 14 else { return bodies[index].goal = room.homes(prop) }
        // Let go over a friend, on the floor or on the wall, it goes beside it.
        let friends = bodies.indices.filter { $0 != index && isLit($0) && canMeet(index, $0) }
        let friend = friends.filter {
            let other = scene.pieces[$0]
            return closeness(prop, place, other.prop, bodies[$0].goal) < 1
                || other.figure.life > 0.5 && abs(other.shadow.x - piece.shadow.x) < 26 * (other.size + piece.size) * 0.8
        }.min { far(bodies[$0].goal, place) < far(bodies[$1].goal, place) }
        bodies[index].goal = room.clamped(prop, friend.map { bodies[$0].goal } ?? place)
        find(index)
    }

    /// A tap on the rug sends it into the light, where there is most room.
    private func leap(_ index: Int) {
        let prop = scene.pieces[index].prop
        bodies[index].goal = room.homes(prop)
        if shadowsAlone >= Self.most { clear(for: index) }
        let spots = [(0.0, 0.0), (1, 0), (0.5, 1), (0, 1), (1, 1), (0.5, 0), (0, 0.5), (1, 0.5), (0.5, 0.5)].map { spot in
            CGPoint(x: mix(room.farthest(prop), room.nearest(prop), spot.0), y: mix(Room.back, Room.front, spot.1))
        }
        func space(_ spot: CGPoint) -> Double {
            bodies.indices.filter { $0 != index && isLit($0) }
                .map { closeness(prop, spot, scene.pieces[$0].prop, bodies[$0].goal) }.min() ?? 9
        }
        // The first that is far enough from everybody: alone, it is seen best.
        bodies[index].goal = spots.first { space($0) > 1.5 } ?? spots.max { space($0) < space($1) } ?? spots[0]
        find(index)
        bodies[index].isAir = true
        bodies[index].fall = 640
        bodies[index].give.speed += 6
        tap(.medium(0.6))
    }
}
