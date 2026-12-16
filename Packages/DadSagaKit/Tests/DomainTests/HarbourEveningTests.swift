import Testing
@testable import Domain

@Suite("HarbourEvening")
struct HarbourEveningTests {
    private static let frame = 1.0 / 30

    /// How somebody plays.
    private enum Hand: CaseIterable {
        /// No gesture at all.
        case none
        /// His gesture, with the finger moving what it holds as fast as the pace expects.
        case gentle
        /// A finger that rests on the picture and goes nowhere.
        case resting
        /// Scribbling on the screen, without a stop.
        case abrupt

        var handling: Handling {
            switch self {
            case .none: .still
            case .gentle, .resting: .gentle
            case .abrupt: .abrupt
            }
        }
    }

    private struct Played {
        var events: [HarbourEvening.Event] = []
        var seconds = 0.0
    }

    private static func evening(
        gifts: [HarbourGift] = [.pillow, .nest, .whale, .wedge], ownOrder: [Rehearsal] = Rehearsal.allCases
    ) -> HarbourEvening {
        HarbourEvening(gifts: gifts, ownOrder: ownOrder)
    }

    /// Plays until something happens that `stop` accepts, or `limit` seconds pass.
    @discardableResult
    private func play(
        _ evening: inout HarbourEvening, _ hand: Hand = .none, atMost limit: Double = 600,
        until stop: (HarbourEvening.Event) -> Bool = { $0 == .ended }
    ) -> Played {
        var played = Played()
        while played.seconds < limit {
            if hand == .gentle, let act = evening.current, act.followsFinger {
                // The finger does all but what time does.
                evening.move(by: Self.frame * (1 - HarbourEvening.Pace.inHand) / HarbourEvening.Pace.length(of: act))
            }
            let new = evening.advance(seconds: Self.frame, handling: hand.handling)
            played.seconds += Self.frame
            played.events += new
            if new.contains(where: stop) { break }
        }
        return played
    }

    /// Every order in which three of the four can be picked.
    private static let orders: [[Rehearsal]] = Rehearsal.allCases.flatMap { first in
        Rehearsal.allCases.filter { $0 != first }.flatMap { second in
            Rehearsal.allCases.filter { $0 != first && $0 != second }.map { [first, second, $0] }
        }
    }

    // MARK: Every evening ends

    @Test("Given nobody touches it, when the evening passes, then it ends at the sea in about two and a half minutes")
    func untouched() {
        var evening = Self.evening()
        let played = play(&evening)

        #expect(evening.stage == .ended)
        #expect((140...165).contains(played.seconds), "\(played.seconds)")
        #expect(played.events == [
            .did(.pull), .choosing,
            .began(.seat), .did(.lower), .did(.straighten), .did(.buckle), .did(.liftOut), .choosing,
            .began(.cot), .did(.take(.pillow)), .did(.take(.nest)), .did(.take(.whale)), .did(.take(.wedge)),
            .did(.press), .did(.turnDown), .choosing,
            .began(.lamp), .did(.call(.food)), .did(.call(.roughHours)), .did(.call(.knowsBabies)),
            .sea, .ended
        ])
    }

    @Test("Given any order and any hand, when he does three, then it ends, the fourth undone and every lamp lit")
    func everyOrder() {
        for order in Self.orders {
            for hand in Hand.allCases {
                var evening = Self.evening()
                var seconds = 0.0
                for rehearsal in order {
                    seconds += play(&evening, hand) { $0 == .choosing }.seconds
                    #expect(evening.start(rehearsal) == [.began(rehearsal)])
                }
                let end = play(&evening, hand)
                seconds += end.seconds

                #expect(end.events.last == .ended, "\(order), \(hand)")
                #expect(!end.events.contains(.choosing), "the third is the last")
                #expect(evening.rehearsed == order)
                #expect(evening.lampsLit == HarbourEvening.lampCount)
                if hand == .gentle { #expect((60...85).contains(seconds), "\(order): \(seconds)") }
            }
        }
    }

    @Test("Given any moment from the first rehearsal on, when he says enough, then it goes to the sea and ends the same")
    func enough() {
        for hand in Hand.allCases {
            for order in Self.orders {
                var evening = Self.evening(ownOrder: order + Rehearsal.allCases.filter { !order.contains($0) })
                var hasBegun = false
                while evening.stage != .ended {
                    var stopped = evening
                    let offered = stopped.offersEnough
                    let events = stopped.enough()
                    let isBeforeSea = evening.stage != .sea
                    #expect(offered == (hasBegun && isBeforeSea))
                    #expect(events == (offered ? [.sea] : []))
                    if offered {
                        #expect(stopped.stage == .sea)
                        #expect(stopped.current == nil)
                        #expect(stopped.rehearsed.count < Rehearsal.allCases.count)
                        #expect(stopped.lampsLit == HarbourEvening.lampCount)
                        #expect(play(&stopped, hand).events == [.ended])
                    }
                    let new = play(&evening, hand, atMost: 1) { _ in true }.events
                    hasBegun = hasBegun || new.contains { if case .began = $0 { true } else { false } }
                }
            }
        }
    }

    @Test("Given an evening that ended, when anything more happens, then nothing does")
    func ended() {
        var evening = Self.evening()
        play(&evening)
        let rehearsed = evening.rehearsed
        #expect(evening.advance(seconds: 60, handling: .gentle).isEmpty)
        evening.move(by: 1)
        #expect(Rehearsal.allCases.allSatisfy { evening.start($0).isEmpty })
        #expect(evening.enough().isEmpty)
        #expect(evening.stage == .ended)
        #expect(evening.rehearsed == rehearsed)
    }

    // MARK: His choice

    @Test("Given the crate, when it has come in, then he chooses; one rehearsal at a time, and none of them twice")
    func choosing() {
        var evening = Self.evening()
        #expect(Rehearsal.allCases.allSatisfy { !evening.offers($0) })
        #expect(evening.start(.song).isEmpty)
        #expect(evening.lampsLit == 0)

        play(&evening) { $0 == .choosing }
        #expect(Rehearsal.allCases.allSatisfy(evening.offers))
        _ = evening.start(.song)
        #expect(evening.start(.cot).isEmpty)
        #expect(evening.stage == .rehearsing(.song))

        play(&evening) { $0 == .choosing }
        #expect(Rehearsal.allCases.filter(evening.offers) == [.seat, .cot, .lamp])
        #expect(evening.lampsLit == 1)
    }

    @Test("Given no choice for a while, when it passes, then he starts the first of his own that isn't done")
    func ownChoice() {
        var evening = Self.evening(ownOrder: [.lamp, .song, .cot, .seat])
        play(&evening) { $0 == .choosing }
        _ = evening.start(.lamp)
        play(&evening) { $0 == .choosing }
        let waiting = play(&evening) { $0 == .began(.song) }
        #expect(waiting.events == [.began(.song)])
        #expect((8.9...9.1).contains(waiting.seconds))
    }

    // MARK: His hands

    @Test("Given any act, when he makes no gesture, then it goes on by itself in twice the time")
    func byItself() {
        for rehearsal in Rehearsal.allCases {
            var evening = Self.evening()
            play(&evening) { $0 == .choosing }
            _ = evening.start(rehearsal)
            while let act = evening.current {
                var withGesture = evening
                let slow = play(&evening) { $0 == .did(act) }.seconds
                let quick = play(&withGesture, .gentle) { $0 == .did(act) }.seconds
                #expect(abs(slow - quick * 2) < 0.2, "\(act)")
            }
        }
    }

    @Test("Given the teddy on his finger, when he only dangles it, then it waits for him far longer, and not forever")
    func dangling() {
        var evening = Self.evening()
        play(&evening) { $0 == .choosing }
        _ = evening.start(.seat)
        var held = evening
        let alone = play(&evening) { $0 == .did(.lower) }.seconds
        let dangled = play(&held, .resting) { $0 == .did(.lower) }.seconds
        #expect(dangled > alone * 2)
        #expect(dangled < 30)
    }

    @Test("Given what he holds, when his finger moves it, then it goes with the finger and never back")
    func moved() {
        var evening = Self.evening()
        #expect(evening.progress == 0)
        evening.move(by: 0.6)
        evening.move(by: -0.4)
        #expect(abs(evening.progress - 0.6) < 0.001)
        evening.move(by: 0.5)
        #expect(evening.progress == 1)
        #expect(evening.advance(seconds: Self.frame) == [.did(.pull)])
        #expect(evening.current == nil)
        #expect(evening.progress == 0)
        evening.move(by: 1)
        #expect(evening.advance(seconds: Self.frame).isEmpty, "the picture pauses first")
    }

    @Test("Given too quick a move with the teddy, when it goes on, then it says gently once and the teddy waits")
    func abrupt() {
        var evening = Self.evening()
        play(&evening) { $0 == .choosing }
        _ = evening.start(.seat)
        #expect(play(&evening, .abrupt, atMost: 5).events == [.gently])
        evening.move(by: 1)
        #expect(evening.progress == 0)

        _ = evening.advance(seconds: Self.frame)
        evening.move(by: 1)
        #expect(evening.advance(seconds: Self.frame) == [.did(.lower)])
    }

    @Test("Given the teddy already in place, when that same moment is too quick, then it still waits")
    func abruptAtTheEnd() {
        var evening = Self.evening()
        play(&evening) { $0 == .choosing }
        _ = evening.start(.seat)
        evening.move(by: 1)
        #expect(evening.advance(seconds: Self.frame, handling: .abrupt) == [.gently])
        #expect(evening.advance(seconds: Self.frame) == [.did(.lower)])
    }

    @Test("Given quick moves that stop and start again, when they go on, then the teddy's wait still has an end")
    func abruptInBursts() {
        var evening = Self.evening()
        play(&evening) { $0 == .choosing }
        _ = evening.start(.seat)
        var seconds = 0.0
        while evening.current == .lower, seconds < 120 {
            // Almost as long as it may wait, then one calm moment.
            let isCalm = Int(seconds / Self.frame) % 170 == 169
            _ = evening.advance(seconds: Self.frame, handling: isCalm ? .still : .abrupt)
            seconds += Self.frame
        }
        #expect(evening.current == .straighten)
        #expect(seconds < 20)
    }

    @Test("Given a gift, when he flings it, then nobody minds")
    func flung() {
        var evening = Self.evening()
        play(&evening) { $0 == .choosing }
        _ = evening.start(.cot)
        _ = evening.advance(seconds: Self.frame, handling: .abrupt)
        evening.move(by: 1)
        #expect(evening.advance(seconds: Self.frame, handling: .abrupt) == [.did(.take(.pillow))])
    }

    @Test("Given the gifts, when he reaches for others, then each comes out once, and changing his mind takes no longer")
    func reaches() {
        var evening = Self.evening()
        play(&evening) { $0 == .choosing }
        _ = evening.start(.cot)
        evening.reach(for: .wedge)
        #expect(evening.current == .take(.wedge))
        evening.reach(for: .rabbit)
        #expect(evening.current == .take(.wedge), "it isn't in the cot tonight")

        var taken: [HarbourEvening.Event] = []
        var seconds = 0.0
        while seconds < 60, taken.count < 4 {
            evening.reach(for: evening.current == .take(.whale) ? .nest : .whale)
            taken += evening.advance(seconds: Self.frame)
            seconds += Self.frame
        }
        #expect(Set(taken) == Set(evening.gifts.map { .did(.take($0)) }))
        #expect(abs(seconds - 24) < 0.5, "\(seconds)")
        evening.reach(for: .wedge)
        #expect(evening.current == .press)
    }
}

// MARK: - Never the same evening

extension HarbourEveningTests {
    @Test("Given any chance, when one evening follows another, then they never match, and it starts with what was left")
    func neverTheSame() {
        let chances: [(Int) -> Int] = [{ _ in 0 }, { $0 - 1 }, { $0 / 2 }] + (1...50).map { seed in
            // The same draws every run, so a failure can be seen again.
            { (seed * 7919 + $0 * 104_729) % 1009 % $0 }
        }
        for random in chances {
            var last: HarbourEvening?
            for _ in 0..<6 {
                var evening = HarbourEvening.next(after: last, random: random)
                #expect(Set(evening.gifts).count == 4)
                #expect(Set(evening.ownOrder) == Set(Rehearsal.allCases))
                #expect(evening.ownOrder.count == Rehearsal.allCases.count)
                if let last {
                    #expect(Set(evening.gifts) != Set(last.gifts))
                    #expect(!last.gifts.contains(evening.gifts[0]))
                    #expect(!last.rehearsed.contains(evening.ownOrder[0]))
                }
                play(&evening)
                if let last { #expect(Set(evening.rehearsed) != Set(last.rehearsed)) }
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
