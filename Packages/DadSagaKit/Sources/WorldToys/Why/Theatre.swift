import CoreGraphics
import HeroArt
import Observation

/// One toy and its shadow.
struct Piece {
    let prop: Prop
    /// Its foot on the floor, and how far over it.
    var place: CGPoint
    var lift = 0.0
    var turn = 0.0
    /// Longer (over 0) or flatter (under it) for a moment.
    var give = 0.0
    var figure = Figure()
    /// How much light falls on it.
    var light = 0.0
    var shadow = CGPoint.zero
    var size = 1.0
    var tilt = 0.0
    var isHeld = false
    /// Who carries it in the end, or itself.
    var group = 0
}

struct Bird {
    var place: CGPoint
    var speed = CGVector.zero
    var size = 0.5
    var flap = 0.0, bend = 0.0, perched = 0.0, turn = 0.0
    var opacity = 1.0
}

/// A small thing that leaves a shadow: in the air for a moment, and gone.
struct Mark {
    enum Kind { case leaf, drop, note }
    let kind: Kind
    var place: CGPoint
    var speed: CGVector
    var size: Double
    var age = 0.0
    let seconds: Double
    var part: Double { age / seconds }
}

/// The shadow theatre: no words, no steps and no end. What he lets go of in the light comes alive on the wall.
/// Safe as ADR-0144 §5 has it: nothing is ever on, over or against the light, and the child stays in its bed.
@MainActor @Observable
final class Theatre: Toy {
    struct Scene {
        var pieces: [Piece] = []
        /// The last one is at his finger while it is on the wall.
        var birds: [Bird] = []
        var marks: [Mark] = []
        var child = WhyToyChild.Pose()
        var time = 0.0
        /// How open the owl's eyes are.
        var eyes = [1.0, 1.0]
        var hint: (place: CGPoint, part: Double, size: Double)?
    }

    private(set) var scene = Scene()
    @ObservationIgnored var tap: (Tap) -> Void = { _ in }
    @ObservationIgnored var isCalm = false
    /// Set by the picture, as it knows the screen.
    @ObservationIgnored var room = Room(CGSize(width: Room.narrowest, height: Room.height)) {
        didSet { if room != oldValue { settle() } }
    }

    private enum Holding { case prop(Int, CGPoint), bird, owl, figure }
    private struct Finger { let start: CGPoint; var point: CGPoint; var holding: Holding; var held = 0.0; var hasMoved = false }

    /// What moves a toy, and is not drawn.
    private struct Body {
        var place: PointSpring
        var goal: CGPoint
        var fall = 0.0
        var isAir = false
        var hold = Spring(0), turn = Spring(0), give = Spring(0), hang = Spring(0), load = Spring(0), free = Spring(1)
        var seated = Spring(0), bloom = Spring(0)
        var last: CGPoint
        /// The trick it does: seconds in, and whether another was asked for meanwhile.
        var trick: Double?
        var again = false
        /// Whom it rides, and how far it has come from where its shadow was.
        var host: Int?
        var from = (place: CGPoint.zero, size: 1.0, tilt: 0.0)
        var change = 1.0
        var called = 0
        /// Its living shadow's own room on the wall, and how large it is there.
        var spot = Spring(0), fit = Spring(1)
        /// When he last touched it.
        var touched = 0
        /// On its way back to the rug: where its shadow stays as it fades.
        var left: (place: CGPoint, size: Double)?
        var lastSize = 1.0
    }

    @ObservationIgnored private var bodies: [Body] = []
    @ObservationIgnored private var finger: Finger?
    /// Birds that have left his hand: where each sits in the tree, `nil` for one that flies away.
    @ObservationIgnored private var perches: [Int?] = []
    @ObservationIgnored private var beat = 0.0
    @ObservationIgnored private var idle = 1.2
    @ObservationIgnored private var hasFlown = false
    @ObservationIgnored private var wink = 9.0
    @ObservationIgnored private var flapped = 0
    // The child.
    @ObservationIgnored private var look = PointSpring(.zero)
    @ObservationIgnored private var leftHand = PointSpring(CGPoint(x: -12, y: -5))
    @ObservationIgnored private var rightHand = PointSpring(CGPoint(x: 12, y: -5))
    @ObservationIgnored private var joy = Spring(0)
    @ObservationIgnored private var lean = Spring(0)
    /// Seconds since it began to clap, to wave, and to look at what it likes.
    @ObservationIgnored private var claps = 9.0
    @ObservationIgnored private var waves = 9.0
    @ObservationIgnored private var calm = 0.0
    @ObservationIgnored private var favourite: Int?
    @ObservationIgnored private var bump = Spring(0)

    init() { settle() }

    /// Everything on the rug, or the same toys in a room of another width.
    private func settle() {
        if bodies.isEmpty {
            for prop in Prop.allCases {
                let home = room.homes(prop)
                bodies.append(Body(place: PointSpring(home), goal: home, last: home))
                scene.pieces.append(Piece(prop: prop, place: home))
            }
        }
        for prop in Prop.allCases where isLit(prop.rawValue) {
            bodies[prop.rawValue].goal = free(prop, near: bodies[prop.rawValue].goal) ?? room.homes(prop)
        }
        for prop in Prop.allCases where !isLit(prop.rawValue) {
            bodies[prop.rawValue].goal = room.homes(prop)
            if scene.time == 0 {
                bodies[prop.rawValue].place = PointSpring(room.homes(prop))
                bodies[prop.rawValue].last = room.homes(prop)
            }
        }
    }

    // MARK: His finger

    func touch(at point: CGPoint) {
        idle = 0
        guard var finger else {
            self.finger = Finger(start: point, point: point, holding: take(at: point))
            return
        }
        finger.point = point
        if far(point, finger.start) > 12, !finger.hasMoved {
            finger.hasMoved = true
            // Out of the shadow he touched comes a bird.
            if case .figure = finger.holding {
                finger.holding = .bird
                hatch(at: point)
            }
        }
        self.finger = finger
    }

    /// What lies under his finger answers at once.
    private func take(at point: CGPoint) -> Holding {
        let toys = scene.pieces.indices.filter {
            let piece = scene.pieces[$0], middle = CGPoint(x: piece.place.x, y: piece.place.y - piece.lift - 32)
            return abs(point.x - middle.x) < 44 && abs(point.y - middle.y) < 48
        }
        if let index = toys.min(by: { away(point, $0) < away(point, $1) }) {
            let place = scene.pieces[index].place
            tap(.light(0.6))
            note(index)
            if bodies[index].left != nil {
                bodies[index].left = nil
                bodies[index].from = (scene.pieces[index].shadow, scene.pieces[index].size, scene.pieces[index].tilt)
                bodies[index].change = 0
            }
            bodies[index].give.speed += 5
            bodies[index].isAir = false
            bodies[index].fall = 0
            bodies[index].hold = Spring(scene.pieces[index].lift)
            return .prop(index, CGPoint(x: place.x - point.x, y: place.y - point.y))
        }
        if far(point, room.owl) < 40 {
            wink = 0
            tap(.soft(0.5))
            return .owl
        }
        let face = CGPoint(x: room.seat.x, y: room.seat.y - 60)
        if abs(point.x - face.x) < 42, abs(point.y - face.y) < 58 {
            waves = 0
            bump.speed += 5
            joy.speed += 5
            tap(.light(0.5))
            return .owl
        }
        if let index = figure(at: point) {
            doTrick(index)
            return .figure
        }
        hatch(at: point)
        return .bird
    }

    private func away(_ point: CGPoint, _ index: Int) -> Double {
        far(point, CGPoint(x: scene.pieces[index].place.x, y: scene.pieces[index].place.y - 32))
    }

    /// The living shadow under a point of the wall; who rides is in front.
    private func figure(at point: CGPoint) -> Int? {
        let order: [Prop] = [.teddy, .box, .bucket, .ball, .stick]
        return order.map(\.rawValue).first { index in
            let piece = scene.pieces[index]
            guard piece.figure.life > 0.5, piece.light > 0.5 else { return false }
            let x = (point.x - piece.shadow.x) / piece.size, y = (piece.shadow.y - point.y) / piece.size
            return switch piece.prop {
            case .teddy: abs(x) < 26 && (0...90).contains(y)
            case .box: abs(x) < 52 && (0...90).contains(y)
            case .bucket: abs(x) < 52 && (0...112).contains(y)
            case .stick: abs(x) < 48 && (0...132).contains(y)
            case .ball: abs(x) < 44 && (0...220).contains(y)
            }
        }
    }

    private func doTrick(_ index: Int) {
        tap(.medium(0.55))
        note(index)
        bodies[index].give.speed += 6
        if bodies[index].trick == nil { bodies[index].trick = 0 } else { bodies[index].again = true }
        favourite = index
        calm = 0
        joy.speed += 4
        let piece = scene.pieces[index]
        switch piece.prop {
        case .stick: for _ in 0..<5 { shed(.leaf, from: index) }
        case .bucket: for _ in 0..<7 { shed(.drop, from: index) }
        case .box: for _ in 0..<3 { shed(.note, from: index) }
        case .teddy, .ball: break
        }
    }

    func lift() {
        guard let finger else { return }
        self.finger = nil
        switch finger.holding {
        case let .prop(index, grip):
            let isTap = !finger.hasMoved && finger.held < 0.35
            if !isTap { drop(index, at: finger.point.moved(grip.x, grip.y)) } else if scene.pieces[index].place.y > Room.rug { leap(index) } else {
                bodies[index].isAir = true
                if scene.pieces[index].figure.life > 0.4 { doTrick(index) }
            }
        case .bird: free()
        case .owl, .figure: break
        }
    }

    func lose() {
        guard let finger else { return }
        self.finger = nil
        if case let .prop(index, _) = finger.holding { drop(index, at: scene.pieces[index].place) } else if case .bird = finger.holding { free() }
    }

    /// At his finger, which a quick throw leaves behind it.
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
        let alone = hosts(among: bodies.indices.filter(isLit)).filter { $0.value == nil }.count
        if alone >= Self.most { clear(for: index) }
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

    // MARK: A place for each

    /// As many shadows as the wall tells apart. Two that have met are one.
    private static let most = 3

    private func isLit(_ index: Int) -> Bool { bodies[index].goal.y < Room.rug }

    private func note(_ index: Int) {
        touches += 1
        bodies[index].touched = touches
    }

    /// Under 1, one of the two toys hides the other.
    private func closeness(_ one: Prop, _ place: CGPoint, _ other: Prop, _ spot: CGPoint) -> Double {
        let front = place.y > spot.y ? one : other
        return max(abs(place.x - spot.x) / (Room.half(one) + Room.half(other) + 2), abs(place.y - spot.y) / Room.tall(front))
    }

    /// The nearest place in the light where it hides nobody.
    private func free(_ prop: Prop, near wish: CGPoint) -> CGPoint? {
        let others = Prop.allCases.filter { $0 != prop && isLit($0.rawValue) }.map { ($0, bodies[$0.rawValue].goal) }
        func isFree(_ spot: CGPoint) -> Bool { others.allSatisfy { closeness(prop, spot, $0.0, $0.1) >= 1 } }
        let wish = room.clamped(prop, wish)
        if isFree(wish) { return wish }
        let low = room.farthest(prop), across = room.nearest(prop) - low, steps = max(1, Int(across / 4))
        var best: CGPoint?
        for column in 0...steps {
            for row in 0...30 {
                let spot = CGPoint(x: low + across * Double(column) / Double(steps), y: mix(Room.back, Room.front, Double(row) / 30))
                if far(spot, wish) < best.map({ far($0, wish) }) ?? .infinity, isFree(spot) { best = spot }
            }
        }
        return best
    }

    /// Finds the place of one that comes into the light; who has been there longest makes room.
    private func find(_ index: Int) {
        guard let prop = Prop(rawValue: index) else { return }
        let wish = bodies[index].goal
        var place = free(prop, near: wish)
        while place == nil, let oldest = bodies.indices.filter({ $0 != index && isLit($0) }).min(by: isOlder) {
            send(oldest)
            place = free(prop, near: wish)
        }
        bodies[index].goal = place ?? wish
        while hosts(among: bodies.indices.filter(isLit)).filter({ $0.value == nil }).count > Self.most { clear(for: index) }
    }

    private func isOlder(_ one: Int, _ other: Int) -> Bool { bodies[one].touched < bodies[other].touched }

    /// The shadow nobody has touched for longest leaves the wall, one by itself before one that carries another.
    private func clear(for index: Int) {
        let pairs = hosts(among: bodies.indices.filter(isLit)), alone = pairs.filter { $0.value == nil && $0.key != index }.map(\.key)
        let free = alone.filter { host in !pairs.values.contains(host) }
        if let oldest = (free.isEmpty ? alone : free).min(by: isOlder) { send(oldest) }
    }

    /// Back to the rug with a small hop, its shadow a toy's again as it fades.
    private func send(_ index: Int) {
        let piece = scene.pieces[index]
        bodies[index].left = (piece.shadow, piece.size)
        bodies[index].goal = room.homes(piece.prop)
        bodies[index].isAir = true
        bodies[index].fall = 330
        bodies[index].give.speed += 5
    }

    @ObservationIgnored private var touches = 0

    // MARK: Time

    func tick(_ seconds: Double) {
        let dt = min(seconds, 1 / 20)
        var next = scene
        next.time += dt
        idle += dt
        wink += dt
        finger?.held += dt
        let music = next.pieces[Prop.box.rawValue].figure.life * next.pieces[Prop.box.rawValue].light
        beat += dt * 2 * .pi * mix(0.72, 1, music)
        for index in next.pieces.indices { move(index, dt, &next) }
        meet(next)
        spread(dt, next)
        for index in next.pieces.indices { live(index, music, dt, &next) }
        // Who carries comes before who is carried.
        for prop in [Prop.ball, .stick, .bucket, .box, .teddy] { cast(prop.rawValue, dt, &next) }
        fly(dt, &next)
        drift(dt, &next)
        watch(dt, &next)
        let blink = ease(wink, 0, 0.09) * (1 - ease(wink, 0.34, 0.5))
        let doze = next.time.truncatingRemainder(dividingBy: 5.3) < 0.16 ? 0.1 : 1
        next.eyes = [doze, doze * (1 - blink)]
        next.hint = hint(next)
        scene = next
    }

    private func move(_ index: Int, _ dt: Double, _ next: inout Scene) {
        var body = bodies[index], piece = next.pieces[index]
        let before = piece.place
        if let finger, case let .prop(held, grip) = finger.holding, held == index {
            let wish = CGPoint(x: finger.point.x + grip.x, y: finger.point.y + grip.y)
            let reach = room.reach(piece.prop, wish.y)
            body.hold.step(to: 15 + max(0, Room.back - wish.y), 9, 1, dt)
            let goal = CGPoint(x: wish.x.held(reach.lowerBound, reach.upperBound), y: wish.y.held(Room.back, Room.height - 8))
            piece.place = mix(piece.place, goal, share(55, dt))
            piece.lift = max(0, body.hold.value)
            body.place = PointSpring(piece.place)
            body.goal = piece.place
            piece.isHeld = true
            body.hang.step(to: 1, 3.2, 0.7, dt)
        } else {
            piece.isHeld = false
            // From the rug's light side it first slides clear of the light, and only then goes up.
            let isBlocked = body.goal.y < Room.rug && piece.place.y > Room.rug && piece.place.x > room.nearest(piece.prop) + 6
            let goal = isBlocked ? CGPoint(x: body.goal.x - 20, y: Room.home) : body.goal
            body.place.step(to: goal, isBlocked ? 2.4 : body.isAir ? 1.5 : 2.6, 0.95, dt)
            piece.place = body.place.point
            if isBlocked {
                piece.lift += (9 - piece.lift) * share(16, dt)
            } else if body.isAir {
                body.fall -= 1900 * dt
                piece.lift += body.fall * dt
                if piece.lift <= 0 {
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
            }
            body.hang.step(to: 0, 2.6, 0.75, dt)
        }
        // Never against the light, on any way.
        let reach = room.reach(piece.prop, piece.place.y)
        // In the air it may pass in front of the bed.
        let low = body.isAir || piece.isHeld ? 20 : min(reach.lowerBound, before.x)
        piece.place.x = piece.place.x.held(low, max(reach.upperBound, min(before.x, room.nearest(piece.prop))))
        let pace = (piece.place.x - body.last.x) / dt
        body.last = piece.place
        body.turn.step(to: (piece.isHeld ? -pace * 0.045 : 0).held(-26, 26), 1.9, 0.32, dt)
        body.give.step(to: 0, 3.6, 0.28, dt)
        piece.turn = body.turn.value
        piece.give = body.give.value.held(-0.28, 0.28)
        piece.figure.hang = body.hang.value.held(0, 1)
        piece.figure.legs = body.turn.value * -1.2
        let light = 1 - ease(piece.place.y, Room.front + 8, Room.rug)
        piece.light += (light - piece.light) * share(body.left == nil ? 30 : 5, dt)
        bodies[index] = body
        next.pieces[index] = piece
    }

    private func isHeld(_ index: Int) -> Bool {
        if let finger, case let .prop(held, _) = finger.holding { held == index } else { false }
    }

    // MARK: Two that meet

    private static let hosts: [Prop: [Prop]] = [.bucket: [.ball], .box: [.bucket, .ball], .teddy: [.box, .bucket, .ball, .stick]]

    private func canMeet(_ one: Int, _ other: Int) -> Bool {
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

    private func meet(_ next: Scene) {
        let living = bodies.indices.filter { next.pieces[$0].figure.life > 0.55 && isLit($0) && !isHeld($0) }
        let pairs = hosts(among: living)
        for index in bodies.indices {
            let host = pairs[index] ?? nil
            guard host != bodies[index].host else { continue }
            bodies[index].host = host
            let piece = next.pieces[index]
            bodies[index].from = (piece.shadow, piece.size, piece.tilt)
            bodies[index].change = 0
            if host != nil {
                tap(.medium(0.7))
                claps = 0
                favourite = index
                joy.speed += 6
            }
        }
    }

    // MARK: Room on the wall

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

    /// Side by side in the order of their toys, none over another or over the edge, and smaller when they are more.
    private func spread(_ dt: Double, _ next: Scene) {
        let gap = 5.0, edge = 8.0
        var all = bodies.indices.filter { isLit($0) && !isHeld($0) && bodies[$0].host == nil && next.pieces[$0].light > 0.3 }.map { index in
            let piece = next.pieces[index], own = room.shadow(piece.prop, bodies[index].goal, lift: 0), sides = sides(index)
            let most = (Room.wall - 12 - room.top * 0.6) / height(piece.prop, piece.figure.load)
            return (index: index, x: own.foot.x, size: min(own.size, most, 2.75), most: most, sides: sides)
        }
        all.sort { $0.x < $1.x }
        let wide = all.reduce(0) { $0 + ($1.sides.left + $1.sides.right) * $1.size }
        let room = self.room.width - 2 * edge - gap * Double(all.count - 1)
        if wide > room {
            // The small ones give up less than the large.
            let same = room / all.reduce(0) { $0 + $1.sides.left + $1.sides.right }
            let isLow = all.contains { same > $0.most }
            for place in all.indices { all[place].size = mix(all[place].size * room / wide, same, isLow ? 0 : 0.65) }
        }
        var low = edge
        for place in all.indices {
            all[place].x = max(all[place].x, low + all[place].sides.left * all[place].size)
            low = all[place].x + all[place].sides.right * all[place].size + gap
        }
        var high = self.room.width - edge
        for place in all.indices.reversed() {
            all[place].x = min(all[place].x, high - all[place].sides.right * all[place].size)
            high = all[place].x - all[place].sides.left * all[place].size - gap
        }
        for one in all {
            if next.pieces[one.index].figure.life < 0.02 {
                bodies[one.index].spot = Spring(one.x)
                bodies[one.index].fit = Spring(one.size)
            }
            bodies[one.index].spot.step(to: one.x, 0.9, 1, dt)
            bodies[one.index].fit.step(to: one.size, 0.9, 1, dt)
        }
    }

    /// Where a rider's foot goes on its host, in the host's own units, and how large it is beside it.
    private func seat(on host: Prop, _ rider: Prop, _ figure: Figure) -> (place: CGPoint, size: Double, turn: Double) {
        switch host {
        case .box: (CGPoint(x: 13, y: -73 - 1.6 * abs(sin(figure.beat)) - 7 * figure.leap), 0.6, 1.8 * sin(figure.beat))
        case .bucket:
            (CGPoint(x: rider == .teddy ? -20 : -6, y: -29 - 2.5 * sin(figure.time * 1.7 + 1.1) * figure.free), rider == .teddy ? 0.72 : 0.68,
             4.5 * sin(figure.time * 1.7))
        case .ball: (CGPoint(x: 6 * sin(figure.time * 0.6), y: -Ink.hover(figure) - (rider == .bucket ? 0 : 6)),
                     rider == .bucket ? 0.52 : 0.46, 2.6 * sin(figure.time * 0.9))
        case .stick, .teddy: (CGPoint(x: 37, y: -55), 0.5, 1.6 * sin(figure.time * 1.1))
        }
    }

    // MARK: The living shadows

    private func live(_ index: Int, _ music: Double, _ dt: Double, _ next: inout Scene) {
        var piece = next.pieces[index], figure = piece.figure
        let isSet = !piece.isHeld && isLit(index) && piece.light > 0.5 && (!bodies[index].isAir || bodies[index].fall < 0 && piece.lift < 4)
        let before = figure.life
        figure.life = (figure.life + (isSet ? dt / 1.25 : -dt / (bodies[index].left == nil ? 0.3 : 0.6))).held(0, 1)
        figure.age = figure.life >= 1 ? figure.age + dt : max(0, figure.age - dt * 20)
        figure.time = next.time
        figure.beat = beat
        figure.music = music
        if before < 0.45, figure.life >= 0.45 {
            tap(.soft(0.8))
            claps = 0
            favourite = index
            joy.speed += 5
        }
        if let trick = bodies[index].trick {
            let now = trick + dt / (piece.prop == .teddy ? 0.8 : 1.15)
            figure.trick = min(1, now)
            bodies[index].trick = now < 1 ? now : bodies[index].again ? 0 : nil
            if now >= 1 {
                bodies[index].again = false
                figure.trick = 0
            }
        }
        let isLoaded = bodies.contains { $0.host == index }, host = bodies[index].host
        bodies[index].load.step(to: isLoaded ? 1 : 0, 1.2, 1, dt)
        bodies[index].free.step(to: host == nil ? 1 : 0, 1.6, 1, dt)
        bodies[index].seated.step(to: host == Prop.stick.rawValue ? 1 : 0, 1.6, 1, dt)
        let hasCompany = next.pieces.contains { $0.prop != piece.prop && $0.figure.life > 0.6 && abs($0.shadow.x - piece.shadow.x) < 62 * piece.size }
        bodies[index].bloom.step(to: hasCompany && figure.life >= 1 ? 1 : 0, 0.45, 1, dt)
        figure.load = bodies[index].load.value.held(0, 1)
        figure.free = bodies[index].free.value.held(0, 1)
        figure.seated = bodies[index].seated.value.held(0, 1)
        figure.bloom = bodies[index].bloom.value.held(0, 1)
        piece.figure = figure
        next.pieces[index] = piece
        sing(index, piece)
    }

    /// The elephant's notes, and now and then a leaf.
    private func sing(_ index: Int, _ piece: Piece) {
        guard piece.figure.life >= 1 else { return }
        if piece.prop == .box, Ink.trunk(piece.figure) > 0.9, Int(beat / .pi) != bodies[index].called {
            bodies[index].called = Int(beat / .pi)
            shed(.note, from: index)
            tap(.soft(0.2))
        } else if piece.prop == .stick, Int(piece.figure.age / 2.3) != bodies[index].called {
            bodies[index].called = Int(piece.figure.age / 2.3)
            shed(.leaf, from: index)
        }
    }

    private func cast(_ index: Int, _ dt: Double, _ next: inout Scene) {
        var piece = next.pieces[index], body = bodies[index]
        let own = room.shadow(piece.prop, piece.place, lift: piece.lift), alive = ease(piece.figure.life, 0, 0.8)
        // The toy's own shadow stays on the wall too, wherever he holds it.
        let half = (Room.half(piece.prop) + (piece.prop == .box ? 20 : 8) + abs(piece.turn)) * own.size
        let high = [Prop.bucket: 80.0, .teddy: 98, .stick: 20, .box: 46, .ball: 48][piece.prop, default: 60] * own.size
        let held = CGPoint(x: own.foot.x.held(half + 6, room.width - half - 6), y: max(own.foot.y, room.top + high + 8))
        var goal = (
            place: CGPoint(x: mix(held.x, body.spot.value, alive), y: held.y), size: mix(own.size, body.fit.value, alive), tilt: piece.turn
        )
        if let left = body.left {
            goal = (left.place, left.size * mix(0.7, 1, alive), 0)
            if piece.light < 0.01, piece.figure.life <= 0 { body.left = nil }
        }
        if let host = body.host {
            let carrier = next.pieces[host], seat = seat(on: carrier.prop, piece.prop, carrier.figure)
            let turn = carrier.tilt * .pi / 180
            let x = seat.place.x * carrier.size, y = seat.place.y * carrier.size
            goal = (
                CGPoint(x: carrier.shadow.x + x * cos(turn) - y * sin(turn), y: carrier.shadow.y + x * sin(turn) + y * cos(turn)),
                carrier.size * seat.size, carrier.tilt + seat.turn
            )
        }
        body.change = min(1, body.change + dt / (piece.isHeld ? 0.22 : 0.7))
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

    // MARK: His hands on the wall

    private func hatch(at point: CGPoint) {
        hasFlown = true
        tap(.light(0.5))
        scene.birds.append(Bird(place: wing(point)))
        perches.append(nil)
        flapped = Int(scene.time * 2)
    }

    /// Over his finger, where he sees it, and on the wall wherever he touches.
    private func wing(_ point: CGPoint) -> CGPoint {
        let y = point.y < 330 ? point.y - 34 : 296 + (point.y - 330) * 0.15
        return CGPoint(x: point.x.held(92, room.width - 92), y: max(room.top + 52, y))
    }

    /// Off his hand it sits in the tree, if one grows, or flies away over the wall's top.
    private func free() {
        guard !perches.isEmpty else { return }
        let last = perches.count - 1, tree = scene.pieces[Prop.stick.rawValue]
        let left = (0..<3).filter { spot in !perches.contains(spot) }
        if tree.figure.life > 0.6, let spot = left.first { perches[last] = spot }
        tap(.soft(0.4))
        joy.speed += 3
    }

    private static let twigs = [CGPoint(x: 4, y: -147), CGPoint(x: -29, y: -135), CGPoint(x: 37, y: -134)]

    private func fly(_ dt: Double, _ next: inout Scene) {
        let isOnWall = if let finger, case .bird = finger.holding { true } else { false }
        let tree = next.pieces[Prop.stick.rawValue]
        for index in next.birds.indices {
            var bird = next.birds[index]
            let isHand = isOnWall && index == next.birds.count - 1
            if tree.figure.life < 0.5 || tree.light < 0.5 { perches[index] = nil }
            let before = bird.place
            var pace = 2.4, perched = 0.0, size = 1.12
            if isHand, let finger {
                bird.place = mix(bird.place, wing(finger.point), share(26, dt))
            } else if let spot = perches[index] {
                let twig = Self.twigs[spot], goal = CGPoint(x: tree.shadow.x + twig.x * tree.size, y: tree.shadow.y + twig.y * tree.size)
                let left = far(bird.place, goal), way = share(left > 60 ? 3.2 : 5.5, dt)
                bird.place = mix(bird.place, goal, way)
                perched = 1 - ease(left, 4, 46)
                size = mix(0.7, 0.62 * tree.size, perched)
            } else {
                // Away over the top, quicker and quicker.
                bird.speed.dx += (170 - bird.speed.dx) * share(1.6, dt)
                bird.speed.dy += (-230 - bird.speed.dy) * share(1.4, dt)
                bird.place = bird.place.moved(bird.speed.dx * dt, bird.speed.dy * dt)
                size = 0.75
            }
            let speed = CGVector(dx: (bird.place.x - before.x) / dt, dy: (bird.place.y - before.y) / dt)
            if isHand || perches[index] != nil { bird.speed = CGVector(dx: speed.dx * 0.4, dy: speed.dy * 0.4) }
            pace = mix(1.5, 3.1, min(1, hypot(speed.dx, speed.dy) / 420))
            bird.size += (size - bird.size) * share(isHand ? 13 : 5, dt)
            bird.perched += (perched - bird.perched) * share(9, dt)
            let phase = (bird.bend + pace * dt).truncatingRemainder(dividingBy: 1)
            bird.bend = phase
            bird.flap = sin(phase * 2 * .pi)
            bird.turn += ((speed.dx * 0.03).held(-20, 20) * (1 - bird.perched) - bird.turn) * share(8, dt)
            if isHand, bird.flap > 0.9, Int(next.time * 2.5) != flapped {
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

    // MARK: Leaves, drops and notes

    private func shed(_ kind: Mark.Kind, from index: Int) {
        let piece = scene.pieces[index], size = piece.size
        func any(_ low: Double, _ high: Double) -> Double { .random(in: low...high) }
        let mark: Mark = switch kind {
        case .leaf: Mark(
            kind: kind, place: piece.shadow.moved(any(-36, 36) * size, any(-100, -70) * size), speed: CGVector(dx: any(-14, 14), dy: 16),
            size: size * any(0.8, 1.1), seconds: any(2.6, 3.6)
        )
        case .drop: Mark(
            kind: kind, place: piece.shadow.moved(any(-60, 60) * size, -10 * size), speed: CGVector(dx: any(-70, 70), dy: any(-330, -190)),
            size: size * any(0.7, 1.2), seconds: 1.1
        )
        case .note: Mark(
            kind: kind, place: piece.shadow.moved(Ink.trunkEnd.x * size, (Ink.trunkEnd.y - 8) * size),
            speed: CGVector(dx: any(-30, 26), dy: any(-66, -44)), size: size * any(0.62, 0.95), seconds: any(1.7, 2.3)
        )
        }
        fresh.append(mark)
    }

    /// Shed in this frame; they join the picture with the next step of the air.
    @ObservationIgnored private var fresh: [Mark] = []

    private func drift(_ dt: Double, _ next: inout Scene) {
        next.marks.append(contentsOf: fresh)
        fresh = []
        for index in next.marks.indices {
            var mark = next.marks[index]
            mark.age += dt
            switch mark.kind {
            case .leaf: mark.place = mark.place.moved((mark.speed.dx + 46 * sin(mark.age * 3.4 + mark.speed.dx)) * dt, (24 + 14 * cos(mark.age * 6.8)) * mark.size * 0.8 * dt)
            case .drop:
                mark.speed.dy += 620 * dt
                mark.place = mark.place.moved(mark.speed.dx * dt, mark.speed.dy * dt)
            case .note: mark.place = mark.place.moved((mark.speed.dx + 26 * sin(mark.age * 4)) * dt, mark.speed.dy * dt)
            }
            mark.place.x = mark.place.x.held(14, room.width - 14)
            next.marks[index] = mark
        }
        next.marks.removeAll { $0.age >= $0.seconds || $0.place.y > Room.wall + 20 }
        if next.marks.count > 26 { next.marks.removeFirst(next.marks.count - 26) }
    }

    // MARK: The child

    private func watch(_ dt: Double, _ next: inout Scene) {
        claps += dt
        waves += dt
        calm += dt
        let seat = room.seat, living = next.pieces.filter { $0.figure.life > 0.7 && $0.light > 0.5 }
        // With nothing new it looks at each of them in turn.
        if calm > 4.2 {
            calm = 0
            let others = living.filter { $0.prop.rawValue != favourite }
            favourite = (others.isEmpty ? living : others).randomElement()?.prop.rawValue
        }
        var goal: CGPoint?, isMoving = false
        if let finger, case let .prop(index, _) = finger.holding {
            let piece = next.pieces[index]
            goal = piece.light > 0.4 ? piece.shadow.moved(0, -40 * piece.size) : piece.place.moved(0, -30)
            isMoving = true
        } else if let finger, case .bird = finger.holding, let bird = next.birds.last {
            goal = bird.place
            isMoving = true
        } else if let index = favourite, next.pieces[index].light > 0.5 {
            goal = next.pieces[index].shadow.moved(0, -50 * next.pieces[index].size)
        }
        let face = seat.moved(0, -76)
        let wish = goal.map { CGPoint(x: (($0.x - face.x) / 130).held(-1, 1), y: (($0.y - face.y) / 150).held(-1, 1)) }
        look.step(to: waves < 1.4 ? CGPoint(x: 0.1, y: 0.2) : wish ?? CGPoint(x: 0.35, y: 0.25), 2, 0.9, dt)
        lean.step(to: (isMoving ? 7 : living.isEmpty ? 1.5 : 4) + 1.2 * sin(beat) * (living.isEmpty ? 0 : 1), 1.1, 0.8, dt)
        joy.step(to: claps < 1.7 || waves < 1.2 ? 1 : isMoving || !living.isEmpty ? 0.42 : 0.1, 1.6, 0.8, dt)
        bump.step(to: 0, 2.4, 0.3, dt)

        var left = CGPoint(x: -13, y: -5), right = CGPoint(x: 13, y: -5), pace = 3.0
        if waves < 1.3 {
            right = CGPoint(x: 25 + 5 * sin(waves * 15), y: -42)
        } else if claps > 0.15, claps < 1.7 {
            let open = 1.5 + 8 * abs(sin(claps * 8.4))
            left = CGPoint(x: -open + 2, y: -17)
            right = CGPoint(x: open + 2, y: -18)
            pace = 8
        } else if calm > 0.9, calm < 3.1, !isMoving, let goal, living.count > 0 {
            let from = seat.moved(WhyToyChild.shoulder.x * 1.7, WhyToyChild.shoulder.y * 1.7), left = max(1, far(goal, from))
            right = CGPoint(x: WhyToyChild.shoulder.x + (goal.x - from.x) / left * 27, y: WhyToyChild.shoulder.y + (goal.y - from.y) / left * 27)
        }
        leftHand.step(to: left, pace, 0.85, dt)
        rightHand.step(to: right, pace, 0.85, dt)
        next.child.look = look.point
        next.child.joy = joy.value.held(0, 1)
        next.child.left = leftHand.point
        next.child.right = rightHand.point
        next.child.tilt = lean.value + bump.value * 8
        next.child.time = next.time
    }

    // MARK: Left alone

    /// A ring round a toy on the rug; with something in the light already, now and then on the wall, for his hand.
    private func hint(_ next: Scene) -> (place: CGPoint, part: Double, size: Double)? {
        guard idle > 3, finger == nil else { return nil }
        let wait = idle - 3, part = (wait / 1.9).truncatingRemainder(dividingBy: 1), turn = Int(wait / 1.9)
        let rug = next.pieces.filter { $0.place.y > Room.rug }
        if rug.count < Prop.allCases.count, turn % 4 == 1 || rug.isEmpty, !hasFlown || rug.isEmpty {
            return (CGPoint(x: room.width * 0.5, y: 120), part, 1.4)
        }
        guard !rug.isEmpty else { return nil }
        // The teddy first: everybody knows what to do with one.
        let toy = rug.first { $0.prop == .teddy } ?? rug[0]
        return (toy.place.moved(0, toy.prop == .stick ? -8 : -32), part, 1)
    }
}
