import SwiftUI

/// Where everything is, in units: the picture is 452 wide, and y goes from 0 to 400 at its bottom edge. A taller screen
/// has more wall above 0.
enum Room {
    static let width = 452.0, height = 400.0
    static let rugTop = 318.0
    /// The front of the table's top, and a little deeper in.
    static let back = 238.0, front = 256.0
    /// Nothing gets nearer the light than this, so nothing is ever over it.
    static let nearest = 366.0
    static let owl = CGPoint(x: 418, y: 208)
    static let basket = CGPoint(x: 44, y: 386)
    static let rug = [CGPoint(x: 128, y: 384), CGPoint(x: 212, y: 384)]
    static let child = CGPoint(x: 112, y: 262)
}

struct Item {
    enum Place: Equatable { case basket, rug(Int), light, held }

    var place = Place.basket
    /// The middle of its foot.
    var at = PointSpring(Room.basket)
    var goal = Room.basket
    var speed = 2.4
    /// Degrees, and how far it has turned upside down, 0 to 1.
    var angle = Spring(0), angleGoal = 0.0
    var flip = Spring(0), flipGoal = 0.0
    /// It moves with another thing: on its head, or against its side.
    var on: Thing?
    var offset = CGPoint.zero
    var legs = Spring(0)
    var wasLit = false
    /// When it was let go at the light.
    var stoodAt = 0.0
}

struct Note {
    let from: CGPoint
    let up: Bool
    let side: Double
    let size: Double
    var age = 0.0
}

/// One night with story 1. Nothing the dad does happens without his finger, and no line goes before it is read.
@MainActor
final class Night {
    enum Stage: Equatable { case asking(Int), tale(Int), outOfIdeas, asked, explaining, owl, over }

    // What the last screen shows.
    struct Report {
        var way: [Thing] = []
        var steps: [Double] = []
        var inAndOut = 0
        var answersBeforeAsking = 0
        var wordsTapped = 0
        var seconds = 0.0
    }

    private(set) var stage = Stage.asking(0)
    private(set) var items: [Thing: Item] = [:]
    private(set) var way: [Thing] = []
    private(set) var report = Report()
    private(set) var time = 0.0
    private(set) var line: String?
    private(set) var hint: String?
    /// The words on the card have had their time once the clock is here.
    private(set) var readAt = 0.0
    var onFeel: ((Feel) -> Void)?

    // The picture.
    private(set) var dark = Spring(0)
    private(set) var stars = [Double](repeating: 0, count: 7)
    private var wound = 0
    private(set) var handle = Spring(0)
    private(set) var notes: [Note] = []
    private(set) var ring = 0.0
    private(set) var ringAt = CGPoint.zero
    private(set) var eyes = [Spring(1), Spring(1)]
    private(set) var basketTip = Spring(0)
    private(set) var ear = Spring(0)
    /// The teddy looks at the child at first; 1 is at the light.
    private(set) var face = Spring(-0.45)
    private(set) var lean = Spring(0)
    private(set) var arm = PointSpring(Room.child)
    private(set) var armShown = 0.0

    // The finger.
    private(set) var holding: Thing?
    private var finger: CGPoint?
    private var turning = false
    private var lastAngle: Double?
    private var handleGoal = 0.0
    private var ticked = 0.0
    private enum Touch { case none, bucket, table, handle }
    private var touching = Touch.none
    private var lastTip = CGPoint.zero

    // The step.
    private var whyAt = 0.0
    private var done: [Double?] = [nil, nil, nil]
    private var times = 0
    private var stageAt = 0.0
    private var lastSmallNote = 0.0

    init() {
        for thing in Thing.allCases { items[thing] = Item() }
        put(.bucket, on: 0, at: Room.rug[0])
        put(.teddy, on: 1, at: Room.rug[1])
        say(Script.why[""])
        show(hint: Script.takeHint)
    }

    private func put(_ thing: Thing, on place: Int, at: CGPoint) {
        items[thing]?.place = .rug(place)
        items[thing]?.at = PointSpring(at)
        items[thing]?.goal = at
    }

    // MARK: Words

    /// About 12 letters a second and a second more, never under 4.
    static func reading(_ text: String) -> Double { max(4, 1 + Double(text.count) / 12) }

    private func say(_ text: String?) {
        line = text
        hint = nil
        readAt = time + Night.reading(text ?? "")
    }

    /// A hint is words too: its time comes after the line's.
    private func show(hint text: String?) {
        guard let text, hint != text else { return }
        hint = text
        readAt = max(time, readAt) + Night.reading(text)
    }

    /// Something is waiting for the words to be read, so a tap on them goes on.
    var canGoOn: Bool {
        switch stage {
        case .asking(let step): done[step] != nil
        case .tale, .asked, .explaining, .owl: true
        case .outOfIdeas, .over: false
        }
    }

    func wordsTapped() {
        guard time < readAt else { return }
        readAt = time
        if canGoOn { report.wordsTapped += 1 }
    }

    var canAsk: Bool {
        switch stage {
        case .asking(let step): step > 0
        case .tale(let step): step > 0
        case .outOfIdeas: true
        default: false
        }
    }

    func ask() {
        guard canAsk else { return }
        letGo(back: true)
        report.answersBeforeAsking = way.count
        tidy()
        enter(.asked)
    }

    /// What is left on the rug goes back into the basket.
    private func tidy() {
        for thing in Thing.allCases {
            if case .rug = items[thing]?.place {
                items[thing]?.place = .basket
                items[thing]?.goal = Room.basket
                basketTip.velocity += 2
            }
        }
    }

    // MARK: The story

    private func key(_ count: Int) -> String { way.prefix(count).map(\.rawValue).joined() }

    private func enter(_ next: Stage) {
        stage = next
        stageAt = time
        switch next {
        case .asking(let step):
            whyAt = time
            say(Script.why[key(step)])
            // One more thing rolls out beside the one that is left.
            let new: Thing = step == 1 ? .box : .stick
            guard step > 0, way.count < 3, items[new]?.place == .basket else { return }
            let taken = items.values.compactMap { item -> Int? in if case .rug(let place) = item.place { place } else { nil } }
            let free = taken.contains(0) ? 1 : 0
            items[new]?.place = .rug(free)
            items[new]?.goal = Room.rug[free]
            items[new]?.speed = 0.9
            items[new]?.angle.velocity = 900
            basketTip.velocity += 6
        case .tale(let step): say(Script.tale[key(step + 1)])
        case .outOfIdeas: break
        case .asked: say(Script.asks)
        case .explaining: say(Script.theirs(way[0]))
        case .owl: say(Script.owl(way[0]))
        case .over: report.seconds = time
        }
    }

    private func goOn() {
        let isRead = time >= readAt
        switch stage {
        case .asking(let step):
            if isRead, let at = done[step], time > at { enter(.tale(step)) }
        case .tale(let step): if isRead { step < 2 ? enter(.asking(step + 1)) : enter(.outOfIdeas) }
        case .outOfIdeas, .over: break
        case .asked: if isRead { enter(.explaining) }
        case .explaining: if isRead, time - stageAt > 4 { enter(.owl) }
        case .owl: if isRead { enter(.over) }
        }
    }

    /// Its place in the story is settled: what it does now depends on what is at the light already.
    private func commit(_ thing: Thing) {
        guard way.count < 3, !way.contains(thing) else { return }
        // A handle he left half turned: he has gone on, so it has too.
        if let last = way.indices.last, done[last] == nil { done[last] = time }
        way.append(thing)
        report.way = way
        report.steps.append(max(0, time - whyAt))
        times = 0
        let need = Need(key(way.count))
        if need == .none { done[way.count - 1] = time + (way.count == 2 ? 1.5 : 0.9) } else { show(hint: Script.hint(need)) }
        if way.count == 3 { tidy() }
    }

    private func count(_ need: Need) {
        guard let last = way.indices.last, done[last] == nil, Need(key(way.count)) == need else { return }
        times += 1
        if times >= need.times { done[last] = time + 0.6 }
    }

    /// Where a thing let go in the light ends up.
    private func stand(_ thing: Thing) {
        commit(thing)
        let x = Double(items[thing]?.goal.x ?? 300)
        var goal = CGPoint(x: x, y: Room.back)
        let way = key(3)
        switch (thing, way) {
        case (.teddy, _) where way.hasPrefix("BT"):
            items[.teddy]?.on = .bucket
            items[.teddy]?.offset = CGPoint(x: -36, y: 0)
            items[.teddy]?.angleGoal = 0
        case (.teddy, _) where way.hasPrefix("BMT"):
            let box = max(Double(items[.box]?.goal.x ?? 300), 292)
            items[.box]?.goal.x = box
            items[.teddy]?.on = .box
            items[.teddy]?.offset = CGPoint(x: -62, y: -1)
        case (.bucket, _) where way.hasPrefix("TB"):
            items[.bucket]?.on = .teddy
            items[.bucket]?.offset = CGPoint(x: 0, y: -29)
            items[.bucket]?.flipGoal = 1
        case (.bucket, _) where way.hasPrefix("TMB"):
            items[.bucket]?.on = .box
            items[.bucket]?.offset = CGPoint(x: 0, y: 3)
            items[.bucket]?.flipGoal = 1
        case (.box, _):
            // Beside what stands there, not in front of it. A teddy that leans on the bucket is on its other side.
            let other = items[way.contains("B") && items[.bucket]?.on == nil ? .bucket : .teddy]?.goal.x ?? 300
            var to = x
            if way.hasPrefix("BT") || (abs(x - other) < 56 && other < 298) { to = max(x, other + 56) } else if abs(x - other) < 56 { to = other - 46 }
            goal = CGPoint(x: to.clamped(262, 352), y: Room.front)
        case (.stick, _): goal = CGPoint(x: x.clamped(250, 340), y: Room.front + 4)
        default: goal.x = x.clamped(thing == .bucket ? 258 : 236, 352)
        }
        items[thing]?.goal = goal
        items[thing]?.place = .light
        items[thing]?.stoodAt = time
        items[thing]?.speed = 3
        if items[thing]?.on == nil { items[thing]?.angleGoal = 0 }
        landing = (thing, time + (items[thing]?.on == nil ? 0.12 : 0.28))
    }

    private var landing: (Thing, Double)?

    // MARK: The finger

    /// The middle of the handle's circle.
    var crank: CGPoint { (items[.box]?.at.value ?? .zero) + CGPoint(x: -33, y: -19) }
    var isBoxCovered: Bool { items[.bucket]?.on == .box }
    private var isHisTurn: Bool {
        switch stage {
        case .asking, .tale, .outOfIdeas: true
        default: false
        }
    }

    func middle(_ thing: Thing) -> CGPoint {
        let tall = switch thing { case .teddy: 30.0; case .bucket: 22.0; case .box: 17.0; case .stick: 5.0 }
        return (items[thing]?.at.value ?? .zero) - CGPoint(x: 0, y: tall)
    }

    func touchBegan(_ point: CGPoint) {
        finger = point
        guard isHisTurn else { return wobble(at: point) }
        if items[.box]?.place == .light, !isBoxCovered, point.distance(to: crank) < (Need(key(way.count)) == .turn && done[max(0, way.count - 1)] == nil ? 56 : 34) {
            turning = true
            lastAngle = angle(point)
            return
        }
        guard let near = thing(at: point) else { return }
        // A third answer is the last one.
        if case .rug = items[near]?.place, way.count >= 3 { return wobble(at: point) }
        holding = near
        onFeel?(.lifted)
        if near == .stick || items[near]?.place != .light { items[near]?.place = .held }
        touching = .none
        move(to: point)
    }

    func touchMoved(_ point: CGPoint) {
        finger = point
        if turning {
            let now = angle(point)
            if let lastAngle, point.distance(to: crank) > 7 {
                var by = now - lastAngle
                if by > .pi { by -= 2 * .pi } else if by < -.pi { by += 2 * .pi }
                handleGoal += by
                handle.value = handleGoal
            }
            lastAngle = now
            return
        }
        if holding != nil { move(to: point) }
    }

    func touchEnded() { letGo(back: false) }

    private func angle(_ point: CGPoint) -> Double { atan2(point.y - crank.y, point.x - crank.x) }

    private func thing(at point: CGPoint) -> Thing? {
        var best: Thing?, least = 46.0
        for thing in Thing.allCases where items[thing]?.place != .basket {
            // The stick is thin, and lies in front of everything.
            let far = middle(thing).distance(to: point) - (thing == .stick ? 12 : 0)
            if far < least { least = far; best = thing }
        }
        return best
    }

    private func wobble(at point: CGPoint) {
        guard let near = thing(at: point) else { return }
        items[near]?.angle.velocity += 160
        onFeel?(.lifted)
    }

    /// The thing that others stand with: that one slides.
    private func root(_ thing: Thing) -> Thing { items[thing]?.on ?? thing }

    private func move(to point: CGPoint) {
        guard let thing = holding else { return }
        if items[thing]?.place == .light {
            // It stays in the story: it only slides along the table, and what stands with it comes along.
            let root = root(thing)
            let low = root == .bucket ? 258.0 : root == .box ? (items[.teddy]?.on == .box ? 292 : 262) : 236
            let to = (point.x - (items[thing]?.offset.x ?? 0)).clamped(low, 352)
            items[root]?.goal.x = to
            items[root]?.speed = 5
            return
        }
        // Held a little above the thumb, so he sees it.
        var foot = point - CGPoint(x: 0, y: thing == .stick ? 34 : 12)
        foot.x = foot.x.clamped(22, foot.y > Room.rugTop + 10 ? 330 : Room.nearest)
        foot.y = foot.y.clamped(60, 392)
        items[thing]?.goal = foot
        items[thing]?.speed = 9
        items[thing]?.angleGoal = thing == .stick ? -38 : 0
    }

    private func letGo(back: Bool) {
        defer {
            holding = nil
            turning = false
            finger = nil
            lastAngle = nil
        }
        guard let thing = holding, items[thing]?.place == .held else { return }
        if !back, (items[thing]?.goal.y ?? 400) < Room.rugTop - 4 { return stand(thing) }
        // Down on the rug again: he has put it down, and the question waits. A stick that has knocked stays at the table.
        if way.contains(thing) { return stand(thing) }
        let taken = items.values.compactMap { item -> Int? in if case .rug(let place) = item.place { place } else { nil } }
        let free = taken.contains(0) ? 1 : 0
        items[thing]?.place = .rug(free)
        items[thing]?.goal = Room.rug[free]
        items[thing]?.speed = 2.6
        items[thing]?.angleGoal = 0
    }

    // MARK: The stick

    /// The end that knocks.
    var stickTip: CGPoint {
        let turn = (items[.stick]?.angle.value ?? 0) * .pi / 180
        return middle(.stick) - CGPoint(x: cos(turn) * 27, y: sin(turn) * 27)
    }

    private func knock(_ dt: Double) {
        guard items[.stick]?.place == .held, let bucket = items[.bucket], var stick = items[.stick] else { return }
        var tip = stickTip
        let speed = (tip.y - lastTip.y) / max(dt, 0.001)
        let need = Need(way.contains(.stick) ? key(way.count) : key(way.count) + "S")
        if tip.y < Room.rugTop - 20, !way.contains(.stick) { show(hint: Script.hint(need)) }
        let top = bucket.at.value.y - 43, table = Room.back + 8
        let off = abs(tip.x - bucket.at.value.x)

        if need == .push, !isBoxCovered, tip.distance(to: crank) < 26 {
            if touching != .handle {
                commit(.stick)
                handleGoal += .pi / 2
                onFeel?(.set)
                count(.push)
            }
            touching = .handle
        } else if need != .push, bucket.place == .light, off < 32, tip.y > top, tip.y < top + 50 {
            // The bucket is solid, and so is the table: the stick stops on them.
            tip.y = top
            if touching != .bucket {
                commit(.stick)
                onFeel?(.knock((speed / 900).clamped(0.55, 1)))
                items[.bucket]?.angle.velocity += 130
                ear.velocity += 14
                notes.append(Note(from: CGPoint(x: tip.x, y: top - 6), up: true, side: 0, size: 0))
                count(.knock)
            }
            touching = .bucket
        } else if tip.x > 206, tip.y > table, tip.y < table + 36 {
            tip.y = table
            if touching != .table { onFeel?(.knockTable) }
            touching = .table
        } else {
            let isClear = switch touching {
            case .handle: tip.distance(to: crank) > 32
            case .bucket: tip.y < top - 9 || off > 42
            case .table: tip.y < table - 9 || tip.y > table + 36
            case .none: false
            }
            if isClear { touching = .none }
        }
        let by = tip.y - stickTip.y
        if by != 0 {
            stick.at.y.value += by
            stick.at.y.velocity = min(0, stick.at.y.velocity)
            items[.stick]?.at = stick.at
        }
        lastTip = tip
    }

    // MARK: The clock

    func step(_ dt: Double) {
        time += dt
        goOn()
        if let (thing, at) = landing, time > at {
            landing = nil
            onFeel?(items[thing]?.flipGoal == 1 ? .hat : .set)
        }
        explain(dt)
        for thing in Thing.allCases { step(thing, dt) }
        knock(dt)
        music(dt)
        light(dt)
        look(dt)
    }

    private func step(_ thing: Thing, _ dt: Double) {
        guard var item = items[thing] else { return }
        if let on = item.on, let other = items[on] {
            item.goal = other.at.value + item.offset
            // Once it is there it goes where the other goes.
            if item.at.value.distance(to: item.goal) < 5 { item.speed = 12 }
        }
        let before = item.at.value
        item.at.step(to: item.goal, frequency: item.speed, damping: item.speed > 8 ? 0.9 : 0.78, dt)
        let speed = (item.at.value.x - before.x) / max(dt, 0.001)
        var turn = item.angleGoal
        if item.place == .held, thing != .stick { turn += (speed * 0.03).clamped(-22, 22) }
        if thing == .teddy {
            // Against the bucket he sits first, then slides down. With the bucket gone there is nothing to lean on.
            if item.on == .bucket, time - item.stoodAt > 0.75 { turn = 46 }
            if liesFlat { turn = 84 }
            if isDancing { turn += 15 * sin(handle.value) }
            item.legs.step(to: item.place == .held ? (-speed * 0.12).clamped(-40, 40) : 0, frequency: 1.5, damping: 0.25, dt)
        }
        item.angle.step(to: turn, frequency: item.place == .held ? 3 : 1.7, damping: item.place == .held ? 0.5 : 0.62, dt)
        item.flip.step(to: item.flipGoal, frequency: 2.6, damping: 0.9, dt)
        // In and out of the light in one hand: the best toy of the night.
        let isLit = item.at.value.y < Room.rugTop - 14
        if item.place == .held, item.wasLit, !isLit { report.inAndOut += 1 }
        item.wasLit = item.place == .held && isLit
        items[thing] = item
    }

    private(set) var liesFlat = false
    var isDancing: Bool { key(2) == "TM" && !danceIsOver }
    private var danceIsOver = false

    private func music(_ dt: Double) {
        handle.step(to: handleGoal, frequency: 3.2, damping: 0.8, dt)
        if abs(handle.value - ticked) > .pi / 2 * 0.95 {
            let isForward = handle.value > ticked
            ticked += isForward ? .pi / 2 : -.pi / 2
            onFeel?(.tick)
            notes.append(Note(from: crank + CGPoint(x: 30, y: -20), up: isForward, side: .random(in: -1...1), size: 1))
            if key(2) == "BM" { wound = (wound + (isForward ? 1 : -1)).clamped(0, 7) }
            ear.velocity += 9
            if turning { count(.turn) }
        }
        if isBoxCovered, time - lastSmallNote > 1.1 {
            lastSmallNote = time
            let box = items[.box]?.at.value ?? .zero
            let side = Int(time).isMultiple(of: 2) ? 1.0 : -1
            notes.append(Note(from: box + CGPoint(x: side * 33, y: -4), up: true, side: side, size: 0.55))
        }
        for index in notes.indices { notes[index].age += dt }
        notes.removeAll { $0.age > 2 }
        ear.step(to: 0, frequency: 3.5, damping: 0.25, dt)
        basketTip.step(to: 0, frequency: 1.4, damping: 0.5, dt)
    }

    /// How much of the light is on something at this height.
    static func beam(_ foot: CGPoint) -> Double { ((Room.rugTop - 6 - foot.y) / 42).eased * ((foot.y - 70) / 60).eased }

    private func light(_ dt: Double) {
        guard let bucket = items[.bucket] else { return }
        var goal = 0.0
        if bucket.place == .light || bucket.place == .held {
            let near = ((bucket.at.value.x - 236) / (Room.nearest - 236)).clamped(0, 1)
            goal = mix(0.28, 0.70, near) * Night.beam(bucket.at.value) * (bucket.place == .light && way.first == .teddy ? 0.25 : 1)
        }
        // Over about 0.6 seconds, however fast his thumb is.
        dark.step(to: goal, frequency: 0.75, damping: 1, dt)
        dark.value = dark.value.clamped(0, 0.7)
        for index in stars.indices {
            let to = max(dark.value / 0.7, index < wound ? 1 : 0)
            stars[index] += (to - stars[index]) * (1 - exp(-dt * 2.4))
        }
        // Lower after each answer. One opens when the child begins, both for the owl's own line.
        let told = switch stage { case .asking(let step): step; case .tale(let step): step + 1; default: way.count }
        let sleepy = [1, 0.74, 0.5, 0.3][min(told, 3)]
        let open = switch stage { case .explaining: [1, sleepy]; case .owl, .over: [1.0, 1.0]; default: [sleepy, sleepy] }
        for side in 0...1 { eyes[side].step(to: open[side], frequency: 1, damping: 0.9, dt) }
    }

    /// What the "why" is about.
    private var lookedAt: CGPoint? {
        switch stage {
        case .asking(let step) where way.count <= step:
            switch key(step) {
            case "": return nil
            case "B", "TB": return middle(.bucket)
            case "BM": return crank
            case "BT": return teddyEyes
            default: return middle(.teddy)
            }
        default: return nil
        }
    }

    var teddyEyes: CGPoint {
        let turn = (items[.teddy]?.angle.value ?? 0) * .pi / 180
        return (items[.teddy]?.at.value ?? .zero) + CGPoint(x: 43 * sin(turn), y: -43 * cos(turn))
    }

    var looksAtWindow: Bool { (stage == .asking(0) && way.isEmpty) || (stage == .over || stage == .owl) }

    private func look(_ dt: Double) {
        let goal = lookedAt
        if let goal { ringAt = goal }
        ring += ((goal != nil || looksAtWindow ? 1 : 0) - ring) * (1 - exp(-dt * 3))
    }

    /// The child's own move: it changes the first thing he placed.
    private func explain(_ dt: Double) {
        let isOn = stage == .explaining
        let t = time - stageAt
        lean.step(to: isOn && t < 3.5 ? 1 : 0, frequency: 0.8, damping: 0.85, dt)
        let shoulder = Room.child + CGPoint(x: 26 + 46 * lean.value, y: -42)
        var hand = shoulder + CGPoint(x: 6, y: 34)
        if isOn, t < 3.5 {
            if way[0] == .bucket {
                hand = (items[.bucket]?.at.value ?? .zero) + CGPoint(x: -24, y: -24)
                if t > 1.1 {
                    items[.bucket]?.goal.x = Room.nearest
                    items[.bucket]?.speed = 0.7
                    if items[.teddy]?.on == .bucket {
                        let teddy = items[.teddy]?.at.value ?? .zero
                        items[.teddy]?.goal = teddy
                        items[.teddy]?.on = nil
                        items[.teddy]?.speed = 2
                        liesFlat = true
                    }
                }
            } else {
                let hasHat = items[.bucket]?.on == .teddy
                let teddy = items[.teddy]?.at.value ?? .zero
                hand = hasHat || (t < 1.9 && way.contains(.bucket) && !isBoxCovered) ? middle(.bucket) + CGPoint(x: -20, y: 0) : teddy + CGPoint(x: -16, y: -28)
                if hasHat, t > 1.1 {
                    items[.bucket]?.on = nil
                    items[.bucket]?.flipGoal = 0
                    items[.bucket]?.goal = CGPoint(x: max(teddy.x - 62, 226), y: Room.back)
                    items[.bucket]?.speed = 1.2
                }
                if t > 1.2 { danceIsOver = true }
            }
        }
        if way.first == .teddy, stage == .explaining && t > (way.contains(.bucket) && !isBoxCovered ? 2.3 : 1.3) { turned = true }
        face.step(to: turned ? 1 : -0.45, frequency: 0.9, damping: 0.85, dt)
        arm.step(to: hand, frequency: 1.5, damping: 0.9, dt)
        armShown += ((isOn && t < 3.7 ? 1 : 0) - armShown) * (1 - exp(-dt * 6))
    }

    private var turned = false
    var isTurned: Bool { turned }
}

private extension Int {
    func clamped(_ low: Int, _ high: Int) -> Int { Swift.min(Swift.max(self, low), high) }
}
