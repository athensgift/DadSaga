import Application
import CoreGraphics
import Domain
import Foundation
@testable import Presentation
import Testing

// MARK: - His gestures

extension HarbourEveningViewModelTests {
    @Test("Given the open straps, when he lifts from low on the picture, then the teddy rises from its seat, not from there")
    func liftsFromBelow() async {
        let sut = await makeSUT()
        start(.seat, sut)
        until(sut) { sut.evening.current == .liftOut }
        sut.touch(at: CGPoint(x: 195, y: 290))
        sut.touch(at: CGPoint(x: 195, y: 280))
        play(sut, seconds: 1 / 30)
        guard case .seat(.nobody, _, .finger(let hand)) = sut.picture else {
            Issue.record("\(sut.picture)")
            return
        }
        #expect(hand.y < sut.places.atTheSeat.y)
        // He lets go half way: it hangs there, and his next touch or the button goes on from there.
        sut.touchEnded()
        play(sut, seconds: 60)
        #expect(sut.picture == .seat(.nobody, closed: 0, carried: .finger(hand)))
        #expect(!sut.evening.isDone)
        sut.act()
        play(sut, seconds: 1)
        #expect(sut.evening.isDone)
        #expect(sut.picture == .seat(.nobody, closed: 0, carried: .finger(sut.places.overTheSeat)))
    }

    @Test("Given the rope or the song, when he presses its button three times at any pace, then it is done, with no fourth press",
          arguments: [1.0 / 120, 1.0 / 60, 1.0 / 30, 0.017, 0.05], [0.1, 0.2, 0.3, 1, 2])
    func threePresses(frame: Double, pause: Double) async {
        let sut = await makeSUT()
        func press() {
            let act = sut.evening.current
            for _ in 0..<3 {
                #expect(!sut.evening.isDone, "\(String(describing: act)): done too soon")
                sut.act()
                for _ in 0..<Int(pause / frame) { sut.tick(seconds: frame) }
            }
            for _ in 0..<Int(1 / frame) { sut.tick(seconds: frame) }
            #expect(sut.evening.isDone, "\(String(describing: act)): \(sut.evening.progress)")
        }
        press()
        start(.song, sut)
        press()
        until(sut) { sut.evening.current == .chorus }
        sut.hands.goal = nil
        press()
    }

    @Test("Given the rope, when he drags down again and again, then the boat comes in with a tap for each hand")
    func pulls() async {
        let sut = await makeSUT()
        for _ in 0..<8 where !sut.evening.isDone {
            for step in 0..<10 {
                sut.touch(at: CGPoint(x: 200, y: 100 + Double(step) * 10))
                sut.tick(seconds: 1 / 30)
            }
            sut.touchEnded()
        }
        #expect(sut.evening.isDone)
        #expect(sut.taps == sut.places.armLengths)
        play(sut, seconds: 1)
        #expect(sut.picture == .crate(pulled: 1, lid: 1))
    }

    @Test("Given the teddy in his hand, when he lets go, then it hangs where it was; at its seat it sits down, once, and leans")
    func lowers() async {
        let sut = await makeSUT()
        start(.seat, sut)
        sut.touch(at: CGPoint(x: 60, y: 40))
        #expect(sut.picture == .seat(.gull, closed: 0, carried: .finger(CGPoint(x: 60, y: 40))))
        sut.touchEnded()
        play(sut, seconds: 60)
        #expect(sut.picture == .seat(.gull, closed: 0, carried: .finger(CGPoint(x: 60, y: 40))))
        sut.touch(at: CGPoint(x: sut.places.atTheSeat.x, y: sut.places.atTheSeat.y - 20))
        sut.tick(seconds: 1 / 30)
        sut.touchEnded()
        sut.tick(seconds: 1 / 30)
        #expect(sut.picture == .seat(.gull, closed: 0, carried: .seat))
        let taps = sut.taps
        sut.teddySatDown()
        sut.teddySatDown()
        #expect(sut.taps == taps + 1)
        sut.tick(seconds: 1 / 30)
        #expect(sut.picture == .seat(.teddy(lean: 14), closed: 0, carried: nil))
        sut.teddySatDown()
        #expect(sut.taps == taps + 1)
        sut.goOn()
        sut.goOn()
        #expect(sut.evening.current == .straighten)
    }

    @Test("Given the buckle, when he slides it and goes on without lifting his finger, then the teddy waits for a new touch")
    func bucklesAndLifts() async {
        let sut = await makeSUT()
        start(.seat, sut)
        until(sut) { sut.evening.current == .buckle }
        sut.hands.goal = nil
        var y = 150.0
        while !sut.evening.isDone {
            sut.touch(at: CGPoint(x: 195, y: y))
            sut.tick(seconds: 1 / 30)
            y += 8
        }
        #expect(sut.clicks == 1)
        sut.touch(at: CGPoint(x: 195, y: 20))
        #expect(sut.picture == .seat(.teddy(lean: 0), closed: 1, carried: nil))
        sut.touchEnded()
        // The buckle's hint, and then the line that waited for it.
        sut.goOn()
        sut.goOn()

        let sitting = sut.over(seatBy: 0)
        sut.touch(at: CGPoint(x: 195, y: 140))
        #expect(sut.picture == .seat(.nobody, closed: 0, carried: .finger(sitting)))
        for y in stride(from: 130.0, through: 60, by: -10) {
            sut.touch(at: CGPoint(x: 195, y: y))
            sut.tick(seconds: 1 / 30)
        }
        #expect(sut.evening.rehearsed == [.seat])
        #expect(sut.picture == .seat(.nobody, closed: 0, carried: .finger(sitting + CGVector(dx: 0, dy: -80))))
        sut.touch(at: CGPoint(x: 150, y: 50))
        #expect(sut.picture == .seat(.nobody, closed: 0, carried: .finger(sitting + CGVector(dx: -45, dy: -90))))
        // He lets go and takes hold again, lower: it stays in the air, and goes on from there.
        sut.touchEnded()
        sut.touch(at: CGPoint(x: 195, y: 290))
        #expect(sut.picture == .seat(.nobody, closed: 0, carried: .finger(sitting + CGVector(dx: -45, dy: -90))))
    }

    @Test("Given the gifts, when he takes another than the first, then that one comes; let go nearby, it stays there")
    func takes() async throws {
        let sut = await makeSUT { $0 / 2 }
        start(.cot, sut)
        #expect(sut.evening.gifts.contains(.nest))
        let nest = try #require(sut.giftPlaces[.nest])
        sut.touch(at: nest)
        #expect(sut.evening.current == .take(.nest))
        sut.touch(at: CGPoint(x: nest.x + 20, y: nest.y))
        #expect(try spot(.nest, sut) == .finger(CGPoint(x: nest.x + 20, y: nest.y)))
        sut.touchEnded()
        sut.tick(seconds: 1 / 30)
        #expect(try spot(.nest, sut) == .finger(CGPoint(x: nest.x + 20, y: nest.y)))

        sut.touch(at: CGPoint(x: nest.x + 20, y: nest.y))
        sut.touch(at: CGPoint(x: nest.x + 150, y: nest.y - 60))
        sut.touchEnded()
        sut.tick(seconds: 1 / 30)
        #expect(try spot(.nest, sut) == .loft)
        #expect(sut.gullHasNest)
        sut.goOn()
        sut.goOn()
        #expect(sut.evening.current != .take(.nest))
    }

    func spot(_ gift: HarbourGift, _ sut: HarbourEveningViewModel) throws -> HarbourPicture.Spot {
        guard case .cot(let gifts, _, _) = sut.picture else { throw StubError.boom }
        return try #require(gifts.first { $0.gift == gift }).spot
    }

    @Test("Given too quick a hand with the teddy, when it calms, then gently came once the line before it was read")
    func gently() async {
        let sut = await makeSUT()
        start(.seat, sut)
        for step in 0..<10 {
            sut.touch(at: CGPoint(x: step.isMultiple(of: 2) ? 20 : 370, y: 40))
            sut.tick(seconds: 1 / 30)
        }
        #expect(sut.line?.text.hasPrefix("seat.gull") == true)
        for step in 0..<300 {
            sut.touch(at: CGPoint(x: step.isMultiple(of: 2) ? 20 : 370, y: 40))
            sut.tick(seconds: 1 / 30)
        }
        #expect(sut.line?.text.hasPrefix("gently") == true)
        #expect(sut.evening.progress == 0)
    }

    @Test("Given the lamp, when he drags to the right, then the light goes from boat to boat and never back")
    func callsTheBoats() async {
        let sut = await makeSUT()
        start(.lamp, sut)
        var beams: [Double] = []
        for _ in HarbourHelper.allCases {
            for x in stride(from: 10.0, through: 385, by: 4) where !sut.evening.isDone {
                sut.touch(at: CGPoint(x: x, y: 100))
                sut.tick(seconds: 1 / 30)
                if case .lamp(let light) = sut.picture { beams.append(Double(light.answered.count) + light.share) }
            }
            #expect(sut.evening.isDone)
            sut.touchEnded()
            if sut.evening.rehearsed.isEmpty { play(sut, seconds: 30) { !sut.evening.isDone } }
        }
        #expect(beams == beams.sorted())
        #expect(sut.picture == .lamp(.init(answered: HarbourHelper.allCases, next: nil, share: 0)))
    }

    @Test("Given a quick stroke, when he lifts his finger and time passes, then the song and the mattress are as he left them")
    func quickStroke() async {
        for (rehearsal, act) in [(Rehearsal.song, HarbourEvening.Act.verse), (.cot, .press)] {
            let sut = await makeSUT()
            start(rehearsal, sut)
            if act == .press { until(sut) { sut.evening.current == .press } }
            sut.hands.goal = nil
            for step in 0..<10 {
                sut.touch(at: CGPoint(x: step.isMultiple(of: 2) ? 20 : 370, y: 150))
                sut.tick(seconds: 1 / 30)
            }
            sut.touchEnded()
            let left = sut.evening.progress
            #expect(left < 1)
            play(sut, seconds: 5)
            #expect(sut.evening.progress == left)
        }
    }

    @Test("Given too quick a lift out of the seat, when his hand is calm or gone, then the teddy is out, where he has it")
    func quickLift() async {
        for letsGo in [false, true] {
            let sut = await makeSUT()
            start(.seat, sut)
            until(sut) { sut.evening.current == .liftOut }
            sut.hands.goal = nil
            for step in 0..<10 {
                sut.touch(at: CGPoint(x: step.isMultiple(of: 2) ? 20 : 370, y: 250))
                sut.tick(seconds: 1 / 30)
            }
            sut.touch(at: CGPoint(x: 20, y: 190))
            sut.tick(seconds: 1 / 30)
            #expect(!sut.evening.isDone)
            if letsGo { sut.touchEnded() }
            let picture = sut.picture
            play(sut, seconds: 3)
            #expect(sut.evening.isDone)
            #expect(sut.picture == picture)
        }
    }

    @Test("Given too quick a hand with the teddy, when he presses the button at once, then all of it is done once it is calm")
    func buttonAfterQuickHand() async {
        let sut = await makeSUT()
        start(.seat, sut)
        for step in 0..<10 {
            sut.touch(at: CGPoint(x: step.isMultiple(of: 2) ? 20 : 370, y: 40))
            sut.tick(seconds: 1 / 30)
        }
        sut.touchEnded()
        sut.act()
        play(sut, seconds: 4)
        #expect(sut.evening.isDone)
    }

    @Test("Given a finger at rest at the sea, when seconds pass, then the phone taps like a heart")
    func heart() async {
        let sut = await makeSUT()
        start(.song, sut)
        sut.enough()
        let taps = sut.taps
        play(sut, seconds: 2)
        #expect(sut.taps == taps)
        sut.touch(at: CGPoint(x: 100, y: 100))
        play(sut, seconds: 2)
        #expect(sut.taps == taps + 4)
    }
}

// MARK: - Home's way in

@MainActor
@Suite("The Harbour's card on home")
struct HarbourInvitationTests {
    @Test("Given a child not born yet, or the Harbour of one who is, when home loads, then it offers the evening")
    func offered() async throws {
        let born = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -2))
        for child in [born, Child(name: "Μπέμπης", birthDay: nil)] {
            let invitation = try #require(try await SwampInvitationTests().invitation(
                child, worldID: HarbourEvening.worldID, span: child.isBorn ? .months(min: 0, max: nil) : .beforeBirth
            ))
            #expect(invitation.title == "Ένα βράδυ στο Λιμάνι")
            guard case .harbourEvening(let player) = invitation.game else { throw StubError.boom }
            #expect(player.isChildBorn == child.isBorn)
        }
    }
}
