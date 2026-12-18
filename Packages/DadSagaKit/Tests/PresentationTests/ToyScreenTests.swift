import CoreGraphics
import Testing
@testable import WorldToys

@MainActor
@Suite("The screen of any world's toy")
struct ToyScreenTests {
    private let toy = FakeToy()
    private let sut = ToySession()

    @Test("Given a quick pull, when the finger lets go past its last move, then it counts where it let go")
    func quickPull() {
        sut.touch(toy, at: CGPoint(x: 10, y: 10))
        sut.lift(toy, at: CGPoint(x: 10, y: 90))
        // The screen tells of the end of every touch.
        sut.lose(toy)
        #expect(toy.told == [.touch(CGPoint(x: 10, y: 10)), .touch(CGPoint(x: 10, y: 90)), .lift, .lose])
    }

    @Test("Given a finger down, when the app leaves the screen, then it is let go, and nothing comes of it")
    func leaving() {
        sut.begin()
        sut.touch(toy, at: .zero)
        sut.end(toy)
        #expect(toy.told == [.touch(.zero), .lose])
        #expect(!sut.keepsScreenOn)
    }

    @Test("Given two minutes untouched, then the phone may lock; a touch keeps its screen on again")
    func screenOn() {
        sut.begin()
        pass(119)
        #expect(sut.keepsScreenOn)
        pass(2)
        #expect(!sut.keepsScreenOn)
        sut.touch(toy, at: .zero)
        #expect(sut.keepsScreenOn)
    }

    @Test("Given a finger that rests on the toy, when minutes pass, then the screen stays on until two after it lets go")
    func restingFinger() {
        sut.begin()
        sut.touch(toy, at: .zero)
        pass(300)
        #expect(sut.keepsScreenOn)
        sut.lift(toy, at: .zero)
        pass(119)
        #expect(sut.keepsScreenOn)
        pass(2)
        #expect(!sut.keepsScreenOn)
    }

    @Test("Given any time that passes, then the toy is told all of it")
    func time() {
        pass(3)
        #expect(toy.seconds == 3)
    }

    private func pass(_ seconds: Int) {
        for _ in 0..<seconds * 2 { sut.tick(toy, 0.5) }
    }
}

@MainActor
private final class FakeToy: Toy {
    enum Told: Equatable { case touch(CGPoint), lift, lose }

    var tap: (Tap) -> Void = { _ in }
    var isCalm = false
    private(set) var told: [Told] = []
    private(set) var seconds = 0.0

    func touch(at point: CGPoint) { told.append(.touch(point)) }
    func lift() { told.append(.lift) }
    func lose() { told.append(.lose) }
    func tick(_ seconds: Double) { self.seconds += seconds }
}
