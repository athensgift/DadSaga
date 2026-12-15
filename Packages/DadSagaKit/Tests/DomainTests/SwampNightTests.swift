import Domain
import Testing

@Suite("SwampNight")
struct SwampNightTests {
    private static let frame = 1.0 / 30

    /// Plays until something happens that `stop` accepts, or `limit` seconds pass; returns everything that happened.
    @discardableResult
    private func play(
        _ night: inout SwampNight, handling: Handling = .still, atMost limit: Double = 300,
        until stop: (SwampNight.Event) -> Bool = { _ in false }
    ) -> (events: [SwampNight.Event], seconds: Double) {
        var events: [SwampNight.Event] = []
        var seconds = 0.0
        while seconds < limit {
            let new = night.advance(seconds: Self.frame, handling: handling)
            seconds += Self.frame
            events += new
            if new.contains(where: stop) { break }
        }
        return (events, seconds)
    }

    @Test(
        "Given a dad who only holds the baby, when the night passes, then it ends in the cot within two minutes",
        arguments: Comfort.allCases
    )
    func untouched(need: Comfort) {
        var night = SwampNight(need: need)
        let (events, seconds) = play(&night) { $0 == .asleep }

        #expect(events == [.settled(found: nil), .drowsy, .asleep])
        #expect(seconds < 120)
        #expect(night.stage == .inCot)
        #expect(night.mood == .asleep)
        #expect(!night.isFound)
    }

    @Test(
        "Given tonight's answer, when he tries it, then the crying stops and he is the one who found it",
        arguments: Comfort.allCases
    )
    func answer(need: Comfort) {
        var night = SwampNight(need: need)
        night.start(need)
        let (events, seconds) = play(&night, handling: .gentle) { $0 == .settled(found: need) }

        #expect(events == [.settled(found: need)])
        #expect(seconds < 13)
        #expect(night.stage == .awake)
        #expect(night.isFound)
    }

    @Test("Given something that isn't the answer, when he tries it, then the baby is calmer and still crying")
    func notTheAnswer() {
        for need in Comfort.allCases {
            for comfort in Comfort.allCases where comfort != need {
                var held = SwampNight(need: need)
                var night = held
                night.start(comfort)
                let (events, seconds) = play(&night, handling: .gentle) { $0 == .tried(comfort) }
                play(&held, atMost: seconds)

                #expect(events == [.tried(comfort)])
                #expect(night.calm > held.calm, "\(comfort) soothes more than holding alone")
                #expect(night.stage == .crying)
                #expect(night.current == nil)
            }
        }
    }

    @Test("Given any two comforts in any order, when the night passes, then it ends in the cot and calm never fell")
    func everyOrder() {
        for need in Comfort.allCases {
            for first in Comfort.allCases {
                for second in Comfort.allCases {
                    for handling in [Handling.gentle, .still, .abrupt] {
                        var night = SwampNight(need: need)
                        var calm = 0.0
                        night.start(first)
                        for frame in 0..<(300 * 30) where night.stage != .inCot {
                            if frame == 150 { night.start(second) }
                            _ = night.advance(seconds: Self.frame, handling: handling)
                            #expect(night.calm >= calm)
                            calm = night.calm
                        }
                        #expect(night.stage == .inCot, "\(need), \(first), \(second), \(handling)")
                    }
                }
            }
        }
    }

    @Test("Given a comfort, when it goes on, then its progress rises from 0, and is 0 once the baby is calm or he only holds it")
    func progress() {
        var night = SwampNight(need: .hug)
        #expect(night.progress == 0)
        night.start(.hug)
        _ = night.advance(seconds: 3, handling: .gentle)
        #expect(night.progress == 0.5)
        _ = night.advance(seconds: 3, handling: .gentle)
        #expect(night.stage == .awake)
        night.start(.song)
        _ = night.advance(seconds: 3, handling: .gentle)
        #expect(night.progress == 0)
    }

    @Test(
        "Given any comfort, when he makes no gesture, then it ends all the same, in twice the time, the nappy in five",
        arguments: Comfort.allCases
    )
    func byItself(comfort: Comfort) {
        var night = SwampNight(need: comfort)
        night.start(comfort)
        var withGesture = night
        let slow = play(&night) { $0 == .settled(found: comfort) }.seconds
        let quick = play(&withGesture, handling: .gentle) { $0 == .settled(found: comfort) }.seconds
        #expect(night.isFound)
        #expect(abs(slow - quick * (comfort == .nappy ? 5 : 2)) < 0.2)
    }

    @Test("Given a nappy, when his finger moves it, then it goes with the finger, and nothing else does")
    func movedNappy() {
        var night = SwampNight(need: .nappy)
        night.start(.hug)
        night.change(by: 0.6)
        #expect(night.progress == 0)
        night.start(.nappy)
        night.change(by: 0.6)
        night.change(by: -0.3)
        #expect(abs(night.progress - 0.6) < 0.001)
        night.change(by: 0.4)
        #expect(night.advance(seconds: Self.frame) == [.settled(found: .nappy)])
    }

    @Test("Given a calm and awake baby, when looking at what he can do, then neither milk nor a nappy is a way to sleep")
    func lulling() {
        var night = SwampNight(need: .hug)
        night.start(.hug)
        play(&night, handling: .gentle) { $0 == .settled(found: .hug) }
        #expect(Comfort.allCases.filter(night.offers) == [.rocking, .song, .hug])
    }

    @Test("Given a dad who keeps changing his mind, when the night passes, then the baby settles all the same")
    func keepsSwitching() {
        for need in Comfort.allCases {
            var night = SwampNight(need: need)
            for frame in 0..<(120 * 30) where night.stage == .crying {
                if frame.isMultiple(of: 60) { night.start(frame.isMultiple(of: 120) ? need : .nappy) }
                _ = night.advance(seconds: Self.frame, handling: .gentle)
            }
            #expect(night.stage != .crying, "\(need)")
        }
    }

    @Test("Given the right first guess, when he goes on lulling, then the night still lasts long enough to be one")
    func twoActs() {
        var night = SwampNight(need: .hug)
        night.start(.hug)
        var seconds = play(&night) { $0 == .settled(found: .hug) }.seconds
        night.start(.song)
        #expect(night.current == .song)
        seconds += play(&night) { $0 == .drowsy }.seconds
        #expect(night.current == nil)
        seconds += play(&night) { $0 == .asleep }.seconds

        #expect(seconds > 25)
        #expect(night.isFound)
    }

    @Test("Given a baby calm and awake, when choosing, then a nappy isn't offered and lulling brings sleep sooner")
    func awake() {
        var night = SwampNight(need: .nappy)
        night.start(.nappy)
        play(&night) { $0 == .settled(found: .nappy) }
        #expect(!night.offers(.nappy))
        night.start(.nappy)
        #expect(night.current == nil)

        var rocked = night
        rocked.start(.rocking)
        let slow = play(&night) { $0 == .drowsy }.seconds
        var resting = rocked
        let quick = play(&rocked, handling: .gentle) { $0 == .drowsy }.seconds
        let halfway = play(&resting, handling: .still) { $0 == .drowsy }.seconds
        #expect(quick < halfway)
        #expect(halfway < slow)
    }

    @Test("Given an abrupt move while rocking, when it goes on, then it says gently once and the rocking waits")
    func abrupt() {
        var night = SwampNight(need: .rocking)
        night.start(.rocking)
        let abrupt = play(&night, handling: .abrupt, atMost: 10)
        #expect(abrupt.events == [.gently])
        #expect(night.stage == .crying)

        let gentle = play(&night, handling: .gentle) { $0 == .settled(found: .rocking) }
        #expect(gentle.events == [.settled(found: .rocking)])
        #expect(gentle.seconds > 7, "nothing was gained by the abrupt move")
    }

    @Test("Given abrupt moves while he only holds the baby, when time passes, then nothing is said about them")
    func abruptWhileHolding() {
        var night = SwampNight(need: .hug)
        #expect(play(&night, handling: .abrupt, atMost: 5).events.isEmpty)
    }

    @Test("Given a baby not drowsy yet, when laying it down, then it stays in his arms; once drowsy it sleeps in the cot")
    func layDown() {
        var night = SwampNight(need: .song)
        #expect(night.layDown().isEmpty)
        #expect(night.stage == .crying)

        play(&night) { $0 == .drowsy }
        #expect(Comfort.allCases.allSatisfy { !night.offers($0) })
        #expect(night.layDown() == [.asleep])
        #expect(night.stage == .inCot)
        #expect(play(&night, atMost: 5).events.isEmpty)
    }

    @Test("Given the last night's need, when picking tonight's, then it is another one")
    func needs() {
        #expect(SwampNight.needs(after: nil) == Comfort.allCases)
        for last in Comfort.allCases {
            #expect(!SwampNight.needs(after: last).contains(last))
            #expect(SwampNight.needs(after: last).count == Comfort.allCases.count - 1)
        }
    }
}
