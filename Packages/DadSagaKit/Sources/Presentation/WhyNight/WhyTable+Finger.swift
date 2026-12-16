import CoreGraphics
import Domain
import Foundation
import HeroArt

/// His finger on the toys: it carries a thing to the light, slides one that is there, goes round the handle and knocks with
/// the stick. He never has to hit a spot (ADR-0144 §1).
extension WhyTable {
    private static let quarter = Double.pi / 2
    /// The way along the table, from the bed's end to the owl's.
    private static let along = (near: 236.0, far: 338.0)

    /// His finger is here; the first time, it takes hold of what is under it.
    mutating func touch(at place: CGPoint) {
        errand = nil
        hold(at: place)
    }

    /// His finger has gone, or the system took it. What he holds is let go where it is.
    mutating func touchEnded() {
        guard errand == nil else { return }
        letGo()
    }

    var isTouched: Bool { holding != nil || lastAngle != nil }

    mutating func hold(at place: CGPoint, by grip: WhyErrand.Grip? = nil) {
        if let began { hasTravelled = hasTravelled || place.distance(to: began) > 14 } else { began = place }
        if lastAngle != nil { return turnHandle(to: place) }
        if holding != nil { return carry(to: place) }
        guard !hasMissed else { return }
        guard isHisTurn else { return wobble(at: place) }
        switch grip ?? self.grip(at: place) {
        case .handle: lastAngle = angle(place)
        case .thing(let near):
            holding = near
            stickAt = .nothing
            if near == .stick || !isAtLight(near) { items[near]?.place = .held }
            carry(to: place)
        case nil: hasMissed = true
        }
    }

    /// What a finger at `place` takes: the handle, if the stick isn't nearer or the one he needs now.
    private func grip(at place: CGPoint) -> WhyErrand.Grip? {
        let near = thing(at: place), fromAxle = place.distance(to: axle)
        let isStick = near == .stick && (night.pending == .pushHandle || middle(.stick).distance(to: place) < fromAxle)
        let canTurn = isAtLight(.musicBox) && !isBoxCovered && fromAxle < (night.pending == .turnHandle ? 56 : 34)
        return canTurn && !isStick ? .handle : near.map(WhyErrand.Grip.thing)
    }

    /// He has left the app with something in his hand: it goes back where it was, and is no answer. What a button began goes
    /// on when he is back.
    mutating func putBack() {
        guard errand == nil else { return }
        hasTravelled = false
        letGo()
    }

    mutating func letGo() {
        defer {
            holding = nil
            lastAngle = nil
            hasMissed = false
            began = nil
            hasTravelled = false
        }
        guard let thing = holding, items[thing]?.place == .held else { return }
        items[thing]?.turnGoal = 0
        if hasUsed(thing) { return putStickDown() }
        if isHisTurn, hasTravelled, let goal = items[thing]?.goal, goal.y < WhyRoom.floor - 4, let move = night.stand(thing) {
            return stand(thing, move)
        }
        guard let place = night.rug.firstIndex(of: thing) else {
            items[thing]?.place = .basket
            return send(thing, to: WhyRoom.basket, pace: 2.4)
        }
        // Down on the rug again: he has put it down, and the question waits.
        items[thing]?.place = .rug(place)
        send(thing, to: WhyRoom.rug[place], pace: 2.6)
    }

    private var isHisTurn: Bool {
        switch night.step {
        case .why, .tale: true
        case .explaining, .owl, .pillow: false
        }
    }

    private func hasUsed(_ thing: WhyThing) -> Bool { night.way.contains { $0.thing == thing } }

    private func angle(_ place: CGPoint) -> Double { atan2(place.y - axle.y, place.x - axle.x) }

    private func thing(at place: CGPoint) -> WhyThing? {
        func way(_ thing: WhyThing) -> Double {
            // The stick is thin, and lies in front of everything.
            middle(thing).distance(to: place) - (thing == .stick ? 12 : 0)
        }
        return WhyThing.allCases.filter { items[$0]?.place != .basket && way($0) < 46 }.min { way($0) < way($1) }
    }

    /// Nothing to take now, but nothing he touches is dead.
    private mutating func wobble(at place: CGPoint) {
        hasMissed = true
        guard let near = thing(at: place) else { return }
        if !isResting { items[near]?.turn.speed += 160 }
        touches.append(.soft)
    }

    // MARK: Carrying and sliding

    private mutating func carry(to place: CGPoint) {
        guard let thing = holding else { return }
        guard items[thing]?.place == .held else { return slide(thing, to: place.x) }
        // A little above the thumb, so that he sees it.
        let foot = place.moved(0, thing == .stick ? -34 : -12)
        let y = Double(foot.y).clamped(60, 392)
        // Never over the owl, and on the rug not behind the dad.
        let nearest = thing == .teddy ? WhyRoom.nearestCloth : WhyRoom.nearest
        items[thing]?.goal = CGPoint(x: Double(foot.x).clamped(22, y > WhyRoom.floor + 10 ? 330 : nearest), y: y)
        items[thing]?.pace = 9
        items[thing]?.turnGoal = thing == .stick ? -38 : 0
    }

    /// It stays in the story: it only goes along the table, and what stands with it comes too.
    private mutating func slide(_ thing: WhyThing, to x: Double) {
        guard let item = items[thing] else { return }
        let root = item.partner ?? thing
        let goal = (x - item.offset.x).clamped(nearEnd(for: root), farEnd(for: root))
        items[root]?.goal.x = goal
        items[root]?.pace = 5
    }

    /// How near the bed a thing can stand with what leans on it.
    private func nearEnd(for thing: WhyThing) -> Double {
        switch thing {
        // Off the teddy's head it stands beside it, never in front of it.
        case .bucket where isHatOff: 226
        case .bucket: 258
        case .musicBox: items[.teddy]?.partner == .musicBox ? 292 : 262
        case .teddy where isHatOff: goal(of: .bucket) + Self.besideHat
        case .teddy, .stick: Self.along.near
        }
    }

    private func goal(of thing: WhyThing) -> Double { (items[thing]?.goal.x).map(Double.init) ?? WhyRoom.nearestCloth }

    /// How near the owl.
    private func farEnd(for thing: WhyThing) -> Double {
        switch thing {
        case .teddy: WhyRoom.nearestCloth
        case .bucket where isHatOff: goal(of: .teddy) - Self.besideHat
        case .bucket, .musicBox, .stick: Self.along.far
        }
    }

    // MARK: At the light

    /// He let `thing` go in the light, and this is what it does there.
    mutating func stand(_ thing: WhyThing, _ move: WhyMove) {
        let x = Double(items[thing]?.goal.x ?? 300).clamped(nearEnd(for: thing), farEnd(for: thing))
        var goal = CGPoint(x: x, y: WhyRoom.back)
        switch move {
        case .stand: break
        case .hat: join(thing, to: .teddy, by: CGPoint(x: 0, y: -29), isUpsideDown: true)
        case .cover: join(thing, to: .musicBox, by: CGPoint(x: 0, y: 3), isUpsideDown: true)
        case .lieDown: join(thing, to: .bucket, by: CGPoint(x: -36, y: 0))
        case .holdHandle:
            // Room for it beside the handle.
            if var box = items[.musicBox] {
                box.goal.x = max(box.goal.x, 292)
                items[.musicBox] = box
            }
            join(thing, to: .musicBox, by: CGPoint(x: -62, y: -1))
        case .play, .windUp, .dance: goal = besideTheOthers(x)
        case .knock, .turnFromAfar: goal = CGPoint(x: x.clamped(250, 340), y: WhyRoom.front + 4)
        }
        items[thing]?.place = .light
        items[thing]?.stoodAt = time
        items[thing]?.turnGoal = 0
        if items[thing]?.partner == nil { send(thing, to: goal, pace: 3) } else { items[thing]?.fade = isResting ? 0 : 1 }
        landing = (thing, time + (items[thing]?.partner == nil ? 0.12 : 0.28))
    }

    private mutating func join(_ thing: WhyThing, to partner: WhyThing, by offset: CGPoint, isUpsideDown: Bool = false) {
        items[thing]?.partner = partner
        items[thing]?.offset = offset
        items[thing]?.pace = 3
        items[thing]?.flipGoal = isUpsideDown ? 1 : 0
    }

    /// The music box stands beside what is there, not in front of it.
    private func besideTheOthers(_ x: Double) -> CGPoint {
        let other = isAtLight(.bucket) && items[.bucket]?.partner == nil ? WhyThing.bucket : .teddy
        let there = items[other]?.goal.x ?? 300
        // A teddy that leans on the bucket is on its other side.
        let isTeddyInTheWay = items[.teddy]?.partner == .bucket
        let place: Double = if isTeddyInTheWay || (abs(x - there) < 56 && there < 298) {
            max(x, there + 56)
        } else {
            abs(x - there) < 56 ? there - 46 : x
        }
        return CGPoint(x: place.clamped(262, Self.along.far), y: WhyRoom.front)
    }

    // MARK: The handle

    private mutating func turnHandle(to place: CGPoint) {
        let now = angle(place)
        defer { lastAngle = now }
        // On the axle itself an angle means nothing.
        guard let lastAngle, place.distance(to: axle) > 7 else { return }
        var way = now - lastAngle
        if way > .pi { way -= 2 * .pi } else if way < -.pi { way += 2 * .pi }
        handleGoal += way
        if !isResting { handle.value = handleGoal }
    }

    mutating func playMusic(_ seconds: Double) {
        if isResting {
            handle.rest(at: (handleGoal / Self.quarter).rounded() * Self.quarter)
        } else {
            handle.step(to: handleGoal, pace: 3.2, damping: 0.8, seconds: seconds)
        }
        if abs(handle.value - ticked) > Self.quarter * 0.95 {
            let isForward = handle.value > ticked
            ticked += isForward ? Self.quarter : -Self.quarter
            touches.append(.soft)
            ears.speed += isResting ? 0 : 90
            marks.append(Mark(
                kind: .note, from: axle.moved(30, -20), isRising: isForward, side: marks.count.isMultiple(of: 2) ? 0.7 : -0.6
            ))
            if hasDone(.windUp) { wound = min(WhyPicture.starCount, max(0, wound + (isForward ? 1 : -1))) }
            if lastAngle != nil, night.pending == .turnHandle { night.doWork() }
        }
        // Covered, it goes on by itself, very quietly.
        if isBoxCovered, time - lastSmallNote > 1.1 {
            lastSmallNote = time
            let side = Int(time).isMultiple(of: 2) ? 1.0 : -1
            marks.append(Mark(kind: .smallNote, from: place(of: .musicBox).moved(side * 33, -4), isRising: true, side: side))
        }
        for index in marks.indices { marks[index].age += seconds / (marks[index].kind == .knock ? 0.45 : 2) }
        marks.removeAll { $0.age >= 1 }
        ears.step(to: 0, pace: 3.5, damping: 0.25, seconds: seconds)
        basketTip.step(to: 0, pace: 1.4, damping: 0.5, seconds: seconds)
    }

    // MARK: The stick

    /// What the stick does tonight: as it did, or as it would on the rug.
    private var stickWork: WhyMove.Work? {
        (night.way.first { $0.thing == .stick } ?? night.open?.answer(with: .stick))?.move.work
    }

    /// The end that knocks.
    var tip: CGPoint {
        let turn = (items[.stick]?.turn.value ?? 0) * .pi / 180
        return middle(.stick).moved(-cos(turn) * 27, -sin(turn) * 27)
    }

    /// The first touch of its end is his answer.
    private mutating func use(_ work: WhyMove.Work) {
        if !hasUsed(.stick) { _ = night.stand(.stick) }
        if night.pending == work { night.doWork() }
    }

    /// Nothing is ever knocked on while somebody wears it (ADR-0144 §5). As the stick comes into the light the bucket is off the
    /// teddy's head and stands beside it, and it goes back on if he puts the stick down again.
    mutating func liftTheHat() {
        guard hasDone(.hat), isHisTurn else { return }
        let isOff = hasUsed(.stick) || (holding == .stick && items[.stick]?.isLit == true)
        guard isOff == (items[.bucket]?.partner == .teddy), !hasUsed(.musicBox) else { return }
        if isOff {
            standTheHatAside(pace: 1.8)
        } else {
            items[.bucket]?.partner = .teddy
            items[.bucket]?.pace = 3
            items[.bucket]?.fade = isResting ? 0 : 1
        }
        touches.append(.soft)
    }

    private static let besideHat = 62.0
    private var isHatOff: Bool { hasDone(.hat) && items[.bucket]?.partner == nil }

    /// Beside the teddy, which makes room for it where the table ends.
    mutating func standTheHatAside(pace: Double) {
        items[.bucket]?.partner = nil
        let teddy = max(goal(of: .teddy), 226 + Self.besideHat)
        if teddy != goal(of: .teddy) { send(.teddy, to: CGPoint(x: teddy, y: WhyRoom.back), pace: pace) }
        send(.bucket, to: CGPoint(x: teddy - Self.besideHat, y: WhyRoom.back), pace: pace)
    }

    mutating func useStick(_ seconds: Double) {
        guard holding == .stick, items[.stick]?.place == .held, let bucket = items[.bucket] else { return }
        let tip = tip, across = abs(tip.x - bucket.spot.place.x)
        // The bucket is solid, and so is the table: the stick stops on them.
        let top = bucket.spot.place.y - 43, table = WhyRoom.back + 8
        if stickWork == .pushHandle, !isBoxCovered, isAtLight(.musicBox), tip.distance(to: axle) < 26 {
            if stickAt != .handle {
                handleGoal += Self.quarter
                use(.pushHandle)
            }
            stickAt = .handle
        } else if stickWork == .knock, canBeKnocked(bucket), across < 32, tip.y > top, tip.y < top + 50 {
            if stickAt != .bucket {
                touches.append(.firm)
                if !isResting { items[.bucket]?.turn.speed += 130 }
                ears.speed += isResting ? 0 : 140
                marks.append(Mark(kind: .knock, from: CGPoint(x: tip.x, y: top - 4), isRising: true, side: 0))
                use(.knock)
            }
            stickAt = .bucket
            stop(tip, at: top)
        } else if tip.x > 206, tip.y > table, tip.y < table + 36 {
            if stickAt != .table { touches.append(.soft) }
            stickAt = .table
            stop(tip, at: table)
        } else if isClear(tip, across: across, top: top, table: table) {
            stickAt = .nothing
        }
    }

    /// It stands at the light, and is off the teddy's head.
    private func canBeKnocked(_ bucket: Item) -> Bool {
        bucket.place == .light && bucket.partner != .teddy && bucket.spot.place.distance(to: bucket.goal) < 8
    }

    private func isClear(_ tip: CGPoint, across: Double, top: Double, table: Double) -> Bool {
        switch stickAt {
        case .nothing: true
        case .handle: tip.distance(to: axle) > 32
        case .bucket: tip.y < top - 9 || across > 42
        case .table: tip.y < table - 9 || tip.y > table + 36
        }
    }

    private mutating func stop(_ tip: CGPoint, at height: Double) {
        items[.stick]?.spot.y.value += height - tip.y
        items[.stick]?.spot.y.speed = 0
    }

    private mutating func putStickDown() {
        guard let move = night.way.first(where: { $0.thing == .stick })?.move else { return }
        stand(.stick, move)
    }
}
