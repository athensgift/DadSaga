import CoreGraphics
import Domain
import Foundation
import HeroArt
@testable import Presentation
import Testing

/// What his finger can do to the toys, and what it can't (ADR-0144 §5 and §6).
extension WhyNightViewModelTests {
    @Test("Given a thing he picks up, when he lets it go on the rug again, then it isn't an answer and it goes back")
    func putDown() async {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        finger.wait(1)
        let home = sut.table?.place(of: .bucket)
        finger.carry(.bucket, to: CGPoint(x: 250, y: 380))
        finger.wait(2)
        #expect(finger.night.way.isEmpty)
        #expect(sut.table.map { $0.place(of: .bucket).distance(to: home ?? .zero) < 1 } == true)
    }

    @Test("Given a thing in his hand, when the app leaves, then nothing moves, and it goes back to the rug: no answer of his")
    func touchTaken() async {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        guard let table = sut.table else { return }
        finger.drag(table.middle(.teddy), CGPoint(x: 300, y: 200), 0.5)
        #expect(sut.table?.isTouched == true && finger.night.way.isEmpty)
        sut.appIsActive(false)
        #expect(sut.table?.isTouched == false)
        let there = sut.table?.place(of: .teddy)
        finger.wait(5)
        #expect(sut.table?.place(of: .teddy) == there)
        sut.appIsActive(true)
        finger.wait(3)
        #expect(finger.night.way.isEmpty && sut.table?.isTouched == false)
        #expect(sut.table?.items[.teddy]?.place == .rug(1))
    }

    @Test("Given things on the rug, when he only taps on and above them, then none of it is an answer")
    func tapsAnswerNothing() async {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        finger.wait(1)
        for foot in WhyRoom.rug {
            for height in stride(from: 0.0, through: 80, by: 8) {
                sut.touch(at: foot.moved(3, -height))
                finger.wait(0.1)
                sut.touchEnded()
                finger.wait(0.5)
            }
        }
        #expect(finger.night.way.isEmpty)
    }

    @Test("Given a stick that lies by the handle, when he goes on by button or by finger, then the tale comes",
          arguments: [false, true], [262.0, 285, 310, 338])
    func pushesAgain(byButton: Bool, boxAt: Double) async {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        for (index, thing) in [WhyThing.teddy, .musicBox].enumerated() {
            finger.wait(60) { finger.night.step == .why(index) }
            finger.wait(1.5)
            finger.carry(thing, to: CGPoint(x: thing == .teddy ? 240 : boxAt, y: 222))
            finger.wait(1)
            finger.work()
        }
        finger.wait(60) { finger.night.step == .why(2) }
        finger.wait(1.5)
        finger.carry(.stick)
        finger.wait(1)
        #expect(finger.night.pending == .pushHandle)
        if byButton { sut.act() } else { finger.work() }
        finger.wait(6)
        #expect(finger.night.pending == nil)
    }

    @Test("Given a teddy with the bucket on, when the child has taken it off, then it stays off")
    func hatStaysOff() async {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        for (index, thing) in [WhyThing.teddy, .bucket].enumerated() {
            finger.wait(60) { finger.night.step == .why(index) }
            finger.carry(thing)
        }
        finger.wait(60) { finger.night.step == .why(2) }
        sut.askBack()
        finger.wait(60) { finger.night.step == .pillow }
        finger.wait(3)
        #expect(finger.night.step == .pillow && sut.table?.items[.bucket]?.partner == nil)
    }

    @Test("Given a thumb that rubs the whole picture without stopping, when he plays so, then nothing breaks")
    func wildThumb() async {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        var seed = 7
        for _ in 0..<600 {
            seed = (seed * 1_103_515_245 + 12345) % 2_147_483_648
            let goal = CGPoint(x: Double(seed % 452), y: Double(seed / 452 % 460) - 40)
            finger.drag(goal, goal.moved(Double(seed % 90) - 45, 60), 0.1)
            if seed.isMultiple(of: 3) { sut.touchEnded() }
        }
        for thing in WhyThing.allCases {
            let place = sut.table?.place(of: thing) ?? .zero
            #expect(place.x.isFinite && place.y.isFinite && (0...452).contains(place.x))
        }
    }

    /// ADR-0144 §1: nothing is ever on the light or over it.
    @Test("Given a finger on the owl with each thing, when it is held there and let go, then it stays clear of the light")
    func clearOfTheLight() async {
        for (thing, reach) in [(WhyThing.bucket, 30.0), (.teddy, 24)] {
            let sut = await makeSUT()
            let finger = WhyFinger(sut)
            guard let table = sut.table else { return }
            finger.drag(table.middle(thing), CGPoint(x: 418, y: 200), 0.4)
            for _ in 0..<120 {
                finger.wait(WhyFinger.frame)
                #expect((sut.table?.place(of: thing).x ?? .infinity) + reach < WhyRoom.owl.x - 28)
            }
            sut.touchEnded()
            finger.wait(2)
            // Cloth stays farther off than plastic.
            #expect((sut.table?.place(of: thing).x ?? .infinity) <= (thing == .teddy ? 308 : 340))
        }
    }

    /// ADR-0144 §5: nothing is knocked on while somebody wears it.
    @Test("Given the bucket on the teddy's head, when the stick comes, then it stands beside the teddy before any knock",
          arguments: [false, true], [215.0, 305])
    func hatComesOff(byButton: Bool, teddyAt: Double) async {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        for (index, thing) in [WhyThing.teddy, .bucket].enumerated() {
            finger.wait(60) { finger.night.step == .why(index) }
            finger.wait(1.5)
            finger.carry(thing, to: CGPoint(x: teddyAt, y: 222))
        }
        finger.wait(60) { finger.night.step == .why(2) }
        finger.wait(1.5)
        #expect(sut.table?.items[.bucket]?.partner == .teddy)
        func isBeside() -> Bool {
            let teddy = sut.table?.place(of: .teddy) ?? .zero, bucket = sut.table?.place(of: .bucket) ?? .zero
            return sut.table?.items[.bucket]?.partner == nil && teddy.x - bucket.x > 50 && abs(bucket.y - WhyRoom.back) < 9
        }
        if byButton { sut.take(.stick) } else { finger.carry(.stick) }
        finger.wait(3) { sut.clicks > 0 }
        #expect(sut.clicks == 0 || isBeside())
        finger.wait(3)
        #expect(isBeside())
        if byButton { sut.act() } else { finger.work() }
        finger.wait(4)
        #expect(sut.clicks >= 2 && finger.night.pending == nil)
    }
}
