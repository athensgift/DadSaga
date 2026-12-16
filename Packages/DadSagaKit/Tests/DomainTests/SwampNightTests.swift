import Domain
import Testing

@Suite("SwampNight")
struct SwampNightTests {
    private static let frame = 1.0 / 30

    /// Plays with every word read at once, until something happens that `stop` accepts, or `limit` seconds pass; returns
    /// everything that happened.
    @discardableResult
    private func play(
        _ night: inout SwampNight, handling: Handling = .still, atMost limit: Double = 300,
        until stop: (SwampNight.Event) -> Bool = { _ in false }
    ) -> (events: [SwampNight.Event], seconds: Double) {
        var events: [SwampNight.Event] = []
        var seconds = 0.0
        while seconds < limit {
            let new = [night.advance(seconds: Self.frame, handling: handling), night.goOn()].compactMap(\.self)
            seconds += Self.frame
            events += new
            if new.contains(where: stop) { break }
        }
        return (events, seconds)
    }

    @Test(
        "Given a dad who only holds the baby, when the night passes, then it grows drowsy in his arms, and he lays it down",
        arguments: Comfort.allCases
    )
    func onlyHeld(need: Comfort) {
        var night = SwampNight(need: need)
        let (events, seconds) = play(&night) { $0 == .drowsy }
        #expect(events == [.eased, .eased, .settled(found: nil), .drowsy])
        #expect((90...100).contains(seconds))

        #expect(play(&night, atMost: 600).events.isEmpty, "the cot is his to do")
        #expect(night.stage == .drowsy)
        #expect(night.layDown() == .asleep)
        #expect(night.mood == .asleep)
        #expect(!night.isFound)
    }

    @Test("Given words nobody has read, when any time passes, then the baby calms, but no stage comes")
    func waitsForTheWords() {
        var night = SwampNight(need: .hug)
        for stage in [SwampNight.Stage.crying, .awake, .drowsy] {
            for _ in 0..<(600 * 30) { _ = night.advance(seconds: Self.frame) }
            #expect(night.stage == stage)
            _ = night.goOn()
        }
        #expect(night.calm == 1)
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
        #expect(abs(seconds - SwampNight.seconds(of: need)) < 0.1)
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

    @Test("Given a dad who reads every word, when two comforts weren't the answer, then the baby still cries for a third try")
    func leavesAThirdTry() {
        var night = SwampNight(need: .hug)
        /// The script's average, in Greek, with a moment to choose.
        func reads(seconds: Double) {
            for _ in 0..<Int(seconds * 30) { _ = night.advance(seconds: Self.frame, handling: .gentle) }
        }
        reads(seconds: 11)
        for comfort in [Comfort.nappy, .song] {
            night.start(comfort)
            // Its line and then its hint, new to him.
            reads(seconds: 12)
            #expect(night.goOn() == .tried(comfort))
            reads(seconds: 8)
            #expect(night.goOn() == nil)
        }
        #expect(night.stage == .crying)
    }

    @Test("Given any comfort half way, when he lets go and time passes, then it stays there, and goes on with his hand",
          arguments: Comfort.allCases, [Handling.still, .abrupt])
    func letGo(comfort: Comfort, handling: Handling) {
        for need in Comfort.allCases {
            var night = SwampNight(need: need)
            night.start(comfort)
            play(&night, handling: .gentle, atMost: SwampNight.seconds(of: comfort) / 2)
            let progress = night.progress
            let events = play(&night, handling: handling, atMost: 600).events

            #expect(events == (handling == .abrupt ? [.gently] : []))
            #expect(night.progress == progress)
            #expect(night.current == comfort)
            #expect(night.stage == .crying)
            #expect(play(&night, handling: .gentle, atMost: 10) { _ in true }.events
                == [comfort == need ? .settled(found: comfort) : .tried(comfort)])
        }
    }

    @Test("Given a comfort that is done, when its words aren't read yet, then nothing follows and he can't start another")
    func doneWaits() {
        var night = SwampNight(need: .hug)
        night.start(.hug)
        for _ in 0..<(60 * 30) { _ = night.advance(seconds: Self.frame, handling: .gentle) }
        #expect(night.isDone)
        night.start(.song)
        #expect(night.current == .hug)
        #expect(night.stage == .crying)
        #expect(night.goOn() == .settled(found: .hug))
        #expect(night.goOn() == nil)
    }

    @Test("Given any two comforts in any order, when he does them and holds the baby, then the cot comes and calm never fell")
    func everyOrder() {
        for need in Comfort.allCases {
            for first in Comfort.allCases {
                for second in Comfort.allCases {
                    var night = SwampNight(need: need)
                    var calm = 0.0
                    night.start(first)
                    for frame in 0..<(300 * 30) where night.stage != .drowsy {
                        if frame == 150 { night.start(second) }
                        _ = night.advance(seconds: Self.frame, handling: .gentle)
                        _ = night.goOn()
                        #expect(night.calm >= calm)
                        calm = night.calm
                    }
                    #expect(night.layDown() == .asleep, "\(need), \(first), \(second)")
                }
            }
        }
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
        night.change(by: 0.41)
        #expect(night.isDone)
        #expect(night.goOn() == .settled(found: .nappy))
    }

    @Test("Given a baby calm and awake, when choosing, then neither milk nor a nappy is offered and lulling brings sleep sooner")
    func awake() {
        var night = SwampNight(need: .nappy)
        night.start(.nappy)
        play(&night, handling: .gentle) { $0 == .settled(found: .nappy) }
        #expect(Comfort.allCases.filter(night.offers) == [.rocking, .song, .hug])
        night.start(.nappy)
        #expect(night.current == nil)

        var rocked = night
        rocked.start(.rocking)
        var left = rocked
        let held = play(&night) { $0 == .drowsy }.seconds
        let quick = play(&rocked, handling: .gentle) { $0 == .drowsy }.seconds
        #expect(quick < held)
        #expect(rocked.progress == 0)
        #expect(abs(play(&left) { $0 == .drowsy }.seconds - held) < 0.1, "with no hand at it, it is only held")
    }

    @Test("Given an abrupt move while rocking, when it goes on, then it says gently once and the rocking waits")
    func abrupt() {
        var night = SwampNight(need: .rocking)
        night.start(.rocking)
        #expect(play(&night, handling: .abrupt, atMost: 10).events == [.gently])
        #expect(night.progress == 0)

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
        #expect(night.layDown() == nil)
        #expect(night.stage == .crying)

        play(&night) { $0 == .drowsy }
        #expect(Comfort.allCases.allSatisfy { !night.offers($0) })
        #expect(night.layDown() == .asleep)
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
