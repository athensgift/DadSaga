import Application
import CoreGraphics
import Domain
import Foundation
@testable import Presentation
import Testing

@MainActor
@Suite("The rainy day on screen")
struct RainyDayViewModelTests {
    let last = LastRainyDay()

    func makeSUT(
        script: any GetRainyDayUseCase = StubRainyDay(), language: String = "en_US",
        random: @escaping (Int) -> Int = { _ in 0 }
    ) async -> RainyDayViewModel {
        let sut = RainyDayViewModel(
            players: .stub, getDay: script, last: last, locale: Locale(identifier: language), random: random
        )
        await sut.onAppear()
        return sut
    }

    func scene(_ sut: RainyDayViewModel) throws -> RainyDayScene {
        guard case .playing(let scene) = sut.state else { throw StubError.boom }
        return scene
    }

    func porch(_ sut: RainyDayViewModel) throws -> RainPorch {
        guard case .porch(let porch) = sut.picture else { throw StubError.boom }
        return porch
    }

    func yard(_ sut: RainyDayViewModel) throws -> RainStamping {
        guard case .yard(let yard) = sut.picture else { throw StubError.boom }
        return yard
    }

    // MARK: The day

    @Test("Given any step, when ten minutes pass and he does nothing, then nothing of his happens and no line gives way")
    func timeAlone() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        while sut.day.step != .porch {
            let step = sut.day.step
            hand.wait(60)
            let left = sut.day, line = sut.line, scene = try scene(sut), picture = sut.picture
            for _ in 0..<1200 { sut.tick(seconds: 0.5) }
            #expect(sut.day.step == left.step && sut.line == line && sut.picture == picture, "\(step)")
            #expect(try self.scene(sut) == scene)
            if left.step == .porch { break }
            #expect(scene.help?.action != nil, "\(step) has a way on")
            hand.move()
        }
        #expect(try scene(sut).ending != nil)
    }

    @Test("Given a day, when he only presses the button, then it is played to its end, and each step has its own words")
    func buttons() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut), pressed: [String] = []
        while sut.day.step != .porch, hand.seconds < 400 {
            if let action = try scene(sut).help?.action {
                if pressed.last != action { pressed.append(action) }
                sut.act()
            }
            hand.wait(1.2)
        }
        #expect(sut.day.step == .porch)
        #expect(pressed == ["Hold out both", "Put on a boot", "Hold out both", "Give them the bucket", "Into a puddle"])
    }

    @Test("Given a day that was played, when another starts, also after closing, then it isn't the same")
    func another() async {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        hand.play()
        let first = sut.day
        sut.anotherDay()
        #expect(sut.day.step == .boots && sut.day.yard != first.yard && sut.day.coat != first.coat)
        let second = sut.day
        sut.close()
        let next = await makeSUT()
        #expect(next.day.yard != second.yard && next.day.answer != second.answer)
    }

    @Test("Given words to read and nothing to do, when he taps their card, then what comes next comes")
    func goOn() async throws {
        let sut = await makeSUT()
        sut.act()
        sut.goOn()
        var hand = RainHandAtWork(sut)
        hand.wait(3)
        #expect(sut.day.step == .puttingOn)
        sut.act()
        sut.act()
        hand.wait(0.1)
        #expect(try scene(sut).help == GameHelp(hint: "Tap the words to go on.", action: nil))
        sut.goOn()
        hand.wait(0.1)
        #expect(sut.day.step == .hats)
        for _ in 0..<5 { sut.goOn() }
        hand.wait(5)
        #expect(sut.day.step == .hats && sut.day.offered.isEmpty, "a tap on the words never does his part")
    }

    @Test("Given a script that can't be read, when the game opens, then he can try again")
    func failure() async {
        struct Broken: GetRainyDayUseCase { func execute() async throws -> RainScript { throw StubError.boom } }
        let sut = await makeSUT(script: Broken())
        #expect(sut.state == .failed(LoadFailure(message: "The Land of No failed to load.", retryTitle: "Try again")))
    }

    // MARK: On the porch

    @Test("Given a piece under his finger, when he pushes it onto the child, then the no grows with it and melts after it")
    func theNo() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        let piece = sut.day.toOffer[0], start = hand.place(of: piece)
        sut.touch(at: start)
        sut.touch(at: CGPoint(x: 120, y: 200))
        guard case let .refusing(_, some, _) = try porch(sut).child else { throw StubError.boom }
        sut.touch(at: sut.places.child)
        guard case let .refusing(costume, all, _) = try porch(sut).child else { throw StubError.boom }
        #expect(some > 0 && some < 1 && all == 1)
        #expect(sut.day.offered.isEmpty)
        sut.touchEnded()
        hand.wait(0.1)
        guard case let .refusing(melting, less, _) = try porch(sut).child else { throw StubError.boom }
        #expect(melting == costume && less < 1, "the costume doesn't change while it melts")
        hand.wait(1)
        #expect(try porch(sut).child == .waiting)
    }

    @Test("Given a tap on a piece, when he lifts his finger, then it is in his hand, the same as with a drag")
    func tapOnPiece() async {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        for piece in sut.day.toOffer { hand.tap(hand.place(of: piece)) }
        #expect(sut.day.isAnswering)
    }

    @Test("Given the coat stand, when it hangs the piece on his arm, then his finger has lost it, and can take it off")
    func coatStand() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        // Round the noes until it is this one's turn.
        for _ in 0..<5 where sut.day.refusal != .coatStand {
            hand.drag(from: hand.place(of: sut.day.toOffer[0]), to: sut.places.child, for: 0.5)
            hand.wait(12)
        }
        guard sut.day.refusal == .coatStand else { return }
        let piece = sut.day.toOffer[0]
        hand.drag(from: hand.place(of: piece), to: sut.places.child, for: 0.5)
        #expect(sut.day.onHisArm == piece && sut.day.offered.values.contains(piece) == false)
        hand.drag(from: sut.places.arm, to: sut.places.hand(.left), for: 0.5)
        #expect(sut.day.onHisArm == nil && sut.day.offered[.left] == piece)
    }

    @Test("Given the bucket it looks at, when he holds it out beside the child, then the child takes it")
    func bucketHeldOut() async {
        for place in [RainPlaces.drawn.hand(.left), RainPlaces.drawn.hand(.right), CGPoint(x: 20, y: 20)] {
            let sut = await makeSUT()
            var finger = RainHandAtWork(sut)
            finger.play { sut.day.step == .bucket }
            let home = finger.place(of: .bucket)
            finger.drag(from: home, to: CGPoint(x: home.x - 15, y: home.y))
            #expect(!sut.day.hasBucket)
            sut.touch(at: home)
            sut.touch(at: place)
            sut.touchLost()
            #expect(!sut.day.hasBucket)
            finger.drag(from: home, to: place)
            #expect(sut.day.hasBucket)
        }
    }

    @Test("Given the boots are on, when he touches its feet, then it pulls them back and nothing else changes")
    func feet() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        hand.play { sut.day.step == .hats }
        hand.tap(sut.places.feet)
        #expect(try porch(sut).child == .keepingFeet)
        #expect(try porch(sut).boots == sut.day.chosen)
        hand.wait(15)
        #expect(try porch(sut).child == .waiting && sut.day.step == .hats)
    }

    @Test("Given the system takes his finger away, then what he held goes home and nobody goes into a puddle")
    func touchLost() async throws {
        let sut = await makeSUT()
        var hand = RainHandAtWork(sut)
        sut.touch(at: hand.place(of: sut.day.toOffer[0]))
        sut.touch(at: sut.places.hand(.left))
        sut.touchLost()
        #expect(sut.day.offered.isEmpty)
        hand.play { sut.day.step == .yard }
        sut.touch(at: CGPoint(x: 195, y: 240))
        hand.wait(1)
        sut.appIsActive(false)
        sut.appIsActive(true)
        sut.touchEnded()
        hand.wait(2)
        #expect(sut.day.splashes == 0)
    }
}
