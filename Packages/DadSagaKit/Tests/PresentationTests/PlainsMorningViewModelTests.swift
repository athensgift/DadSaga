import Application
import CoreGraphics
import Data
import Domain
import Foundation
@testable import Presentation
import Testing

@MainActor
@Suite("The Plains' morning on screen")
struct PlainsMorningViewModelTests {
    let last = LastPlainsMorning()

    func makeSUT(
        script: any GetPlainsMorningUseCase = StubPlainsMorning(), language: String = "en_US",
        random: @escaping (Int) -> Int = { _ in 0 }
    ) async -> PlainsMorningViewModel {
        let sut = PlainsMorningViewModel(
            players: .stub, getMorning: script, last: last, locale: Locale(identifier: language), random: random
        )
        await sut.onAppear()
        return sut
    }

    func scene(_ sut: PlainsMorningViewModel) throws -> PlainsMorningScene {
        guard case .playing(let scene) = sut.state else { throw StubError.boom }
        return scene
    }

    func wait(_ sut: PlainsMorningViewModel, _ seconds: Double, until isDone: () -> Bool = { false }) {
        for _ in 0..<Int(seconds * 30) where !isDone() { sut.tick(seconds: PlainsFinger.frame) }
    }

    /// Plays with the buttons alone, each pressed once what it did is over, and gives what was pressed.
    @discardableResult
    func press(_ sut: PlainsMorningViewModel, way: PlainsWay = .blanket, until isDone: () -> Bool) throws -> [String] {
        var pressed: [String] = []
        for _ in 0..<20_000 where !isDone() {
            if !(try scene(sut).ways.isEmpty) { sut.setOff(way.rawValue) }
            if sut.hands.goal == nil, let action = try scene(sut).help?.action {
                pressed.append(action)
                sut.act()
            }
            sut.tick(seconds: PlainsFinger.frame)
        }
        return pressed
    }

    // MARK: The morning

    @Test("Given any moment, when ten minutes pass and he does nothing, then nothing of his moves and no line gives way",
          arguments: PlainsWay.allCases)
    func timeAlone(way: PlainsWay) async throws {
        let sut = await makeSUT()
        while sut.morning.step != .bench {
            wait(sut, 60)
            let left = sut.morning, line = sut.line, scene = try scene(sut)
            for _ in 0..<1200 { sut.tick(seconds: 0.5) }
            #expect(sut.morning == left && sut.line == line)
            #expect(try self.scene(sut) == scene)
            // Every way on is there to press.
            #expect(scene.help?.action != nil || !scene.ways.isEmpty)
            try press(sut, way: way) { sut.morning.isDone || sut.morning.step != left.step }
        }
        let line = sut.line
        for _ in 0..<1200 { sut.tick(seconds: 0.5) }
        #expect(sut.line == line && sut.picture.hedgehog == nil)
    }

    @Test("Given a morning, when he plays it with his finger, then each line comes once, in order, and the closing one stays")
    func lines() async throws {
        let sut = await makeSUT()
        var said: [String] = [], finger = PlainsFinger(sut, way: .twoFeet)
        finger.play {
            if let line = sut.line?.text, said.last != line { said.append(line) }
            return false
        }
        said.append(sut.line?.text ?? "")
        #expect(said.map { String($0.prefix { $0 != " " }) } == [
            "opening", "twoFeet", "stick", "onceRound", "ant", "hand", "closing"
        ])
        let scene = try scene(sut)
        #expect(scene.ending == GameEnding(another: "Another morning", leave: "Have a good day"))
        #expect(scene.help == nil && scene.ways.isEmpty)
        #expect(!sut.keepsScreenOn)
    }

    @Test("Given only the buttons, when he presses them, then each does its own act, and a walk or a find takes three",
          arguments: PlainsWay.allCases)
    func buttons(way: PlainsWay) async throws {
        let sut = await makeSUT()
        let pressed = try press(sut, way: way) { sut.morning.step == .bench }
        func three(_ title: String) -> [String] { [title, title, title] }
        #expect(pressed == ["Check the grass"] + three("Go along") + three("Open your palm") + three("Go along")
            + three("Make a bridge") + ["Take the hand"] + three("Go along") + ["Lift the child up"])
    }

    @Test("Given two mornings, when the second starts, then it isn't the first again, also after closing")
    func another() async {
        let sut = await makeSUT()
        let first = sut.morning
        sut.anotherMorning()
        #expect(Set(sut.morning.finds) != Set(first.finds) && sut.morning.surprise != first.surprise)
        #expect(sut.morning.route != first.route && sut.picture.dew == PlainsPicture.Dew())
        let second = sut.morning
        sut.close()
        let next = await makeSUT()
        #expect(next.morning.surprise != second.surprise && next.morning.route != second.route)
    }

    // MARK: The words

    @Test("Given a line not read yet, when he taps the card, then the next thing comes, and nothing of his is done for him")
    func goOn() async throws {
        let sut = await makeSUT()
        try press(sut) { sut.morning.isDone }
        #expect(try scene(sut).help == GameHelp(hint: "Tap the words to go on.", action: nil))
        sut.goOn()
        #expect(sut.morning.step == .choosing)
        #expect(try scene(sut).help == GameHelp(hint: "How do you set off today?", action: nil))
        for _ in 0..<5 { sut.goOn() }
        #expect(sut.morning.step == .choosing)
        sut.setOff(PlainsWay.twoFeet.rawValue)
        for _ in 0..<5 { sut.goOn() }
        #expect(sut.morning.step == .walk(.toFirstFind) && sut.morning.progress == 0)
    }

    @Test("Given the opening, when he brushes at once, then no hint holds him; if he doesn't, he is told how, and can read it")
    func grassHint() async throws {
        let quick = await makeSUT()
        var finger = PlainsFinger(quick, way: .blanket)
        finger.play { quick.morning.step == .choosing }
        #expect(finger.seconds < 5.8)

        let slow = await makeSUT()
        #expect(try scene(slow).help == GameHelp(hint: nil, action: "Check the grass"))
        wait(slow, 7)
        #expect(try scene(slow).help?.hint == "Stroke the grass with your finger.")
        slow.act()
        wait(slow, 2)
        #expect(slow.morning.isDone && slow.morning.step == .grass, "the hint is still being read")
        wait(slow, 3)
        #expect(slow.morning.step == .choosing)
    }

    // MARK: How long it is

    private struct Bundled: GetPlainsMorningUseCase {
        func execute() async throws -> PlainsScript { try await BundledPlainsScriptRepository().fetchScript() }
    }

    @Test("Given the real words and hints, when a first morning is played and all is read, then the bench comes in 40 to 50 s",
          arguments: ["el_GR", "en_US"])
    func length(language: String) async {
        var times: [Double] = []
        for draw in 0..<18 {
            for way in PlainsWay.allCases {
                let sut = await makeSUT(script: Bundled(), language: language) { draw / ($0 == 6 ? 3 : 1) % $0 }
                var finger = PlainsFinger(sut, way: way)
                finger.play()
                times.append(finger.seconds)
            }
        }
        #expect(times.allSatisfy { $0 > 40 && $0 < 50 }, "from \(times.min() ?? 0) to \(times.max() ?? 0)")
    }
}
