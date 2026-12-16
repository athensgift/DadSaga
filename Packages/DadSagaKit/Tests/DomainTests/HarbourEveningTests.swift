import Testing
@testable import Domain

@Suite("HarbourEvening")
struct HarbourEveningTests {
    private static let frame = 1.0 / 30

    /// Does the act his hands are at, as fast as it goes. Gives what happened.
    @discardableResult
    private func doAct(_ evening: inout HarbourEvening) -> [HarbourEvening.Event] {
        evening.move(by: 1)
        return evening.advance(seconds: Self.frame)
    }

    /// Does what is left until he chooses or looks at the sea. Gives what happened.
    @discardableResult
    private func play(_ evening: inout HarbourEvening) -> [HarbourEvening.Event] {
        var events: [HarbourEvening.Event] = []
        while evening.current != nil { events += doAct(&evening) + evening.goOn() }
        return events
    }

    private static func evening(gifts: [HarbourGift] = [.pillow, .nest, .whale, .wedge]) -> HarbourEvening {
        HarbourEvening(gifts: gifts)
    }

    /// At the first act of `rehearsal`.
    private func evening(at rehearsal: Rehearsal) -> HarbourEvening {
        var evening = Self.evening()
        play(&evening)
        _ = evening.start(rehearsal)
        return evening
    }

    /// Every order in which three of the four can be picked.
    private static let orders: [[Rehearsal]] = Rehearsal.allCases.flatMap { first in
        Rehearsal.allCases.filter { $0 != first }.flatMap { second in
            Rehearsal.allCases.filter { $0 != first && $0 != second }.map { [first, second, $0] }
        }
    }

    // MARK: Nothing happens without him

    @Test("Given any moment of an evening, when time passes and he does nothing, then nothing of it changes")
    func timeAlone() {
        var evening = Self.evening()
        var rehearsals: [Rehearsal] = [.song, .cot, .seat]
        var moments = 0
        func waits() {
            var waited = evening
            for _ in 0..<600 { #expect(waited.advance(seconds: 1).isEmpty) }
            #expect(waited == evening, "\(evening.stage), \(String(describing: evening.current))")
            moments += 1
        }
        while evening.stage != .sea {
            if evening.stage == .choosing {
                waits()
                _ = evening.start(rehearsals.removeFirst())
            }
            waits()
            // Let go half way, it stays there.
            evening.move(by: 0.5)
            waits()
            doAct(&evening)
            waits()
            _ = evening.goOn()
        }
        waits()
        #expect(moments == (1 + 2 + 6 + 4) * 3 + 3 + 1)
    }

    @Test("Given any order, when he does three, then each act comes once and it ends, the fourth undone, every lamp lit")
    func everyOrder() {
        for order in Self.orders {
            var evening = Self.evening()
            #expect(play(&evening) == [.did(.pull)])
            for rehearsal in order {
                #expect(evening.stage == .choosing)
                #expect(evening.start(rehearsal) == [.began(rehearsal)])
                let events = play(&evening)
                #expect(Set(events).count == events.count)
                #expect(events.contains(.sea) == (rehearsal == order.last), "the third is the last")
            }
            #expect(evening.stage == .sea)
            #expect(evening.rehearsed == order)
            #expect(evening.lampsLit == HarbourEvening.lampCount)
        }
    }

    @Test("Given an act that is done, when he goes on with it, then it waits for what comes next to be let in")
    func waitsToGoOn() {
        var evening = evening(at: .seat)
        #expect(evening.goOn().isEmpty)
        #expect(doAct(&evening) == [.did(.lower)])
        #expect(evening.isDone && evening.current == .lower && evening.progress == 1)
        evening.move(by: 1)
        #expect(evening.advance(seconds: 1, handling: .gentle).isEmpty)
        #expect(evening.goOn().isEmpty)
        #expect(!evening.isDone && evening.current == .straighten && evening.progress == 0)
    }

    @Test("Given any moment from the first rehearsal on, when he says enough, then it goes to the sea")
    func enough() {
        var evening = Self.evening()
        #expect(!evening.offersEnough && evening.enough().isEmpty)
        play(&evening)
        #expect(!evening.offersEnough && evening.enough().isEmpty)
        _ = evening.start(.cot)
        while evening.stage != .choosing {
            for isDone in [false, true] {
                if isDone { doAct(&evening) }
                var stopped = evening
                #expect(stopped.enough() == [.sea])
                #expect(stopped.stage == .sea && stopped.current == nil)
                #expect(stopped.lampsLit == HarbourEvening.lampCount)
            }
            _ = evening.goOn()
        }
        #expect(evening.offersEnough)
        #expect(evening.enough() == [.sea])
        #expect(Rehearsal.allCases.allSatisfy { evening.start($0).isEmpty })
        #expect(evening.enough().isEmpty && evening.goOn().isEmpty)
        #expect(evening.rehearsed == [.cot])
    }

    @Test("Given the crate, when it has come in, then he chooses; one rehearsal at a time, and none of them twice")
    func choosing() {
        var evening = Self.evening()
        #expect(Rehearsal.allCases.allSatisfy { !evening.offers($0) })
        #expect(evening.start(.song).isEmpty)
        #expect(evening.lampsLit == 0)

        play(&evening)
        #expect(Rehearsal.allCases.allSatisfy(evening.offers))
        _ = evening.start(.song)
        #expect(evening.start(.cot).isEmpty)
        #expect(evening.stage == .rehearsing(.song))

        play(&evening)
        #expect(Rehearsal.allCases.filter(evening.offers) == [.seat, .cot, .lamp])
        #expect(evening.lampsLit == 1)
    }

    // MARK: His hands

    @Test("Given a stroke or a hand that rests, when it goes on, then it takes its seconds; what a finger moves doesn't")
    func strokes() {
        for (rehearsal, seconds) in [(Rehearsal.song, 7.0), (.lamp, nil)] as [(Rehearsal, Double?)] {
            var evening = evening(at: rehearsal)
            var passed = 0.0
            while passed < 20, evening.advance(seconds: Self.frame, handling: .gentle).isEmpty { passed += Self.frame }
            if let seconds { #expect(abs(passed - seconds) < 0.1) } else { #expect(evening.progress == 0) }
        }
    }

    @Test("Given what he holds, when his finger moves it, then it goes with the finger and never back")
    func moved() {
        var evening = Self.evening()
        evening.move(by: 0.6)
        evening.move(by: -0.4)
        #expect(abs(evening.progress - 0.6) < 0.001)
        evening.move(by: 0.5)
        #expect(evening.progress == 1)
        #expect(evening.advance(seconds: Self.frame) == [.did(.pull)])
    }

    @Test("Given too quick a move with the teddy, when it goes on, then it says gently once and waits until it is calm")
    func abrupt() {
        var evening = evening(at: .seat)
        // Also when it was in place in that same moment.
        evening.move(by: 1)
        #expect(evening.advance(seconds: Self.frame, handling: .abrupt) == [.gently])
        for _ in 0..<600 { #expect(evening.advance(seconds: 1, handling: .abrupt).isEmpty) }
        #expect(evening.advance(seconds: Self.frame) == [.did(.lower)])

        _ = evening.goOn()
        #expect(evening.advance(seconds: Self.frame, handling: .abrupt) == [.gently])
        evening.move(by: 1)
        #expect(evening.progress == 0)
    }

    @Test("Given a gift, when he flings it, then nobody minds")
    func flung() {
        var evening = evening(at: .cot)
        _ = evening.advance(seconds: Self.frame, handling: .abrupt)
        evening.move(by: 1)
        #expect(evening.advance(seconds: Self.frame, handling: .abrupt) == [.did(.take(.pillow))])
    }

    @Test("Given the gifts, when he reaches for others, then each comes out once")
    func reaches() {
        var evening = evening(at: .cot)
        evening.reach(for: .wedge)
        #expect(evening.current == .take(.wedge))
        evening.reach(for: .rabbit)
        #expect(evening.current == .take(.wedge), "it isn't in the cot tonight")

        var taken: [HarbourEvening.Event] = []
        while case .take = evening.current {
            evening.reach(for: .whale)
            taken += doAct(&evening)
            evening.reach(for: .nest)
            #expect(taken.last == evening.current.map { .did($0) }, "that one is out already")
            _ = evening.goOn()
        }
        #expect(taken.count == 4)
        #expect(Set(taken) == Set(evening.gifts.map { .did(.take($0)) }))
        evening.reach(for: .wedge)
        #expect(evening.current == .press)
    }

    // MARK: Never the same evening

    @Test("Given any chance, when one evening follows another, then the gifts never match")
    func neverTheSame() {
        let chances: [(Int) -> Int] = [{ _ in 0 }, { $0 - 1 }, { $0 / 2 }] + (1...50).map { seed in
            // The same draws every run, so a failure can be seen again.
            { (seed * 7919 + $0 * 104_729) % 1009 % $0 }
        }
        for random in chances {
            var last: HarbourEvening?
            for _ in 0..<6 {
                let evening = HarbourEvening.next(after: last, random: random)
                #expect(Set(evening.gifts).count == 4)
                if let last { #expect(!last.gifts.contains(evening.gifts[0])) }
                last = evening
            }
        }
    }

    @Test("Given the gull, when looking where it is, then it sits in the car seat only with no nest to move into")
    func gull() {
        #expect(!Self.evening(gifts: [.pillow, .nest, .whale, .wedge]).hasGullInSeat)
        #expect(Self.evening(gifts: [.pillow, .duvet, .whale, .wedge]).hasGullInSeat)
    }
}
