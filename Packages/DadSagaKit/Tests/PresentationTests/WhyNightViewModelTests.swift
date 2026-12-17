import Application
import CoreGraphics
import Data
import Domain
import Foundation
import HeroArt
@testable import Presentation
import Testing

private let allWays: [[WhyThing]] = [
    [.bucket, .teddy, .musicBox], [.bucket, .teddy, .stick], [.bucket, .musicBox, .teddy], [.bucket, .musicBox, .stick],
    [.teddy, .bucket, .musicBox], [.teddy, .bucket, .stick], [.teddy, .musicBox, .bucket], [.teddy, .musicBox, .stick]
]

/// Played with the real words: what a line is about decides what his hand can do.
@MainActor
@Suite("The Kingdom of Why's night on screen")
struct WhyNightViewModelTests {
    private struct Broken: GetWhyNightUseCase {
        func execute() async throws -> WhyScript { throw StubError.boom }
    }

    private static let script = DefaultGetWhyNightUseCase(scripts: BundledWhyScriptRepository())
    let last = LastWhyNight()

    func makeSUT(
        getNight: any GetWhyNightUseCase = script, language: String = "en_US", random: @escaping (Int) -> Int = { _ in 0 }
    ) async -> WhyNightViewModel {
        let sut = WhyNightViewModel(
            players: .stub, getNight: getNight, last: last, locale: Locale(identifier: language), random: random
        )
        await sut.onAppear()
        return sut
    }

    func scene(_ sut: WhyNightViewModel) throws -> WhyNightScene {
        guard case .playing(let scene) = sut.state else { throw StubError.boom }
        return scene
    }

    // MARK: His finger

    @Test("Given any way, with his finger and on either place of the rug, when he plays it, then every line comes and it ends",
          arguments: allWays, [0, 1])
    func everyWay(way: [WhyThing], swap: Int) async throws {
        let sut = await makeSUT { swap % $0 }
        let finger = WhyFinger(sut)
        finger.play(way)
        #expect(finger.night.way.map(\.thing) == way && finger.night.step == .pillow)
        // The first why, then two lines for each answer but the last, the child's, the owl's and the pillow.
        #expect(sut.line?.id == 9)
        #expect(try scene(sut).ending != nil)
        #expect(try scene(sut).things.isEmpty && scene(sut).askBack == nil)
        #expect(sut.taps > 3)
        #expect((sut.clicks > 1) == (finger.night.way.last?.move == .knock))
    }

    /// ADR-0144 §4.
    @Test("Given a dad who acts while he reads, or reads it all first, when he plays, then the night has its length",
          arguments: allWays, ["el", "en"])
    func length(way: [WhyThing], language: String) async {
        for (readsFirst, expected) in [(false, 40.0...48), (true, 62.0...80)] where readsFirst || way == allWays[0] {
            let sut = await makeSUT(language: language)
            let finger = WhyFinger(sut)
            finger.readsFirst = readsFirst
            finger.play(way)
            // The last line stays, and he reads it.
            let seconds = finger.seconds + finger.reading(sut.line?.text ?? "")
            #expect(expected.contains(seconds), "\(seconds)")
        }
    }

    @Test("Given any moment, when ten minutes pass and he does nothing, then nothing of his moves and no line gives way",
          arguments: allWays)
    func timeAlone(way: [WhyThing]) async {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        for thing in way {
            for hasCarried in [false, true] {
                if hasCarried { finger.carry(thing) }
                finger.wait(20)
                let night = finger.night, line = sut.line
                for _ in 0..<600 { sut.tick(seconds: 1) }
                #expect(finger.night.step == night.step && finger.night.way == night.way && sut.line == line)
                #expect(finger.night.pending == night.pending)
            }
            finger.work()
        }
        finger.wait(60)
        #expect(finger.night.step == .tale(2))
    }

    // MARK: The buttons

    @Test("Given the buttons alone, with and without Reduce Motion, when he presses them, then every way comes to its end",
          arguments: allWays, [false, true])
    func buttons(way: [WhyThing], isResting: Bool) async throws {
        let sut = await makeSUT()
        sut.isResting = isResting
        let finger = WhyFinger(sut)
        for (index, thing) in way.enumerated() {
            finger.wait(60) { finger.night.step == .why(index) }
            #expect(try scene(sut).things.map(\.id).contains(thing))
            sut.take(thing)
            finger.wait(3)
            #expect(finger.night.way.count == index + 1)
            if finger.night.pending != nil {
                #expect(try scene(sut).help?.action != nil)
                sut.act()
                finger.wait(6)
            }
            #expect(finger.night.pending == nil)
        }
        finger.wait(60) { finger.night.step == .tale(2) }
        #expect(try scene(sut).askBack?.isNext == true)
        sut.askBack()
        finger.wait(60) { finger.night.step == .pillow }
        #expect(finger.night.way.map(\.thing) == way && finger.night.step == .pillow)
    }

    @Test("Given the first why, when he looks for a way to ask back, then there is none; from the second on there is")
    func askBack() async throws {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        #expect(try scene(sut).askBack == nil)
        sut.take(.bucket)
        finger.wait(60) { finger.night.step == .why(1) }
        #expect(try scene(sut).askBack?.isNext == false)
        let line = sut.line
        sut.askBack()
        #expect(sut.line != line)
        #expect(try scene(sut).things.isEmpty && scene(sut).askBack == nil)
        finger.wait(60) { finger.night.step == .pillow }
        #expect(try scene(sut).ending != nil)
    }

    // MARK: The words

    @Test("Given words on screen, when he taps the card, then they go on; with nothing done yet they don't")
    func tapsGoOn() async {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        let question = sut.line
        sut.goOn()
        #expect(sut.line == question)
        finger.carry(.bucket)
        finger.wait(3) { sut.line != question }
        let tale = sut.line
        #expect(tale != question && finger.night.step == .tale(0))
        sut.goOn()
        #expect(sut.line != tale && finger.night.step == .why(1))
    }

    @Test("Given either language, when reading what VoiceOver says at every step, then it says what stands where")
    func spoken() async throws {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        #expect(try scene(sut).spoken.contains("On the rug: Bucket and Teddy."))
        sut.take(.bucket)
        finger.wait(60) { finger.night.step == .why(1) }
        #expect(try scene(sut).spoken.contains("In the light: Bucket."))
        sut.askBack()
        #expect(try scene(sut).spoken.contains("reaches over"))
    }

    // MARK: Around it

    @Test("Given another night, when it starts, then everything is new and the rest of the app has last night in memory")
    func anotherNight() async {
        let sut = await makeSUT()
        let finger = WhyFinger(sut)
        finger.play(allWays[0])
        sut.anotherNight()
        #expect(finger.night.step == .why(0) && finger.night.way.isEmpty && last.night != nil)
        sut.close()
        #expect(last.night?.way.isEmpty == true)
    }

    @Test("Given a script that doesn't load, when the screen opens, then it says so and can try again")
    func failure() async {
        let sut = await makeSUT(getNight: Broken())
        guard case .failed(let failure) = sut.state else { return #expect(Bool(false), "no failure") }
        #expect(!failure.message.isEmpty && !failure.retryTitle.isEmpty)
        sut.touch(at: .zero)
        sut.touchEnded()
        sut.tick(seconds: 1)
    }

    @Test("Given a phone left alone, when two minutes pass, then it may lock, and a touch keeps it on again")
    func screenMayLock() async {
        let sut = await makeSUT()
        #expect(sut.keepsScreenOn)
        for _ in 0..<125 { sut.tick(seconds: 1) }
        #expect(!sut.keepsScreenOn)
        sut.touch(at: CGPoint(x: 10, y: 10))
        sut.tick(seconds: 0.03)
        #expect(sut.keepsScreenOn)
    }
}
