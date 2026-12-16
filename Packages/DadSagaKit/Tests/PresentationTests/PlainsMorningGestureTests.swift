import CoreGraphics
import Domain
import Foundation
@testable import Presentation
import Testing

@MainActor
@Suite("His finger on the Plains' lawn")
struct PlainsMorningGestureTests {
    /// At the start of `step`, played with his finger.
    private func make(
        at step: PlainsMorning.Step, way: PlainsWay = .twoFeet, movesInSteps: Bool = false, random: Int = 0
    ) async -> (PlainsMorningViewModel, PlainsFinger) {
        let sut = PlainsMorningViewModel(
            players: .stub, getMorning: StubPlainsMorning(), last: LastPlainsMorning(), locale: Locale(identifier: "en_US")
        ) { min(random, $0 - 1) }
        sut.movesInSteps = movesInSteps
        await sut.onAppear()
        var finger = PlainsFinger(sut, way: way)
        finger.play { sut.morning.step == step }
        return (sut, finger)
    }

    private static let tick = PlainsFinger.frame

    // MARK: Beside the child

    @Test("Given a finger on the child's feet, body or head, when he keeps it there, then the whole morning goes on",
          arguments: [0.0, 60, 120], [false, true])
    func anywhereOnTheChild(height: Double, movesInSteps: Bool) async {
        for random in 0..<3 {
            var (sut, finger) = await make(at: .grass, movesInSteps: movesInSteps, random: random)
            finger.height = height
            finger.play()
            #expect(sut.morning.step == .bench && finger.seconds < 60)
        }
    }

    @Test("Given a finger held next to the child's body, on either side, when he keeps it there, then the whole morning goes on",
          arguments: [-70.0, -50, 50, 70], [10.0, 60, 100])
    func nextToTheChild(aside: Double, height: Double) async {
        for random in 0..<3 {
            var (sut, finger) = await make(at: .grass, random: random)
            finger.aside = aside
            finger.height = height
            finger.play()
            #expect(sut.morning.step == .bench && finger.seconds < 60, "\(sut.morning.step)")
        }
    }

    @Test("Given Reduce Motion and a finger that follows late, when they walk, then the child never sits down for it",
          arguments: [0.3, 0.6], [10.0, 45, 90, 120])
    func lateFinger(lag: Double, height: Double) async {
        for random in 0..<3 {
            var (sut, finger) = await make(at: .grass, movesInSteps: true, random: random)
            finger.height = height
            finger.lag = lag
            var hasSat = false
            finger.play {
                hasSat = hasSat || sut.morning.isSitting
                return false
            }
            #expect(sut.morning.step == .bench && !hasSat, "\(random)")
        }
    }

    @Test("Given a finger at rest on the picture, when he presses a button, then the button does its act all the same")
    func buttonUnderAFinger() async {
        let (sut, _) = await make(at: .walk(.toFirstFind))
        sut.touchEnded()
        sut.touch(at: CGPoint(x: 10, y: 290))
        sut.act()
        for tick in 0..<60 {
            sut.touch(at: CGPoint(x: 10 + Double(tick % 2), y: 290))
            sut.tick(seconds: Self.tick)
        }
        #expect(abs(sut.morning.progress - 1.0 / 3) < 0.01)
    }

    @Test("Given a finger right on the child, when they walk, then his hand and its line stay beside the child's")
    func twoLines() async {
        var (sut, finger) = await make(at: .walk(.toFirstFind))
        finger.play { sut.morning.step != .walk(.toFirstFind) }
        let dew = sut.trail.dew
        #expect(dew.child.count > 30 && dew.hand.count > 30)
        for hand in dew.hand {
            #expect(dew.child.contains { $0.distance(to: hand) < 0.16 })
        }
        #expect(sut.trail.dew.brushed.contains { !$0.isEmpty })
    }

    @Test("Given his hand on one side, when his finger trembles over the middle, then it stays; when it crosses, it changes")
    func sides() async throws {
        let (sut, _) = await make(at: .walk(.toFirstFind))
        sut.touchEnded()
        let feet = sut.places.point(sut.trail.child)
        func side(_ across: Double) throws -> Double {
            sut.touch(at: CGPoint(x: feet.x + across, y: feet.y - 30))
            sut.changeSides(seconds: 1)
            sut.draw()
            return try #require(sut.picture.hand).x < sut.trail.child.x ? -1 : 1
        }
        #expect(try side(6) == 1)
        #expect(try side(-4) == 1)
        #expect(try side(-25) == -1)
        #expect(try side(4) == -1)
    }

    @Test("Given a walk, when his finger crosses the child, then his hand goes over in a few moments, never in one",
          arguments: [true, false])
    func crossing(byButton: Bool) async throws {
        var (sut, finger) = await make(at: .walk(.toFirstFind), random: 1)
        finger.aside = 30
        var last: Double?, biggest = 0.0, sides: Set<Double> = []
        for _ in 0..<900 where !sut.morning.isDone {
            if byButton {
                if sut.hands.goal == nil { sut.act() }
                sut.tick(seconds: Self.tick)
            } else {
                finger.moment()
                if sut.morning.progress > 0.5 { finger.aside = -30 }
            }
            let across = try #require(sut.picture.hand).x - sut.picture.child.x
            if let last { biggest = max(biggest, abs(across - last)) }
            last = across
            sides.insert(across < 0 ? -1 : 1)
        }
        #expect(sut.morning.isDone && biggest < 0.05, "\(biggest)")
        #expect(sides.count == (byButton ? 1 : 2))
    }

    @Test("Given a walk, when he lifts his finger, then his hand stays where it was and the child waits, looking at it")
    func letGo() async {
        var (sut, finger) = await make(at: .walk(.toFirstFind))
        finger.play { sut.morning.progress > 0.4 }
        #expect(sut.picture.act == .walking(isTogether: true, moves: true))
        let hand = sut.picture.hand, child = sut.picture.child
        sut.touchEnded()
        for _ in 0..<900 { sut.tick(seconds: Self.tick) }
        #expect(sut.picture.act == .walking(isTogether: false, moves: false))
        #expect(sut.picture.hand == hand && sut.picture.child == child)
    }

    @Test("Given a finger far ahead, when the words are read, then the child sits and looks at him, and gets up beside him",
          arguments: PlainsWay.allCases)
    func sits(way: PlainsWay) async throws {
        var (sut, finger) = await make(at: .walk(.toFirstFind), way: way)
        finger.play { sut.morning.progress > 0.1 }
        sut.touch(at: CGPoint(x: 380, y: 250))
        for _ in 0..<30 { sut.tick(seconds: Self.tick) }
        sut.goOn()
        sut.tick(seconds: Self.tick)
        guard case .sitting(let sit) = sut.picture.act else { throw StubError.boom }
        #expect(way != .blanket || sit != .looking)
        #expect(sut.line?.text.hasPrefix("sat") == true && !sut.canAct)
        finger.play { !sut.morning.isSitting }
        #expect(sut.morning.step == .walk(.toFirstFind) && sut.morning.progress < 0.3)
    }

    // MARK: A new touch

    @Test("Given a finger left on the child, when a find begins, then there is no hand and nothing goes on until a new touch")
    func oldTouch() async {
        let (sut, finger) = await make(at: .find(.stick))
        for _ in 0..<300 {
            sut.touch(at: finger.child)
            sut.tick(seconds: Self.tick)
        }
        #expect(sut.picture.act == .playing(.stick, 0) && sut.picture.hand == nil)
        // Back before the next tick.
        sut.touchEnded()
        sut.touch(at: finger.child)
        sut.tick(seconds: Self.tick)
        #expect(sut.morning.progress > 0 && sut.picture.hand != nil)
        // Let go half way, it stays.
        let left = sut.picture
        sut.touchEnded()
        for _ in 0..<300 { sut.tick(seconds: Self.tick) }
        #expect(sut.picture.act == left.act && sut.picture.hand == left.hand)
    }

    // MARK: What moves by itself

    @Test("Given once round, when the child sets off, then its way stays the same wherever his finger goes, and is in the dew")
    func onceRound() async throws {
        var (sut, finger) = await make(at: .walk(.toSecondFind))
        finger.play { sut.morning.isSurprising }
        sut.tick(seconds: Self.tick)
        let marks = sut.trail.dew.child.count
        guard case .onceRound(_, let middle) = sut.picture.act else { throw StubError.boom }
        while sut.morning.isSurprising {
            sut.touch(at: CGPoint(x: 20, y: 290))
            sut.tick(seconds: Self.tick)
            if case .onceRound(_, let now) = sut.picture.act { #expect(now == middle) }
        }
        #expect(sut.trail.dew.child.count > marks + 30)
        #expect(!sut.morning.isSitting)
    }

    @Test("Given the second find and the bench, when time passes, then the hedgehog goes by once at each, and never before")
    func hedgehog() async {
        var (sut, finger) = await make(at: .grass)
        var passes: [PlainsMorning.Step] = [], wasThere = false
        finger.play {
            let isThere = sut.picture.hedgehog != nil
            if isThere, !wasThere { passes.append(sut.morning.step) }
            wasThere = isThere
            return false
        }
        #expect(!wasThere)
        for _ in 0..<600 {
            sut.tick(seconds: Self.tick)
            if sut.picture.hedgehog != nil, !wasThere { passes.append(sut.morning.step) }
            wasThere = sut.picture.hedgehog != nil
        }
        #expect(passes == [.find(sut.morning.finds[1]), .bench] && !wasThere)
    }

    @Test("Given Reduce Motion, when they walk, then the child is drawn in a few places, and never on its way")
    func fewPlaces() async {
        var (sut, finger) = await make(at: .grass, movesInSteps: true)
        var places: [LawnSpot] = []
        finger.play {
            if places.last != sut.picture.child { places.append(sut.picture.child) }
            return false
        }
        #expect(sut.morning.step == .bench)
        #expect((6...16).contains(places.count), "\(places.count)")
        for (one, next) in zip(places, places.dropFirst()) { #expect(one.distance(to: next) > 0.02) }
    }
}
