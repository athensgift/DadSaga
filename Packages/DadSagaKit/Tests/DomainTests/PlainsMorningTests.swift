import Testing
@testable import Domain

@Suite("PlainsMorning")
struct PlainsMorningTests {
    private static let frame = 1.0 / 30
    private static let hour = 3600

    private static func morning(
        finds: [PlainsFind] = [.stick, .ant], surprise: PlainsSurprise = .drum, route: PlainsRoute = .rightThenLeft
    ) -> PlainsMorning {
        PlainsMorning(finds: finds, surprise: surprise, route: route)
    }

    /// Every pair in both orders, every surprise and every route.
    private static let mornings: [PlainsMorning] = PlainsFind.allCases.flatMap { first in
        PlainsFind.allCases.filter { $0 != first }.flatMap { second in
            PlainsSurprise.allCases.flatMap { surprise in
                PlainsRoute.allCases.map { morning(finds: [first, second], surprise: surprise, route: $0) }
            }
        }
    }

    /// Far from everywhere the child goes.
    private static let elsewhere = LawnSpot(x: 5, y: 5)

    /// Plays to the end with his finger beside the child, a new touch for each step, and the words read at once. Calls `each`
    /// at every moment, also between what he does and the words being read.
    @discardableResult
    private func play(
        _ morning: inout PlainsMorning, way: PlainsWay, each: (PlainsMorning) -> Void = { _ in }
    ) -> [PlainsMorning.Event] {
        var events: [PlainsMorning.Event] = []
        var moments = 0, touched: PlainsMorning.Step?
        while morning.step != .bench, moments < 10_000 {
            each(morning)
            if morning.step == .choosing {
                events += [morning.start(way)].compactMap(\.self)
                each(morning)
            }
            let hand = morning.step == .grass ? Self.brushing(moments) : morning.child
            // Not lifted while the child goes off: that would be the new touch its hand needs.
            let isTouching = touched == morning.step || morning.step == .goingOff
            touched = morning.step
            events += [morning.advance(seconds: Self.frame, hand: isTouching ? hand : nil)].compactMap(\.self)
            each(morning)
            events += [morning.goOn()].compactMap(\.self)
            moments += 1
        }
        each(morning)
        return events
    }

    /// His finger going to and fro in the grass.
    private static func brushing(_ moment: Int) -> LawnSpot { LawnSpot(x: moment.isMultiple(of: 2) ? 0.5 : 0.53, y: 0.1) }

    /// At the start of `step`, or as far as `when` says.
    private func morning(at step: PlainsMorning.Step, when: (PlainsMorning) -> Bool = { _ in true }) -> PlainsMorning {
        var morning = Self.morning(), found: PlainsMorning?
        play(&morning, way: .twoFeet) { if found == nil, $0.step == step, when($0) { found = $0 } }
        return found ?? morning
    }

    // MARK: Every morning ends on the bench

    @Test("Given any morning and any way, when he plays, then each thing comes once, in order, and it ends on the bench",
          arguments: PlainsWay.allCases)
    func everyMorning(way: PlainsWay) {
        for var morning in Self.mornings {
            let finds = morning.finds, surprise = morning.surprise
            #expect(play(&morning, way: way) == [
                .setOff(way), .found(finds[0]), .surprised(surprise), .found(finds[1]), .heldOutHand, .onBench
            ])
            #expect(morning.step == .bench && morning.child == PlainsRoute.bench)
            #expect(morning.goOn() == nil && morning.advance(seconds: 60, hand: morning.child) == nil)
            #expect(morning.step == .bench)
        }
    }

    @Test("Given only the buttons, when he presses them, then every morning ends on the bench too", arguments: PlainsWay.allCases)
    func buttons(way: PlainsWay) {
        for var morning in Self.mornings {
            var events: [PlainsMorning.Event] = []
            var presses = 0
            while morning.step != .bench, presses < 1000 {
                if morning.step == .choosing { _ = morning.start(way) }
                morning.move(by: 0.34)
                events += [morning.advance(seconds: 0.5), morning.goOn()].compactMap(\.self)
                presses += 1
            }
            #expect(morning.step == .bench)
            #expect(events.filter { $0 == .surprised(morning.surprise) }.count == 1)
            #expect(!events.contains(.satDown))
        }
    }

    @Test("Given a finger that keeps pulling ahead, when he comes back each time, then it ends all the same, with one sit")
    func pullingAlways() {
        for var morning in Self.mornings {
            var events: [PlainsMorning.Event] = []
            var moments = 0
            while morning.step != .bench, moments < 20_000 {
                if morning.step == .choosing { _ = morning.start(.twoFeet) }
                // One second beside it, one far ahead.
                let isAway = moments / 30 % 2 == 1
                let hand = morning.step == .grass ? Self.brushing(moments) : isAway ? Self.elsewhere : morning.child
                events += [morning.advance(seconds: Self.frame, hand: hand)].compactMap(\.self)
                events += [morning.goOn()].compactMap(\.self)
                moments += 1
            }
            #expect(morning.step == .bench)
            #expect(events.filter { $0 == .satDown }.count == 1)
        }
    }

    // MARK: Nothing happens without him

    @Test("Given any moment, when an hour passes without his finger, then no choice is made and nothing of his moves")
    func timeAlone() {
        var morning = Self.morning(), moments = 0, isChoosingSeen = false, done = 0
        play(&morning, way: .allFours) { now in
            moments += 1
            if now.step == .choosing { isChoosingSeen = true }
            if now.isDone { done += 1 }
            guard moments.isMultiple(of: 10) || now.isDone || now.step == .choosing else { return }
            var waited = now
            for _ in 0..<Self.hour {
                _ = waited.advance(seconds: 1)
                _ = waited.goOn()
            }
            // What he finished was finished, and the child ends what it had begun by itself. Then it waits.
            let moved = waited
            for _ in 0..<60 {
                #expect(waited.advance(seconds: 1) == nil)
                #expect(waited.goOn() == nil)
            }
            #expect(waited == moved)
            switch now.step {
            case .goingOff: #expect(waited.step == .holdingOutHand && waited.progress == 0)
            case _ where now.isDone: #expect(waited.step != now.step || now.step == .bench)
            default: #expect(waited.step == now.step && waited.progress == now.progress)
            }
        }
        #expect(moments > 300 && isChoosingSeen)
        #expect(done == 8, "every step of his, once it is done")
    }

    @Test("Given a finger that only rests on the grass, when time passes, then nothing is checked; brushing anywhere does it")
    func brushes() {
        var morning = Self.morning()
        for _ in 0..<600 { _ = morning.advance(seconds: 1, hand: Self.elsewhere) }
        #expect(morning.progress == 0)
        for moment in 0..<200 { _ = morning.advance(seconds: Self.frame, hand: Self.brushing(moment)) }
        #expect(morning.isDone)
    }

    @Test("Given a finger left where a step of his ended, when time passes, then it finishes none of those that follow",
          arguments: PlainsWay.allCases)
    func parkedFinger(way: PlainsWay) {
        for var morning in Self.mornings {
            var steps: [PlainsMorning.Step] = []
            play(&morning, way: way) { now in
                guard steps.last != now.step else { return }
                steps.append(now.step)
                var parked = now
                for _ in 0..<600 {
                    _ = parked.advance(seconds: 0.1, hand: now.child)
                    _ = parked.goOn()
                }
                switch now.step {
                // It goes off from under his finger, and then holds out its hand until he takes it.
                case .goingOff: #expect(parked.step == .holdingOutHand && parked.progress == 0)
                // It goes as far as his finger reaches, and waits.
                case .walk: #expect(parked.step == now.step && parked.progress < 1)
                default: #expect(parked.step == now.step && parked.progress == now.progress, "\(now.step)")
                }
            }
            #expect(steps.count == 11)
        }
    }

    @Test("Given a step that is over, when he lifts his finger and is back before the next begins, then that is a new touch")
    func quickTouch() {
        var morning = self.morning(at: .walk(.toFirstFind)) { $0.isDone }
        _ = morning.advance(seconds: Self.frame)
        _ = morning.advance(seconds: Self.frame, hand: morning.child)
        #expect(morning.goOn() == .found(.stick) && !morning.isOldTouch)
        _ = morning.advance(seconds: Self.frame, hand: morning.child)
        #expect(morning.progress > 0)
        // It counts for that step alone.
        while !morning.isDone { _ = morning.advance(seconds: Self.frame, hand: morning.child) }
        _ = morning.goOn()
        #expect(morning.isOldTouch)

        var offered = self.morning(at: .goingOff)
        _ = offered.advance(seconds: Self.frame)
        while offered.step == .goingOff { _ = offered.advance(seconds: Self.frame, hand: offered.child) }
        _ = offered.advance(seconds: Self.frame, hand: offered.child)
        #expect(offered.progress > 0)
    }

    @Test("Given a finger far from the child, when time passes, then nothing goes on")
    func farFinger() {
        for step in [PlainsMorning.Step.walk(.toFirstFind), .find(.stick), .holdingOutHand, .walk(.toBench), .lift] {
            var far = self.morning(at: step)
            for _ in 0..<600 { #expect(far.advance(seconds: 1, hand: Self.elsewhere) == nil) }
            #expect(far.step == step && far.progress == 0, "\(step)")
        }
    }

    @Test("Given words not read yet, when he is quick, then nothing new starts over them")
    func unreadWords() {
        var morning = Self.morning()
        for moment in 0..<200 { _ = morning.advance(seconds: Self.frame, hand: Self.brushing(moment)) }
        #expect(morning.isDone && morning.step == .grass)
        #expect(morning.start(.blanket) == nil)
        _ = morning.goOn()
        _ = morning.start(.blanket)

        for _ in 0..<600 { #expect(morning.advance(seconds: 0.1, hand: morning.child) == nil) }
        #expect(morning.isDone && morning.child == morning.route.firstStop)
        #expect(morning.goOn() == .found(.stick))
        #expect(morning.goOn() == nil, "the play isn't done")
    }

    @Test("Given the hand it holds out, when he waits, then it waits; when he takes it, then it goes on")
    func holdsOutHand() {
        var morning = morning(at: .holdingOutHand)
        for _ in 0..<Self.hour { #expect(morning.advance(seconds: 1) == nil && morning.goOn() == nil) }
        #expect(morning.step == .holdingOutHand)
        let hand = morning.child
        _ = morning.advance(seconds: 1, hand: hand)
        _ = morning.goOn()
        #expect(morning.step == .walk(.toBench))
    }
}

// MARK: Following, and where the child goes

extension PlainsMorningTests {
    @Test("Given a walk, when he lifts his finger half way, then the child waits where it is, and goes on when he is back")
    func waits() {
        var morning = morning(at: .walk(.toFirstFind)) { $0.progress > 0.4 }
        let child = morning.child
        _ = morning.advance(seconds: 5)
        #expect(morning.child == child && !morning.isTogether)
        _ = morning.advance(seconds: Self.frame, hand: child)
        #expect(morning.isTogether && morning.progress > 0.4 && morning.child != child)
    }

    @Test("Given his hand ahead, when the words are read, then the child sits once, and gets up with his hand beside it")
    func sits() {
        var morning = morning(at: .walk(.toFirstFind)) { $0.progress > 0.2 }
        let child = morning.child, progress = morning.progress
        func spot(away: Double) -> LawnSpot {
            let turn = morning.route.turn, length = child.distance(to: turn)
            return LawnSpot(x: child.x + (turn.x - child.x) / length * away, y: child.y + (turn.y - child.y) / length * away)
        }
        let ahead = spot(away: 0.3), behind = spot(away: -0.3)

        // Left behind isn't pulling: it waits for him on its feet.
        var left = morning
        _ = left.advance(seconds: Self.frame, hand: behind)
        #expect(!left.isTogether && left.goOn() == nil && !left.isSitting)

        // Back before the words are read, nothing has happened.
        var quick = morning
        _ = quick.advance(seconds: Self.frame, hand: ahead)
        _ = quick.advance(seconds: Self.frame, hand: child)
        #expect(quick.isTogether && quick.goOn() == nil)

        #expect(morning.advance(seconds: Self.frame, hand: ahead) == nil)
        #expect(!morning.isTogether && !morning.isSitting && morning.progress == progress)
        #expect(morning.goOn() == .satDown)
        // Its own words come first.
        _ = morning.advance(seconds: 5, hand: child)
        morning.move(by: 0.3)
        #expect(morning.isSitting && morning.progress == progress)
        #expect(morning.goOn() == nil)
        _ = morning.advance(seconds: 5)
        #expect(morning.isSitting, "with no hand it stays")
        _ = morning.advance(seconds: Self.frame, hand: child)
        #expect(!morning.isSitting && morning.isTogether && morning.progress > progress)

        _ = morning.advance(seconds: Self.frame, hand: ahead)
        #expect(!morning.isTogether && morning.goOn() == nil && !morning.isSitting, "once a morning")
    }

    @Test("Given his hand going away, when it is a little far, then the small hand holds on; farther, it slips out at once")
    func slipsOut() {
        var morning = morning(at: .walk(.toFirstFind))
        let child = morning.child
        _ = morning.advance(seconds: Self.frame, hand: LawnSpot(x: child.x + 0.23, y: child.y))
        #expect(!morning.isTogether, "not near enough to take")
        _ = morning.advance(seconds: Self.frame, hand: LawnSpot(x: child.x + 0.19, y: child.y))
        #expect(morning.isTogether)
        _ = morning.advance(seconds: Self.frame, hand: LawnSpot(x: child.x + 0.23, y: child.y))
        #expect(morning.isTogether)
        _ = morning.advance(seconds: Self.frame, hand: LawnSpot(x: child.x + 0.35, y: child.y))
        #expect(!morning.isTogether)
    }

    @Test("Given the surprise, when the child is at it, then it needs no hand and no hand or button hurries it")
    func surprise() {
        var morning = morning(at: .walk(.toSecondFind)) { $0.isSurprising }
        #expect(morning.progress == 0.5)
        morning.move(by: 1)
        #expect(morning.progress == 0.5)
        #expect(morning.advance(seconds: 1) == nil)
        #expect(!morning.isTogether, "his finger is up")
        #expect(morning.surpriseProgress > 0.6 && morning.surpriseProgress < 0.7)
        #expect(morning.advance(seconds: 1) == .surprised(.drum))
        #expect(!morning.isSurprising && morning.progress == 0.5)
    }

    @Test("Given any way, when the morning is played, then the child never jumps, and on the blanket it goes nowhere alone",
          arguments: PlainsWay.allCases)
    func neverJumps(way: PlainsWay) {
        for var morning in Self.mornings {
            var last = morning.child
            play(&morning, way: way) { now in
                #expect(now.child.distance(to: last) < 0.02, "\(now.step)")
                if way == .blanket, now.step == .goingOff || now.step == .holdingOutHand {
                    #expect(now.child == now.route.secondStop)
                }
                last = now.child
            }
        }
    }
}
