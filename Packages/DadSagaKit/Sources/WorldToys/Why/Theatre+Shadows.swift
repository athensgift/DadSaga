import CoreGraphics

/// The shadows on the wall: how each comes alive, and where it is.
extension Theatre {
    func live(_ index: Int, _ music: Double, _ seconds: Double, _ next: inout Scene) {
        var piece = next.pieces[index], figure = piece.figure
        let hasLanded = !bodies[index].isAir || bodies[index].fall < 0 && piece.lift < 4
        let isSet = !piece.isHeld && isLit(index) && piece.light > 0.5 && hasLanded
        let before = figure.life
        let pace = isSet ? seconds / 1.25 : -seconds / (bodies[index].left == nil ? 0.3 : 0.6)
        figure.life = (figure.life + pace).held(0, 1)
        figure.age = figure.life >= 1 ? figure.age + seconds : max(0, figure.age - seconds * 20)
        figure.ownTime = isCalm ? 0 : figure.age
        figure.time = next.airTime
        figure.faceTime = next.time
        figure.beat = next.beat
        figure.music = music
        if before < 0.45, figure.life >= 0.45 {
            tap(.soft(0.8))
            onlooker.cheer(index, 5)
        }
        if let trick = bodies[index].trick { goOn(trick, of: index, seconds / (piece.prop == .teddy ? 0.8 : 1.15), &figure) }
        let hasCompany = next.pieces.contains {
            $0.prop != piece.prop && $0.figure.life > 0.6 && abs($0.shadow.x - piece.shadow.x) < 62 * piece.size
        }
        let host = bodies[index].host
        bodies[index].load.step(to: bodies.contains { $0.host == index } ? 1 : 0, 1.2, 1, seconds)
        bodies[index].free.step(to: host == nil ? 1 : 0, 1.6, 1, seconds)
        bodies[index].seated.step(to: host == Prop.stick.rawValue ? 1 : 0, 1.6, 1, seconds)
        bodies[index].bloom.step(to: hasCompany && figure.life >= 1 ? 1 : 0, 0.45, 1, seconds)
        figure.load = bodies[index].load.value.held(0, 1)
        figure.free = bodies[index].free.value.held(0, 1)
        figure.seated = bodies[index].seated.value.held(0, 1)
        figure.bloom = bodies[index].bloom.value.held(0, 1)
        piece.figure = figure
        next.pieces[index] = piece
        sing(index, piece)
    }

    private func goOn(_ trick: Double, of index: Int, _ part: Double, _ figure: inout Figure) {
        let now = trick + part
        figure.trick = min(1, now)
        bodies[index].trick = now < 1 ? now : bodies[index].again ? 0 : nil
        if now >= 1 {
            bodies[index].again = false
            figure.trick = 0
        }
    }

    /// By itself: the elephant's notes, and now and then a leaf.
    private func sing(_ index: Int, _ piece: Piece) {
        guard !isCalm, piece.figure.life >= 1 else { return }
        if piece.prop == .box, Ink.trunk(piece.figure) > 0.9, Int(piece.figure.beat / .pi) != bodies[index].called {
            bodies[index].called = Int(piece.figure.beat / .pi)
            shed(.note, from: index)
            tap(.soft(0.2))
        } else if piece.prop == .stick, Int(piece.figure.age / 2.3) != bodies[index].called {
            bodies[index].called = Int(piece.figure.age / 2.3)
            shed(.leaf, from: index)
        }
    }

    // MARK: Where each is

    func cast(_ index: Int, _ seconds: Double, _ next: inout Scene) {
        var piece = next.pieces[index], body = bodies[index]
        var goal = alone(piece, body)
        if let left = body.left {
            goal = PieceBody.Cast(place: left.place, size: left.size * mix(0.7, 1, ease(piece.figure.life, 0, 0.8)), tilt: 0)
            if piece.light < 0.01, piece.figure.life <= 0 { body.left = nil }
        }
        if let host = body.host { goal = aboard(next.pieces[host], piece.prop) }
        body.change = min(1, body.change + seconds / (piece.isHeld ? 0.22 : 0.7))
        let part = ease(body.change, 0, 1), hop = piece.isHeld ? 0 : sin(part * .pi) * 34
        piece.group = body.host.map { next.pieces[$0].group } ?? index
        piece.shadow = mix(body.from.place, goal.place, part).moved(0, -hop)
        piece.size = mix(body.from.size, goal.size, part)
        piece.tilt = mix(body.from.tilt, goal.tilt, part)
        // He feels it grow and shrink in his hand.
        if piece.isHeld, piece.light > 0.3, abs(piece.size - body.lastSize) > 0.16 {
            body.lastSize = piece.size
            tap(.soft(0.25 + 0.15 * piece.size))
        }
        bodies[index] = body
        next.pieces[index] = piece
    }

    private func alone(_ piece: Piece, _ body: PieceBody) -> PieceBody.Cast {
        let own = room.shadow(piece.prop, piece.place, lift: piece.lift), alive = ease(piece.figure.life, 0, 0.8)
        // The toy's own shadow stays on the wall too, wherever he holds it.
        let half = (Room.half(piece.prop) + (piece.prop == .box ? 20 : 8) + abs(piece.turn)) * own.size
        let high = [Prop.bucket: 80.0, .teddy: 98, .stick: 20, .box: 46, .ball: 48][piece.prop, default: 60] * own.size
        let held = CGPoint(x: own.foot.x.held(half + 6, room.width - half - 6), y: max(own.foot.y, room.top + high + 8))
        return PieceBody.Cast(
            place: CGPoint(x: mix(held.x, body.spot.value, alive), y: held.y), size: mix(own.size, body.fit.value, alive),
            tilt: piece.turn
        )
    }

    private func aboard(_ carrier: Piece, _ rider: Prop) -> PieceBody.Cast {
        let seat = seat(on: carrier.prop, rider, carrier.figure), turn = carrier.tilt * .pi / 180
        let across = seat.place.x * carrier.size, down = seat.place.y * carrier.size
        let place = CGPoint(
            x: carrier.shadow.x + across * cos(turn) - down * sin(turn),
            y: carrier.shadow.y + across * sin(turn) + down * cos(turn)
        )
        return PieceBody.Cast(place: place, size: carrier.size * seat.size, tilt: carrier.tilt + seat.tilt)
    }

    /// Where a rider's foot goes on its host, in the host's own units, and how large it is beside it.
    private func seat(on host: Prop, _ rider: Prop, _ figure: Figure) -> PieceBody.Cast {
        switch host {
        case .box:
            let down = -73 - 1.6 * abs(sin(figure.beat)) - 7 * figure.leap
            return PieceBody.Cast(place: CGPoint(x: 13, y: down), size: 0.6, tilt: 1.8 * sin(figure.beat))
        case .bucket:
            let down = -29 - 2.5 * sin(figure.time * 1.7 + 1.1) * figure.free
            return PieceBody.Cast(
                place: CGPoint(x: rider == .teddy ? -20 : -6, y: down), size: rider == .teddy ? 0.72 : 0.68,
                tilt: 4.5 * sin(figure.time * 1.7)
            )
        case .ball:
            let place = CGPoint(x: 6 * sin(figure.time * 0.6), y: -Ink.hover(figure) - (rider == .bucket ? 0 : 6))
            return PieceBody.Cast(place: place, size: rider == .bucket ? 0.52 : 0.46, tilt: 2.6 * sin(figure.time * 0.9))
        case .stick, .teddy:
            return PieceBody.Cast(place: CGPoint(x: 37, y: -55), size: 0.5, tilt: 1.6 * sin(figure.time * 1.1))
        }
    }

    // MARK: Room on the wall

    private struct Stand {
        let index: Int
        var foot: Double
        var size: Double
        let most: Double
        let sides: (left: Double, right: Double)
    }

    /// Side by side in the order of their toys, none over another or over the edge, and smaller when they are more.
    func spread(_ seconds: Double, _ next: Scene) {
        let gap = 5.0, edge = 8.0
        let toys = bodies.indices.filter {
            isLit($0) && !isHeld($0) && bodies[$0].host == nil && next.pieces[$0].light > 0.3
        }
        var all = toys.map { index in
            let piece = next.pieces[index], own = room.shadow(piece.prop, bodies[index].goal, lift: 0)
            let most = (Room.wall - 12 - room.top * 0.6) / height(piece.prop, piece.figure.load)
            return Stand(index: index, foot: own.foot.x, size: min(own.size, most, 2.75), most: most, sides: sides(index))
        }
        all.sort { $0.foot < $1.foot }
        let wide = all.reduce(0) { $0 + ($1.sides.left + $1.sides.right) * $1.size }
        let space = room.width - 2 * edge - gap * Double(all.count - 1)
        if wide > space {
            // The small ones give up less than the large.
            let same = space / all.reduce(0) { $0 + $1.sides.left + $1.sides.right }
            let isLow = all.contains { same > $0.most }
            for place in all.indices { all[place].size = mix(all[place].size * space / wide, same, isLow ? 0 : 0.65) }
        }
        var low = edge
        for place in all.indices {
            all[place].foot = max(all[place].foot, low + all[place].sides.left * all[place].size)
            low = all[place].foot + all[place].sides.right * all[place].size + gap
        }
        var high = room.width - edge
        for place in all.indices.reversed() {
            all[place].foot = min(all[place].foot, high - all[place].sides.right * all[place].size)
            high = all[place].foot - all[place].sides.left * all[place].size - gap
        }
        for one in all {
            if next.pieces[one.index].figure.life < 0.02 {
                bodies[one.index].spot = Spring(one.foot)
                bodies[one.index].fit = Spring(one.size)
            }
            bodies[one.index].spot.step(to: one.foot, 0.9, 1, seconds)
            bodies[one.index].fit.step(to: one.size, 0.9, 1, seconds)
        }
    }

    /// How far a creature goes to each side of its foot, with whom it carries.
    private func sides(_ index: Int) -> (left: Double, right: Double) {
        guard let prop = Prop(rawValue: index) else { return (0, 0) }
        var sides = switch prop {
        case .teddy: (left: 44.0, right: 44.0)
        case .bucket: (left: 78.0, right: 78.0)
        case .stick: (left: 66.0, right: 66.0)
        case .box: (left: 72.0, right: 62.0)
        case .ball: (left: 58.0, right: 58.0)
        }
        for rider in bodies.indices where bodies[rider].host == index {
            guard let who = Prop(rawValue: rider) else { continue }
            let seat = seat(on: prop, who, Figure()), its = self.sides(rider)
            sides.left = max(sides.left, its.left * seat.size - seat.place.x)
            sides.right = max(sides.right, its.right * seat.size + seat.place.x)
        }
        return sides
    }

    /// The whole height of a creature, its highest leap and its bird included.
    private func height(_ prop: Prop, _ load: Double) -> Double {
        switch prop {
        case .teddy: 134
        case .bucket: 146
        case .stick: 166
        case .box: mix(124, 152, load)
        case .ball: mix(210, 222, load)
        }
    }
}
