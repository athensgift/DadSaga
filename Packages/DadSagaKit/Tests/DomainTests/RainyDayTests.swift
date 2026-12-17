import Testing
@testable import Domain

@Suite("RainyDay")
struct RainyDayTests {
    private static let frame = 1.0 / 30
    private static let hour = 3600

    /// A day for every draw of chance that matters: each answer, each yard, each first "no".
    private static let days: [RainyDay] = (0..<60).map { seed in
        RainyDay.next(after: nil) { (seed * 7919 + $0 * 104_729) % 1009 % $0 }
    }

    /// How he plays: with the buttons, a hand that pushes first, or a thumb that hammers.
    enum Hand: CaseIterable { case buttons, pushes, hammers }

    private static func move(_ hand: Hand, _ day: inout RainyDay, _ moment: Int) {
        switch hand {
        case .buttons: if moment.isMultiple(of: 40) { day.act() }
        case .pushes:
            guard let piece = day.toOffer.first(where: { !day.offered.values.contains($0) }) else {
                if day.toOffer.isEmpty, moment.isMultiple(of: 7) { day.act() }
                return
            }
            // Ten times at the child before each piece goes to a hand.
            let turn = moment % 200
            if turn < 190 {
                day.carry(piece, near: turn % 19 < 9 ? 1 : 0)
            } else if turn == 190 {
                day.letGo(piece, at: .right)
            } else if turn == 195, day.onHisArm == piece {
                // The child had hung it on him: he takes it off, and holds it out.
                day.carry(piece, near: 0)
                day.letGo(piece, at: .right)
            }
        case .hammers:
            day.act()
            day.splash(at: LawnSpot(x: 0.5, y: 0.1))
        }
    }

    /// To the end, with the words read at once. `each` sees every moment.
    @discardableResult
    private static func play(
        _ day: inout RainyDay, _ hand: Hand, each: (RainyDay) -> Void = { _ in }
    ) -> [RainyDay.Event] {
        var events: [RainyDay.Event] = [], moment = 0
        while day.step != .porch, moment < 20_000 {
            move(hand, &day, moment)
            each(day)
            if let event = day.advance(seconds: frame, isRead: true) { events.append(event) }
            each(day)
            moment += 1
        }
        return events
    }

    /// The day at the start of `step`.
    private static func day(at step: RainyDay.Step, from start: RainyDay = days[0]) -> RainyDay {
        var day = start, found: RainyDay?
        play(&day, .buttons) { if found == nil, $0.step == step { found = $0 } }
        return found ?? day
    }

    // MARK: Every day ends

    @Test("Given any day and any hand, when he plays, then it ends on the porch, in order, with every puddle empty",
          arguments: Hand.allCases)
    func ends(hand: Hand) {
        for start in Self.days {
            var day = start, steps: [RainyDay.Step] = []
            let events = Self.play(&day, hand) { if steps.last != $0.step { steps.append($0.step) } }
            #expect(steps == RainyDay.Step.allCases)
            #expect(day.areAllEmpty && day.hasBucket && day.bootsOn == 2)
            #expect(events.last == .over)
            let always: [RainyDay.Event] = [
                .chose(day.answer), .bootsOn, .refusedHats, .bucketOn, .firstSplash, .goatWet, .goatsTurn
            ]
            for told in always {
                #expect(events.count { $0 == told } == 1)
            }
            // At most two noes have words, and one more thing in the yard.
            #expect(events.count <= 7 + 1 + 2 + 1)
        }
    }

    // MARK: Nothing of his happens without him

    @Test("Given any moment of a day, when an hour passes with no finger, then nothing that is his has moved")
    func alone() {
        var moments: [RainyDay] = [], day = Self.days[3]
        Self.play(&day, .buttons) { if moments.last != $0 { moments.append($0) } }
        for moment in stride(from: 0, to: moments.count, by: 9).map({ moments[$0] }) {
            var left = moment
            for _ in 0..<Self.hour { _ = left.advance(seconds: 1, isRead: true) }
            #expect(left.bootsOn == moment.bootsOn && left.hasBucket == moment.hasBucket)
            #expect(left.splashes <= moment.splashes + 1)
            switch moment.step {
            case .boots where moment.offered.count < 2: #expect(left.step == .boots && left.offered == moment.offered)
            case .puttingOn where moment.bootsOn < 2: #expect(left.step == .puttingOn)
            case .hats where moment.offered.count < 2: #expect(left.step == .hats)
            case .bucket where !moment.hasBucket: #expect(left.step == .bucket)
            case .yard where !left.areAllEmpty: #expect(left.step == .yard)
            default: break
            }
        }
    }

    @Test("Given words he hasn't read, when an hour passes, then the child, the goat and the next thing wait",
          arguments: RainyDay.Step.allCases)
    func unread(step: RainyDay.Step) {
        var day = Self.day(at: step)
        if step == .boots || step == .hats || step == .bucket || step == .puttingOn { day.act(); day.act() }
        for _ in 0..<Self.hour { #expect(day.advance(seconds: 1, isRead: false) == nil) }
        #expect(day.step == step && day.progress == 0)
    }

    // MARK: The one rule of his finger

    @Test("Given a piece pushed onto the child a hundred times, when he lets go, then nothing is on it and nothing is lost")
    func insisting() {
        var day = Self.days[1], seen: Set<RainRefusal> = [], events: [RainyDay.Event] = []
        let piece = day.toOffer[0]
        for _ in 0..<100 {
            day.carry(piece, near: 0.5)
            #expect(day.refusing == 0.5)
            day.carry(piece, near: 1)
            seen.insert(day.refusal)
            for _ in 0..<60 { if let event = day.advance(seconds: Self.frame, isRead: true) { events.append(event) } }
            day.letGo(piece, at: nil)
            #expect(day.refusing == 0)
        }
        #expect(seen == Set(day.refusals) && seen.count == 4)
        #expect(events.count == RainyDay.mostRefusalLines)
        #expect(day.step == .boots && day.bootsOn == 0 && day.offered.isEmpty)
    }

    @Test("Given a \"no\" whose words wait, when he pushes again, then it wears the same costume until they are said")
    func costumeWaits() {
        var day = Self.days[1]
        let first = day.refusal, piece = day.toOffer[0]
        for _ in 0..<5 {
            day.carry(piece, near: 1)
            day.letGo(piece, at: nil)
        }
        #expect(day.refusal == first)
        #expect(day.advance(seconds: Self.frame, isRead: true) == .refused(first))
        day.carry(piece, near: 0)
        #expect(day.refusal != first)
    }

    @Test("Given the coat stand, when he pushes, then the piece hangs on his arm until he takes it off himself")
    func coatStand() throws {
        var day = try #require(Self.days.first { $0.refusals[0] == .coatStand })
        let piece = day.toOffer[0]
        // The same push goes on for as long as his finger is down.
        for near in [1, 1, 0.5, 0.1, 1] {
            day.carry(piece, near: near)
            #expect(day.onHisArm == piece && day.refusing == 1)
        }
        day.letGo(piece, at: .left)
        #expect(day.onHisArm == piece && day.offered.isEmpty)
        day.carry(piece, near: 0.1)
        #expect(day.onHisArm == nil)
        day.letGo(piece, at: .left)
        #expect(day.offered == [.left: piece])
    }

    @Test("Given two pieces let go at the same hand, when the child looks, then each is in a hand of its own")
    func twoHands() {
        var day = Self.days[0]
        day.letGo(day.toOffer[0], at: .left)
        #expect(!day.isAnswering)
        day.letGo(day.toOffer[1], at: .left)
        #expect(day.offered == [.left: day.toOffer[0], .right: day.toOffer[1]] && day.isAnswering)
        // He can still take one back, until it answers.
        day.carry(day.toOffer[0], near: 0)
        #expect(!day.isAnswering)
    }

    @Test("Given the bucket, when he brings it before it is wanted, then it gets a \"no\" like everything else")
    func earlyBucket() {
        var day = Self.days[0]
        day.carry(.bucket, near: 1)
        #expect(day.refusing == 1 && !day.hasBucket)
        day.letGo(.bucket, at: .left)
        #expect(day.offered.isEmpty)
        day = Self.day(at: .bucket)
        day.carry(.bucket, near: 1)
        #expect(day.hasBucket)
    }

    @Test("Given the boots it wears, when he touches them, then it says so once and they stay")
    func keptFeet() {
        var day = Self.day(at: .hats), events: [RainyDay.Event] = []
        for _ in 0..<5 {
            day.touchBoots()
            if let event = day.advance(seconds: Self.frame, isRead: true) { events.append(event) }
        }
        #expect(events == [.keptFeet] && day.bootsOn == 2)
    }

    // MARK: The choice is the child's

    @Test("Given any day, when he offers in either order, side or after any wait, then it chooses the same")
    func choiceIsItsOwn() {
        for start in Self.days {
            let choices = [(0, RainHand.left, 0), (1, .left, 0), (0, .right, 900), (1, .right, 90)].map { first, hand, wait in
                var day = start
                day.letGo(day.toOffer[first], at: hand)
                for _ in 0..<wait { _ = day.advance(seconds: Self.frame, isRead: true) }
                day.letGo(day.toOffer[1 - first], at: hand)
                while day.step == .boots { _ = day.advance(seconds: Self.frame, isRead: true) }
                return day.chosen
            }
            #expect(Set(choices).count == 1)
        }
    }

    @Test("Given many days, when the child chooses, then every pair and every answer comes")
    func everyChoice() {
        #expect(Set(Self.days.map(\.favourite)).count == 3 && Set(Self.days.map(\.answer)).count == 4)
        for day in Self.days {
            #expect(day.pairs.contains(day.favourite) && Set(day.chosen).isSubset(of: day.pairs))
            #expect((Set(day.chosen).count == 2) == (day.answer == .oneOfEach))
        }
    }

    @Test("Given any chance, when one day follows another, then its boots, coat, noes, answer, goat and yard are others")
    func neverTheSame() {
        let chances: [(Int) -> Int] = [{ _ in 0 }, { $0 - 1 }, { $0 / 2 }] + (1...50).map { seed in
            { (seed * 7919 + $0 * 104_729) % 1009 % $0 }
        }
        for random in chances {
            var last = RainyDay.next(after: nil, random: random)
            for _ in 0..<8 {
                let day = RainyDay.next(after: last, random: random)
                #expect(day.pairs != last.pairs && day.coat != last.coat && day.answer != last.answer)
                #expect(day.goat != last.goat && day.yard != last.yard)
                #expect(Set(day.refusals) != Set(last.refusals) && Set(day.refusals).count == 4)
                last = day
            }
        }
    }

    // MARK: The puddles

    @Test("Given a thumb that hammers, when it taps at every frame, then a splash comes about once a second and no more")
    func hammering() {
        for start in Self.days.prefix(12) {
            var day = Self.day(at: .yard, from: start), moments: [Int] = []
            for moment in 0..<3000 where day.step == .yard {
                let before = day.splashes
                day.splash(at: LawnSpot(x: 0.5, y: 0.2))
                _ = day.advance(seconds: Self.frame, isRead: true)
                if day.splashes > before { moments.append(moment) }
            }
            let least = RainyDay.Pace.splash - Self.frame
            #expect(zip(moments, moments.dropFirst()).allSatisfy { Double($1 - $0) * Self.frame >= least })
            #expect(moments.count == day.puddles.map(\.size.rawValue).reduce(0, +))
        }
    }

    @Test("Given taps at one place, when they go in, then the first goes where he shows, and about one in four elsewhere")
    func straying() {
        var strayed = 0, all = 0
        for start in Self.days {
            var day = Self.day(at: .yard, from: start)
            while !day.areAllEmpty {
                let place = LawnSpot(x: 0.2, y: 0.1)
                let nearest = day.puddles.indices.filter { day.puddles[$0].water > 0 }
                    .min { day.puddles[$0].place.distance(to: place) < day.puddles[$1].place.distance(to: place) }
                day.splash(at: place)
                if day.lastPuddle != nearest { strayed += 1 }
                if day.splashes == 1 { #expect(day.lastPuddle == nearest) }
                all += 1
                _ = day.advance(seconds: 2, isRead: true)
            }
        }
        #expect((0.12...0.3).contains(Double(strayed) / Double(all)))
    }

    @Test("Given a long press on a full puddle, when he lets go, then it throws three times the water")
    func together() throws {
        var day = Self.day(at: .yard), events: [RainyDay.Event] = []
        let big = try #require(day.puddles.first { $0.size == .big })
        day.splash(at: big.place, strength: 3)
        #expect(day.strength == 3 && day.puddles.first { $0.size == .big }?.water == 1)
        for _ in 0..<60 { if let event = day.advance(seconds: Self.frame, isRead: true) { events.append(event) } }
        #expect(events == [.firstSplash, .together])
    }
}

// MARK: - With the button

extension RainyDayTests {
    @Test("Given a dad who only presses the button, when they go in, then nobody tells him that he pointed elsewhere")
    func buttonPointsAtNone() {
        for start in Self.days {
            var day = Self.day(at: .yard, from: start)
            for _ in 0..<600 where day.step == .yard {
                day.act()
                #expect(day.advance(seconds: 0.2, isRead: true) != .preferredAnother)
            }
            #expect(day.step != .yard)
        }
    }
}
