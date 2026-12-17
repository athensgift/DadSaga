import Domain
import Foundation
@testable import Presentation
import Testing

// Nothing of his happens without him, and every line can be read (ADR-0139).
extension SwampNightViewModelTests {
    @Test("Given any comfort just begun or half way, when ten minutes pass and he does nothing, then all is as he left it",
          arguments: [SwampComfort.feed, .nappy, .rock, .sing, .hug], [false, true])
    func nothingByItself(comfort: SwampComfort, isHalfWay: Bool) async throws {
        let sut = await makeSUT()
        start(comfort, sut)
        if isHalfWay { sut.act() }
        play(sut, seconds: 6)
        let before = try shown(sut), progress = sut.night.progress
        #expect((progress > 0) == isHalfWay)
        #expect(try scene(sut).hasNotes == (isHalfWay && comfort == .sing))

        for _ in 0..<1200 { sut.tick(seconds: 0.5) }
        #expect(try shown(sut) == before)
        #expect(sut.night.progress == progress)
        #expect(abs(sut.sway) < 0.01 && sut.pour < 0.01 && !sut.isHeldClose)

        // It goes on from there.
        finish(sut)
        #expect(sut.night.current == nil)
    }

    @Test("Given a phone that sways a little in his hand, or a grip that settles, when time passes, then nothing goes on",
          arguments: [SwampComfort.rock, .feed], [(1.0, 1.0), (1.5, 2), (2, 3)])
    func restingHand(comfort: SwampComfort, sway: (degrees: Double, period: Double)) async {
        let sut = await makeSUT()
        sensor.reading = RockingSample(tilt: 0)
        start(comfort, sut)
        for frame in 0..<(60 * 30) {
            let seconds = Double(frame) / 30
            // From how he held it at the button to how he holds it to read.
            let grip = 12 * min(1, seconds / 0.4)
            sensor.reading = RockingSample(tilt: grip + sway.degrees * sin(seconds * 2 * .pi / sway.period))
            sut.tick(seconds: 1 / 30)
        }
        #expect(sut.night.progress < 0.01)
        #expect(sut.pour < 0.5)
    }

    @Test("Given any hand, however fast, when it plays a night, then every line has its full time, and nothing is offered before",
          arguments: [true, false])
    func fullTime(hasFinger: Bool) async throws {
        let sut = await makeSUT()
        var lineID = sut.line?.id, seconds = 0.0, lines = 1, side = 0.0
        while try scene(sut).ending == nil, lines < 60 {
            let scene = try scene(sut)
            if !scene.comforts.isEmpty || scene.layDown != nil, !(sut.line?.text.hasPrefix("holding") ?? false) {
                #expect(seconds >= 3.9 || !scene.canChoose, "\(sut.line?.text ?? "")")
            }
            for comfort in [SwampComfort.feed, .nappy, .sing, .hug, .rock] where sut.night.current == nil { sut.choose(comfort) }
            if hasFinger {
                side = side == 0 ? 0.02 : 0
                sut.touch(x: 0.3 + side, y: 0.5)
            }
            sut.act()
            sut.layDown()
            if try self.scene(sut).ending != nil { break }
            sut.tick(seconds: 1 / 30)
            seconds += 1 / 30
            if sut.line?.id != lineID {
                #expect(seconds >= 3.9, "before \(sut.line?.text ?? "")")
                lineID = sut.line?.id
                seconds = 0
                lines += 1
            }
        }
        #expect(try self.scene(sut).picture == .inCot)
        #expect(lines < 20)
    }

    @Test("Given words he has read, when he taps their card, then what waits for them comes at once, and only that")
    func goesOn() async throws {
        let sut = await makeSUT()
        #expect(sut.goOnTitle == "Go on")
        #expect(try scene(sut).comforts.isEmpty)
        #expect(try scene(sut).help == GameHelp(hint: "Tap the words to go on.", action: nil))
        sut.choose(.nappy)
        #expect(sut.night.current == nil, "not before the words are read")
        sut.goOn()
        #expect(try scene(sut).comforts.count == 5)
        #expect(sut.line?.text == "opening 1")

        sut.choose(.nappy)
        sut.touch(x: 0.1, y: 0.5)
        sut.touch(x: 1.3, y: 0.5)
        sut.tick(seconds: 1 / 30)
        #expect(sut.nappy == 1)
        #expect(try scene(sut).picture == .changing)
        #expect(try scene(sut).help?.action == nil)
        sut.goOn()
        #expect(sut.line?.text == "nappy.tried 1")
        #expect(try scene(sut).picture == .holding)
        #expect(try scene(sut).comforts.isEmpty)
        sut.goOn()
        #expect(try scene(sut).comforts.count == 5)
    }

    @Test("Given a nappy changed in under a second, when its hint is still new, then it stays its time; the next time it needn't")
    func hintIsRead() async throws {
        let sut = await makeSUT()
        start(.nappy, sut)
        let hint = try #require(try scene(sut).help?.hint)
        slideTheNappy(sut)
        #expect(sut.nappy == 1)
        #expect(try scene(sut).help == GameHelp(hint: hint, action: nil))
        // Its line first, then the hint.
        let time = 4 + max(4, 1 + Double(hint.count) / 12)
        play(sut, seconds: time - 0.5)
        #expect(sut.line?.text == "nappy.during 1")
        #expect(try scene(sut).help?.hint == hint)
        play(sut, seconds: 1)
        #expect(sut.line?.text == "nappy.tried 1")

        sut.goOn()
        sut.choose(.nappy)
        slideTheNappy(sut)
        #expect(try scene(sut).help?.hint == "Tap the words to go on.", "he has read it tonight")
        play(sut, seconds: 4.5)
        #expect(sut.line?.text.hasPrefix("nappy.tried") == true)
    }

    @Test("Given a nappy changed in under a second, when he taps the card, then he goes on from its line and its hint")
    func hintGoesOn() async throws {
        let sut = await makeSUT()
        start(.nappy, sut)
        slideTheNappy(sut)
        sut.goOn()
        #expect(sut.line?.text == "nappy.tried 1")
        #expect(try scene(sut).help?.hint == "Tap the words to go on.")
    }

    private func slideTheNappy(_ sut: SwampNightViewModel) {
        sut.touch(x: 0.1, y: 0.5)
        sut.touch(x: 1.3, y: 0.5)
        sut.touchEnded()
        play(sut, seconds: 0.2)
    }

    @Test("Given a line about only holding the baby, when he chooses at once, then he can, and its words wait for what he reads")
    func asideTakesNothing() async throws {
        let sut = await makeSUT()
        play(sut, seconds: 30) { sut.line?.text == "holding 1" }
        #expect(try scene(sut).comforts.count == 5)
        sut.choose(.hug)
        #expect(try scene(sut).picture == .hugging)
        #expect(sut.line?.text == "holding 1")
        let hint = try #require(try scene(sut).help?.hint)
        play(sut, seconds: 4 + max(4, 1 + Double(hint.count) / 12) - 0.2)
        #expect(sut.line?.text == "holding 1")
        play(sut, seconds: 0.4)
        #expect(sut.line?.text == "hug.during 1")
    }

    @Test("Given two minutes without his hand, when they pass, then the phone may lock, until he does something again")
    func mayLock() async {
        let sut = await makeSUT()
        start(.rock, sut)
        play(sut, seconds: 119)
        #expect(sut.keepsScreenOn)
        play(sut, seconds: 2)
        #expect(!sut.keepsScreenOn)
        sut.touch(x: 0.5, y: 0.5)
        sut.tick(seconds: 1 / 30)
        #expect(sut.keepsScreenOn)
        sut.touchEnded()
        play(sut, seconds: 121)
        #expect(!sut.keepsScreenOn)
        // Tilting the phone is his hand too.
        for frame in 0..<60 {
            sensor.reading = RockingSample(tilt: 10 * sin(Double(frame) / 30 * 2 * .pi / 2.5))
            sut.tick(seconds: 1 / 30)
        }
        #expect(sut.keepsScreenOn)
    }

    /// The line on screen and what stands under it, for a screen that must not change by itself.
    private func shown(_ sut: SwampNightViewModel) throws -> [String] {
        let scene = try scene(sut)
        return [sut.line?.text ?? "", scene.help?.hint ?? "", "\(scene.picture)", "\(scene.comforts.count)", scene.layDown ?? ""]
    }
}
