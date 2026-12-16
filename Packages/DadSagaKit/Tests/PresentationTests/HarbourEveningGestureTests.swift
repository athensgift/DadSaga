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
        for _ in 0..<(60 * 30) where sut.evening.current != .liftOut {
            briskly(sut)
            play(sut, seconds: 1 / 30)
        }
        sut.touchEnded()
        sut.touch(at: CGPoint(x: 195, y: 290))
        sut.touch(at: CGPoint(x: 195, y: 280))
        play(sut, seconds: 1 / 30)
        guard case .seat(.nobody, _, .finger(let hand)) = sut.picture else {
            Issue.record("\(sut.picture)")
            return
        }
        #expect(hand.y < sut.places.atTheSeat.y)
    }

    @Test("Given the rope, when he drags down again and again, then the boat comes in with a tap for each hand")
    func pulls() async {
        let sut = await makeSUT()
        for _ in 0..<8 where sut.evening.current == .pull {
            for step in 0..<10 {
                sut.touch(at: CGPoint(x: 200, y: 100 + Double(step) * 10))
                sut.tick(seconds: 1 / 30)
            }
            sut.touchEnded()
        }
        #expect(sut.evening.current == nil)
        #expect(sut.taps == sut.places.armLengths)
        play(sut, seconds: 1)
        #expect(sut.picture == .crate(pulled: 1, lid: 1))
    }

    @Test("Given the teddy in his hand, when he lets go, then it sits down, once, and leans")
    func lowers() async {
        let sut = await makeSUT()
        start(.seat, sut)
        sut.touch(at: CGPoint(x: 60, y: 40))
        #expect(sut.picture == .seat(.nobody, closed: 0, carried: .finger(CGPoint(x: 60, y: 40))))
        sut.tick(seconds: 1 / 30)
        sut.touchEnded()
        sut.tick(seconds: 1 / 30)
        #expect(sut.picture == .seat(.nobody, closed: 0, carried: .seat))
        let taps = sut.taps
        sut.teddySatDown()
        sut.teddySatDown()
        #expect(sut.taps == taps + 1)
        sut.tick(seconds: 1 / 30)
        #expect(sut.picture == .seat(.teddy(lean: 14), closed: 0, carried: nil))
        sut.teddySatDown()
        sut.tick(seconds: 1 / 30)
        #expect(sut.evening.current == .straighten)
    }

    @Test("Given the buckle, when he slides it and goes on without lifting his finger, then the teddy waits for a new touch")
    func bucklesAndLifts() async {
        let sut = await makeSUT()
        start(.seat, sut)
        play(sut, seconds: 60) { sut.evening.current == .buckle }
        var y = 150.0
        while sut.evening.current == .buckle {
            sut.touch(at: CGPoint(x: 195, y: y))
            sut.tick(seconds: 1 / 30)
            y += 8
        }
        #expect(sut.clicks == 1)
        sut.touch(at: CGPoint(x: 195, y: 20))
        #expect(sut.picture == .seat(.teddy(lean: 0), closed: 1, carried: nil))
        sut.touchEnded()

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

    @Test("Given the gifts, when he takes another than the first, then that one comes; let go nearby, it goes back")
    func takes() async throws {
        let sut = await makeSUT()
        start(.cot, sut)
        let nest = try #require(sut.places.gifts[.nest])
        sut.touch(at: nest)
        #expect(sut.evening.current == .take(.nest))
        sut.touch(at: CGPoint(x: nest.x + 20, y: nest.y))
        #expect(try spot(.nest, sut) == .finger(CGPoint(x: nest.x + 20, y: nest.y)))
        sut.touchEnded()
        sut.tick(seconds: 1 / 30)
        #expect(try spot(.nest, sut) == .cot)

        sut.touch(at: nest)
        sut.touch(at: CGPoint(x: nest.x + 150, y: nest.y - 60))
        sut.touchEnded()
        sut.tick(seconds: 1 / 30)
        #expect(try spot(.nest, sut) == .loft)
        #expect(sut.gullHasNest)
        #expect(sut.evening.current == .take(.duvet) || sut.evening.current == .take(.pillow))
    }

    func spot(_ gift: HarbourGift, _ sut: HarbourEveningViewModel) throws -> HarbourPicture.Spot {
        guard case .cot(let gifts, _, _) = sut.picture else { throw StubError.boom }
        return try #require(gifts.first { $0.gift == gift }).spot
    }

    @Test("Given too quick a hand with the teddy, when it calms, then it said gently, and the line it cut comes back")
    func gently() async {
        let sut = await makeSUT()
        start(.seat, sut)
        for step in 0..<10 {
            sut.touch(at: CGPoint(x: step.isMultiple(of: 2) ? 20 : 370, y: 40))
            sut.tick(seconds: 1 / 30)
        }
        #expect(sut.line?.text.hasPrefix("gently") == true)
        sut.touch(at: CGPoint(x: 195, y: 40))
        play(sut, seconds: 8) { sut.line?.text.hasPrefix("seat.start") == true }
        #expect(sut.line?.text.hasPrefix("seat.start") == true)
    }

    @Test("Given the lamp, when he drags to the right, then the light goes from boat to boat and never back")
    func callsTheBoats() async {
        let sut = await makeSUT()
        start(.lamp, sut)
        var beams: [Double] = []
        for x in stride(from: 10.0, through: 385, by: 4) where sut.evening.current != nil {
            sut.touch(at: CGPoint(x: x, y: 100))
            sut.tick(seconds: 1 / 30)
            if case .lamp(let light) = sut.picture { beams.append(Double(light.answered.count) + light.share) }
        }
        #expect(beams == beams.sorted())
        #expect(sut.picture == .lamp(.init(answered: HarbourHelper.allCases, next: nil, share: 0)))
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
