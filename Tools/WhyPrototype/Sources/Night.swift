import SwiftUI

/// What the two switches of the design choose.
struct Tuning: Equatable {
    var arrival = Arrival.fitted
    /// Once drawn, a figure shrinks and goes to the window's edge. Off, it stays where he drew it.
    var goesToEdge = true
}

/// One drawing, for the last screen.
struct Drawing: Identifiable {
    let id: Int
    let kind: Kind
    let seconds: Double
    let stars: Int
    /// How many of those stars he joined himself.
    let his: Int
}

/// Four "why"s, one after the other. It knows about his finger and the clock, and nothing about the screen.
@MainActor
final class Night {
    private enum Phase { case drawing, living, over }

    let sky: Sky
    var tuning: Tuning
    private(set) var figures: [Figure] = []
    private(set) var drawings: [Drawing] = []
    private(set) var line: String?
    private(set) var time = 0.0
    private(set) var overAt: Double?
    var onFeel: ((Feel) -> Void)?

    private let window: CGRect
    private let corners: [CGPoint]
    private var freeCorners: [CGPoint]
    private var random: SeededRandom
    private var phase = Phase.drawing
    private var round = -1
    private var phaseAt = 0.0
    private var nextLine: (String, Double)?

    // His finger.
    private(set) var finger: CGPoint?
    private var downAt = CGPoint.zero
    private var travelled = 0.0
    private var isDrawing = false
    private var pressed: Figure?
    private var lastMove = 0.0
    // His line.
    private var lineFrom: Double?
    private var liftedAt: Double?
    private var drawn = 0.0
    private var hisStars = 0
    /// Joined by the dad's own hand before his finger took over.
    private var alone = 0
    private var wasDragged = false
    private var lastPoke = -99.0
    // The dad's own hand.
    private var own: (tip: CGPoint, to: Int, from: CGPoint, t: Double)?
    private var ownGoal = 0

    private enum Pace {
        /// After this long with nothing from his finger, the dad goes on by himself.
        static let waits = 6.0
        /// However busy his finger is with the figures, an answer comes by then.
        static let patience = 15.0
        /// A line that goes on for this long is finished for him.
        static let longest = 10.0
        /// A last breath after he lifts, so he can go on if it slipped. Longer for one who taps star by star.
        static let afterDrag = 0.32, afterTap = 1.0
        /// A figure's time on the stage: at least, usually, at most.
        static let least = 3.0, lives = 6.6, most = 14.0
    }

    init(size: CGSize, window: CGRect, tuning: Tuning, seed: UInt64) {
        random = SeededRandom(state: seed)
        self.window = window
        self.tuning = tuning
        let x = 48.0, y = 46.0
        corners = [CGPoint(x: window.maxX - x, y: window.minY + y), CGPoint(x: window.minX + x, y: window.minY + y),
                   CGPoint(x: window.maxX - x, y: window.maxY - y), CGPoint(x: window.minX + x, y: window.maxY - y)]
        freeCorners = corners
        sky = Sky(stars: Sky.places(in: window, away: corners, random: &random), random: &random)
        sky.onCatch = { [weak self] feel in
            guard let self, self.own == nil else { return }
            self.onFeel?(feel)
        }
    }

    // MARK: His finger

    func touchBegan(_ point: CGPoint) {
        finger = point
        downAt = point
        travelled = 0
        lastMove = time
        pressed = figures.last { $0.isGrown && $0.contains(point) }
        if let pressed { return pressed.press(point) }
        if phase == .drawing { startLine(point) } else { sky.lamp = sky.nearest(to: point); onFeel?(.star(first: true)) }
    }

    func touchMoved(_ point: CGPoint) {
        if let finger { travelled += finger.distance(to: point) }
        finger = point
        lastMove = time
        if isDrawing { return sky.move(to: point) }
        guard travelled > 14 else {
            if pressed == nil, phase != .drawing { sky.lamp = sky.nearest(to: point) }
            return
        }
        // He doesn't want to look at it any longer: he draws. The next "why" comes at once.
        if phase == .living, travelled > 26, time - phaseAt > Pace.least { nextRound() }
        guard phase == .drawing else {
            if pressed == nil { sky.lamp = sky.nearest(to: point) }
            return
        }
        pressed = nil
        startLine(downAt.distance(to: point) < 60 ? downAt : point)
        sky.move(to: point)
    }

    func touchEnded() {
        finger = nil
        sky.lamp = nil
        if let pressed {
            lastPoke = time
            pressed.poke()
        }
        pressed = nil
        guard isDrawing else { return }
        isDrawing = false
        sky.lift()
        liftedAt = time
        wasDragged = wasDragged || travelled > 24
        if let lineFrom { drawn = time - lineFrom }
        hisStars = sky.count - alone
    }

    private func startLine(_ point: CGPoint) {
        if own != nil {
            own = nil
            alone = sky.count
            sky.lift()
        }
        if lineFrom == nil { lineFrom = time }
        isDrawing = true
        liftedAt = nil
        sky.lamp = nil
        sky.begin(at: point)
        sky.move(to: point)
    }

    // MARK: The clock

    func step(_ dt: Double) {
        time += dt
        if round < 0, time > 0.8 { nextRound() }
        if let (text, at) = nextLine, time > at { line = text; nextLine = nil }
        sky.step(dt, finger: isDrawing || sky.lamp != nil ? finger : own?.tip)
        for figure in figures { figure.step(dt) }
        guard round >= 0 else { return }
        switch phase {
        case .drawing: draw(dt)
        case .living: live()
        case .over: break
        }
    }

    private func draw(_ dt: Double) {
        // The last answer does its thing by itself: that is what the new "why" is about.
        if !hasActed, time - phaseAt > 1.6 { hasActed = true; figures.last?.performAlone() }
        if own != nil { return drawAlone(dt) }
        if isDrawing {
            if let lineFrom, time - lineFrom > Pace.longest {
                drawn = time - lineFrom
                hisStars = sky.count - alone
                isDrawing = false
                if sky.count >= 3 { answer() } else { sky.lift(); goAlone(until: 3) }
                return
            }
        } else if let liftedAt, sky.count >= 3, time - liftedAt > (wasDragged ? Pace.afterDrag : Pace.afterTap) {
            return answer()
        }
        if time - max(phaseAt, lastMove) > Pace.waits || (!isDrawing && time - phaseAt > Pace.patience) {
            if isDrawing {
                if let lineFrom { drawn = time - lineFrom }
                hisStars = sky.count - alone
                isDrawing = false
                if sky.count >= 3 { return answer() }
                sky.lift()
            }
            goAlone(until: sky.visits.isEmpty ? .random(in: 4...6, using: &random) : 3)
        }
    }

    private func goAlone(until goal: Int) {
        ownGoal = goal
        let start = sky.visits.last.map { sky.stars[$0].home }
            ?? CGPoint(x: .random(in: window.minX + 70...window.maxX - 70, using: &random), y: .random(in: window.minY + 90...window.maxY - 90, using: &random))
        own = (start, -1, start, 0)
        if sky.visits.isEmpty { sky.begin(at: start) }
        aim()
    }

    /// The dad's hand goes to a star nearby that it hasn't joined, never to the same one for the same reason.
    private func aim() {
        guard let tip = own?.tip else { return }
        let near = sky.stars.indices.filter { !sky.visits.contains($0) }
            .sorted { sky.stars[$0].home.distance(to: tip) < sky.stars[$1].home.distance(to: tip) }.prefix(3)
        guard let to = near.randomElement(using: &random) else { return }
        own = (tip, to, tip, 0)
    }

    private func drawAlone(_ dt: Double) {
        guard var hand = own else { return }
        let to = sky.stars[hand.to].home
        hand.t += dt / max(0.5, hand.from.distance(to: to) / 150)
        hand.tip = hand.from.mixed(to, hand.t.eased)
        own = hand
        sky.move(to: hand.tip)
        if sky.count >= ownGoal, hand.t >= 1 {
            own = nil
            answer()
        } else if hand.t >= 1 { aim() }
    }

    /// Whatever he has joined is an answer.
    private func answer() {
        let kind = Script.rounds[round].kind
        let count = sky.count
        drawings.append(Drawing(id: round, kind: kind, seconds: hisStars > 0 ? drawn : 0, stars: count, his: min(hisStars, count)))
        let taken = sky.take()
        let figure = Figure(kind, arrival: tuning.arrival, stars: taken.stars, visits: taken.visits, window: window)
        figure.onFeel = { [weak self] feel in self?.onFeel?(feel) }
        figures.append(figure)
        // Felt only if a finger drew it.
        if hisStars > 0 { onFeel?(.grown) }
        nextLine = (Script.rounds[round].tale, time + 0.7)
        phase = .living
        phaseAt = time
        hasActed = false
        isDrawing = false
    }

    private var hasActed = false

    private func live() {
        let since = time - phaseAt
        if !hasActed, since > 1.7 { hasActed = true; figures.last?.performAlone() }
        // While he pokes it, it stays.
        if since > Pace.most || (since > Pace.lives && time - lastPoke > 3 && pressed == nil) { nextRound() }
    }

    private func nextRound() {
        if let last = figures.last {
            if tuning.goesToEdge {
                let corner = freeCorners.min { $0.distance(to: last.place) < $1.distance(to: last.place) } ?? corners[0]
                freeCorners.removeAll { $0 == corner }
                last.park(at: corner)
            }
            for figure in figures { figure.isDim = !tuning.goesToEdge && !figure.isParked }
        }
        sky.free()
        sky.lamp = nil
        round += 1
        phaseAt = time
        hasActed = false
        lineFrom = nil
        liftedAt = nil
        hisStars = 0
        alone = 0
        drawn = 0
        wasDragged = false
        own = nil
        guard round < Script.rounds.count else {
            phase = .over
            overAt = time
            nextLine = nil
            line = nil
            for figure in figures { figure.isDim = false }
            return
        }
        phase = .drawing
        line = nil
        nextLine = (Script.rounds[round].why, time + 0.35)
    }

    func draw(in context: GraphicsContext) {
        for figure in figures where figure.isDim { figure.draw(context) }
        if phase != .living { for figure in figures where !figure.isDim { figure.draw(context) } }
        sky.draw(context)
        // The one that has just arrived is in front of the other stars.
        if phase == .living { for figure in figures where !figure.isDim { figure.draw(context) } }
    }
}
