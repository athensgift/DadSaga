import CoreGraphics

/// The toys on the floor: in his hand, in the air and on their feet.
extension Theatre {
    func move(_ index: Int, _ seconds: Double, _ next: inout Scene) {
        var body = bodies[index], piece = next.pieces[index]
        let before = piece.place.x
        if let finger, case let .toy(held, grip) = finger.holding, held == index {
            carry(&piece, &body, to: finger.point.moved(grip.x, grip.y), seconds)
        } else {
            walk(&piece, &body, seconds)
        }
        keepFromLight(&piece, &body, before: before)
        let pace = (piece.place.x - body.last.x) / seconds
        body.last = piece.place
        body.turn.step(to: (piece.isHeld ? -pace * 0.045 : 0).held(-26, 26), 1.9, 0.32, seconds)
        body.give.step(to: 0, 3.6, 0.28, seconds)
        piece.turn = body.turn.value
        piece.give = body.give.value.held(-0.28, 0.28)
        piece.figure.hang = body.hang.value.held(0, 1)
        piece.figure.legs = body.turn.value * -1.2
        let light = 1 - ease(piece.place.y, Room.front + 8, Room.rug)
        piece.light += (light - piece.light) * share(body.left == nil ? 30 : 5, seconds)
        bodies[index] = body
        next.pieces[index] = piece
    }

    private func carry(_ piece: inout Piece, _ body: inout PieceBody, to wish: CGPoint, _ seconds: Double) {
        let reach = room.reach(piece.prop, wish.y)
        body.hold.step(to: 15 + max(0, Room.back - wish.y), 9, 1, seconds)
        let goal = CGPoint(x: wish.x.held(reach.lowerBound, reach.upperBound), y: wish.y.held(Room.back, Room.height - 8))
        piece.place = mix(piece.place, goal, share(55, seconds))
        piece.lift = max(0, body.hold.value)
        body.place = PointSpring(piece.place)
        body.goal = piece.place
        piece.isHeld = true
        body.hang.step(to: 1, 3.2, 0.7, seconds)
    }

    private func walk(_ piece: inout Piece, _ body: inout PieceBody, _ seconds: Double) {
        piece.isHeld = false
        // From the rug's light side it first slides clear of the light, and only then goes up.
        let isBlocked = body.goal.y < Room.rug && piece.place.y > Room.rug && piece.place.x > room.nearest(piece.prop) + 6
        let goal = isBlocked ? CGPoint(x: body.goal.x - 20, y: Room.home) : body.goal
        body.place.step(to: goal, isBlocked ? 2.4 : body.isAir ? 1.5 : 2.6, 0.95, seconds)
        piece.place = body.place.point
        if isBlocked {
            piece.lift += (9 - piece.lift) * share(16, seconds)
        } else if body.isAir {
            fall(&piece, &body, seconds)
        }
        body.hang.step(to: 0, 2.6, 0.75, seconds)
    }

    private func fall(_ piece: inout Piece, _ body: inout PieceBody, _ seconds: Double) {
        body.fall -= 1900 * seconds
        piece.lift += body.fall * seconds
        guard piece.lift <= 0 else { return }
        piece.lift = 0
        body.give.speed -= min(9, abs(body.fall) / 70)
        if body.fall < -190 {
            tap(.soft(min(0.9, abs(body.fall) / 700)))
            body.fall *= -0.28
        } else {
            body.fall = 0
            body.isAir = false
        }
    }

    /// Never against the light, on any way.
    private func keepFromLight(_ piece: inout Piece, _ body: inout PieceBody, before: Double) {
        let reach = room.reach(piece.prop, piece.place.y)
        // In the air it may pass in front of the bed.
        let low = body.isAir || piece.isHeld ? 20 : min(reach.lowerBound, before)
        piece.place.x = piece.place.x.held(low, max(reach.upperBound, min(before, room.nearest(piece.prop))))
        // Over the rug, under the light, only as high as its foot: higher up it waits beside it, and slides home as it lands.
        let under = room.under(piece.prop, piece.place.y - piece.lift)
        if piece.place.x > under {
            piece.place.x = under
            body.place.x = Spring(under)
        }
    }
}
