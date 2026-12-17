import CoreGraphics

/// A place in the light for each toy, and who meets whom there.
extension Theatre {
    /// As many shadows as the wall tells apart. Two that have met are one.
    static let most = 3

    var shadowsAlone: Int { hosts(among: bodies.indices.filter(isLit)).count { $0.value == nil } }

    func isLit(_ index: Int) -> Bool { bodies[index].goal.y < Room.rug }

    func isHeld(_ index: Int) -> Bool {
        if let finger, case let .toy(held, _) = finger.holding { held == index } else { false }
    }

    func note(_ index: Int) {
        touches += 1
        bodies[index].touched = touches
    }

    /// Under 1, one of the two toys hides the other.
    func closeness(_ one: Prop, _ place: CGPoint, _ other: Prop, _ spot: CGPoint) -> Double {
        let front = place.y > spot.y ? one : other
        return max(abs(place.x - spot.x) / (Room.half(one) + Room.half(other) + 2), abs(place.y - spot.y) / Room.tall(front))
    }

    /// The nearest place in the light where it hides nobody.
    func free(_ prop: Prop, near wish: CGPoint) -> CGPoint? {
        let others = Prop.allCases.filter { $0 != prop && isLit($0.rawValue) }.map { ($0, bodies[$0.rawValue].goal) }
        func isFree(_ spot: CGPoint) -> Bool { others.allSatisfy { closeness(prop, spot, $0.0, $0.1) >= 1 } }
        let wish = room.clamped(prop, wish)
        if isFree(wish) { return wish }
        let low = room.farthest(prop), across = room.nearest(prop) - low, steps = max(1, Int(across / 4))
        var best: CGPoint?
        for column in 0...steps {
            for row in 0...30 {
                let spot = CGPoint(
                    x: low + across * Double(column) / Double(steps), y: mix(Room.back, Room.front, Double(row) / 30)
                )
                if far(spot, wish) < best.map({ far($0, wish) }) ?? .infinity, isFree(spot) { best = spot }
            }
        }
        return best
    }

    /// Finds the place of one that comes into the light; who has been there longest makes room.
    func find(_ index: Int) {
        guard let prop = Prop(rawValue: index) else { return }
        let wish = bodies[index].goal
        var place = free(prop, near: wish)
        while place == nil, let oldest = bodies.indices.filter({ $0 != index && isLit($0) }).min(by: isOlder) {
            send(oldest)
            place = free(prop, near: wish)
        }
        bodies[index].goal = place ?? wish
        while shadowsAlone > Self.most { clear(for: index) }
    }

    private func isOlder(_ one: Int, _ other: Int) -> Bool { bodies[one].touched < bodies[other].touched }

    /// The shadow nobody has touched for longest leaves the wall, one by itself before one that carries another.
    func clear(for index: Int) {
        let pairs = hosts(among: bodies.indices.filter(isLit))
        let alone = pairs.filter { $0.value == nil && $0.key != index }.map(\.key)
        let free = alone.filter { host in !pairs.values.contains(host) }
        if let oldest = (free.isEmpty ? alone : free).min(by: isOlder) { send(oldest) }
    }

    /// Back to the rug with a small hop, its shadow a toy's again as it fades.
    private func send(_ index: Int) {
        bodies[index].left = PieceBody.Cast(scene.pieces[index])
        bodies[index].goal = room.homes(scene.pieces[index].prop)
        bodies[index].isAir = true
        bodies[index].fall = 330
        bodies[index].give.speed += 5
    }

    // MARK: Two that meet

    private static let hosts: [Prop: [Prop]] = [
        .bucket: [.ball], .box: [.bucket, .ball], .teddy: [.box, .bucket, .ball, .stick]
    ]

    func canMeet(_ one: Int, _ other: Int) -> Bool {
        guard let one = Prop(rawValue: one), let other = Prop(rawValue: other) else { return false }
        return Self.hosts[one]?.contains(other) == true || Self.hosts[other]?.contains(one) == true
    }

    /// Whom each of these toys rides, if it stands beside one that carries it.
    private func hosts(among toys: [Int]) -> [Int: Int?] {
        var pairs: [Int: Int?] = [:], taken: Set<Int> = []
        for index in toys { pairs[index] = .some(nil) }
        for prop in [Prop.bucket, .box, .teddy] where toys.contains(prop.rawValue) {
            let index = prop.rawValue
            var best: (index: Int, near: Double)?
            for host in Self.hosts[prop] ?? [] where toys.contains(host.rawValue) && !taken.contains(host.rawValue) {
                let near = closeness(prop, bodies[index].goal, host, bodies[host.rawValue].goal)
                let reach = bodies[index].host == host.rawValue ? 1.4 : 1.22
                if near < reach, near < best?.near ?? 9 { best = (host.rawValue, near) }
            }
            if let best {
                taken.insert(best.index)
                pairs[index] = .some(best.index)
            }
        }
        return pairs
    }

    func meet(_ next: Scene) {
        let living = bodies.indices.filter { next.pieces[$0].figure.life > 0.55 && isLit($0) && !isHeld($0) }
        let pairs = hosts(among: living)
        for index in bodies.indices {
            let host = pairs[index] ?? nil
            guard host != bodies[index].host else { continue }
            bodies[index].host = host
            bodies[index].from = PieceBody.Cast(next.pieces[index])
            bodies[index].change = 0
            if host != nil {
                tap(.medium(0.7))
                onlooker.cheer(index, 6)
            }
        }
    }
}
