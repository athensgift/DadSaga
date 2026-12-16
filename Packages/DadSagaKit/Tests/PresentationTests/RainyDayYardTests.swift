import Application
import CoreGraphics
import Data
import Domain
import Foundation
@testable import Presentation
import Testing

// MARK: - In the yard, and how long it all is

extension RainyDayViewModelTests {
    @Test("Given a tap, when they hop, then the water, the thud and the drops come as they land, and not before")
    func landing() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        hand.play { sut.day.step == .yard }
        let puddle = sut.day.puddles[0]
        hand.tap(hand.point(of: puddle.place))
        hand.wait(0.2)
        guard case .hopping = try yard(sut).pair else { throw StubError.boom }
        #expect(try yard(sut).puddles[0].fill == 1 && sut.clicks == 0 && sut.thrown == nil)
        hand.wait(0.5)
        guard case .splashing = try yard(sut).pair else { throw StubError.boom }
        #expect(try yard(sut).puddles[0].fill < 1 && sut.clicks == 1 && sut.thrown == RainThrow(id: 1, strength: 1))
        #expect(try yard(sut).child == puddle.place)
        hand.wait(1)
        #expect(try yard(sut).pair == .standing)
    }

    @Test("Given a press that is held, when he lets go at three, then the splash is the biggest, and it never goes by itself")
    func longPress() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        hand.play { sut.day.step == .yard }
        let big = try #require(sut.day.puddles.first { $0.size == .big })
        sut.touch(at: hand.point(of: big.place))
        hand.wait(20)
        #expect(sut.day.splashes == 0)
        #expect(try yard(sut).pair == .bending(1))
        sut.touchEnded()
        hand.wait(1)
        #expect(sut.day.splashes == 1 && sut.thrown?.strength == 3)
    }

    @Test("Given the button that counts, when pressed once, then they bend, and go in at three")
    func countingButton() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        hand.play { sut.day.step == .yard }
        sut.bigSplash()
        hand.wait(1)
        guard case .bending = try yard(sut).pair else { throw StubError.boom }
        hand.wait(1.5)
        #expect(sut.day.splashes == 1 && sut.thrown?.strength == 3)
        hand.wait(20)
        #expect(sut.day.splashes == 1)
    }

    @Test("Given a drag, when it crosses the yard, then they follow it, leave prints, and splash once in each puddle on the way")
    func walking() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        hand.play { sut.day.step == .yard }
        let start = try yard(sut).child
        let last = try #require(sut.day.puddles.indices.max {
            sut.day.puddles[$0].place.distance(to: start) < sut.day.puddles[$1].place.distance(to: start)
        })
        let puddle = sut.day.puddles[last]
        sut.touch(at: hand.point(of: start))
        for _ in 0..<300 {
            sut.touch(at: hand.point(of: puddle.place))
            hand.wait(1.0 / 30)
        }
        #expect(sut.day.splashes >= 1 && sut.day.puddles[last].water == puddle.size.rawValue - 1, "once, however long he stays")
        #expect(try yard(sut).prints.count > 1)
        let splashes = sut.day.splashes
        sut.touchEnded()
        hand.wait(2)
        #expect(sut.day.splashes == splashes, "the end of a drag is no tap")
    }

    @Test("Given a thumb that rests on the yard, when a button is pressed, then the button does its work, and the thumb nothing")
    func buttonUnderAThumb() async {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        hand.play { sut.day.step == .yard }
        for press in [sut.bigSplash, sut.act] {
            let splashes = sut.day.splashes
            sut.touch(at: CGPoint(x: 195, y: 240))
            press()
            sut.touch(at: CGPoint(x: 196, y: 241))
            sut.touchEnded()
            sut.touchLost()
            hand.wait(4)
            #expect(sut.day.splashes == splashes + 1)
        }
    }

    @Test("Given a press that has begun to count, when his thumb rolls a little, then it is still a press")
    func rollingThumb() async {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        hand.play { sut.day.step == .yard }
        sut.touch(at: CGPoint(x: 195, y: 240))
        hand.wait(1.5)
        sut.touch(at: CGPoint(x: 215, y: 250))
        sut.touchEnded()
        hand.wait(1)
        #expect(sut.day.splashes == 1 && sut.thrown?.strength == 3)
    }

    @Test("Given a finger that stays down from the porch, when the yard comes, then it leads nobody until it is lifted")
    func fingerFromThePorch() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        hand.play { sut.day.step == .bucket }
        sut.touch(at: hand.place(of: .bucket))
        for _ in 0..<600 where sut.day.step != .yard {
            sut.touch(at: sut.places.child)
            hand.wait(1.0 / 30)
        }
        let start = try yard(sut).child
        for x in [100.0, 200, 300] {
            sut.touch(at: CGPoint(x: x, y: 230))
            hand.wait(0.5)
        }
        #expect(try yard(sut).child == start && sut.day.splashes == 0)
    }

    @Test("Given Reduce Motion, when they hop and when they walk, then they are drawn in few places, and never on the way")
    func reducedMotion() async throws {
        let sut = await makeSUT()
        sut.movesInSteps = true
        var hand = RainHandAtWork(sut)
        hand.play { sut.day.step == .yard }
        var seen = [try yard(sut).child]
        func look() throws { if try yard(sut).child != seen.last { seen.append(try yard(sut).child) } }
        hand.tap(hand.point(of: sut.day.puddles[0].place))
        for _ in 0..<60 {
            hand.wait(1.0 / 30)
            try look()
        }
        #expect(seen == [seen[0], sut.day.puddles[0].place])
        sut.touch(at: CGPoint(x: 60, y: 200))
        for step in 0..<60 {
            sut.touch(at: CGPoint(x: step.isMultiple(of: 2) ? 350 : 349, y: 200))
            hand.wait(1.0 / 30)
            try look()
        }
        #expect(seen.count < 8)
    }

    // MARK: How long it is

    private struct Bundled: GetRainyDayUseCase {
        func execute() async throws -> RainScript { try await BundledRainScriptRepository().fetchScript() }
    }

    @Test("Given the real words and hints, when a first day is played and all is read, then the first puddle is within 40 s",
          arguments: ["el_GR", "en_US"])
    func length(language: String) async {
        var puddles: [Double] = [], ends: [Double] = []
        for draw in 0..<30 {
            for pushes in [false, true] {
                let sut = await makeSUT(script: Bundled(), language: language) { (draw * 7919 + $0 * 104_729) % 1009 % $0 }
                var hand = RainHandAtWork(sut, pushes: pushes)
                hand.play()
                puddles.append(hand.firstPuddle ?? .infinity)
                ends.append(hand.seconds)
            }
        }
        let longest = puddles.max() ?? 0, end = ends.max() ?? 0
        #expect(longest <= 40 && end <= 80, "puddle \(puddles.min() ?? 0) to \(longest), porch \(ends.min() ?? 0) to \(end)")
    }
}
