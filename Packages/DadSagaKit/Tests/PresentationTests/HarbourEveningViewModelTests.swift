import Application
import CoreGraphics
import Domain
import Foundation
@testable import Presentation
import Testing

@MainActor
@Suite("The Harbour's evening on screen")
struct HarbourEveningViewModelTests {
    let music = FakeMusicPreviewer()
    let last = LastHarbourEvening()

    /// Four gifts, `pillow, duvet, bumper, nest`, and lines that are each pool's first.
    func makeSUT(
        isChildBorn: Bool = false, lullaby: URL? = URL(filePath: "/lullaby.m4a"), random: @escaping (Int) -> Int = { _ in 0 }
    ) async -> HarbourEveningViewModel {
        let sut = HarbourEveningViewModel(
            player: HarbourPlayer(dad: .stub, isChildBorn: isChildBorn), getEvening: StubHarbourEvening(lullaby: lullaby),
            last: last, music: music, locale: Locale(identifier: "en_US"), random: random
        )
        await sut.onAppear()
        return sut
    }

    func scene(_ sut: HarbourEveningViewModel) throws -> HarbourEveningScene {
        guard case .playing(let scene) = sut.state else { throw StubError.boom }
        return scene
    }

    /// Plays `seconds` at 30 frames a second, or until `isDone`, with the picture's own answer when the teddy is let go.
    /// Gives how long it took.
    @discardableResult
    func play(_ sut: HarbourEveningViewModel, seconds: Double, until isDone: () -> Bool = { false }) -> Double {
        var ticks = 0
        while ticks < Int(seconds * 30), !isDone() {
            if case .seat(_, _, carried: .seat) = sut.picture { sut.teddySatDown() }
            sut.tick(seconds: 1 / 30)
            ticks += 1
        }
        return Double(ticks) / 30
    }

    func toChoice(_ sut: HarbourEveningViewModel) {
        play(sut, seconds: 60) { (try? scene(sut).rehearsals.isEmpty) == false }
    }

    func start(_ rehearsal: Rehearsal, _ sut: HarbourEveningViewModel) {
        toChoice(sut)
        sut.choose(rehearsal.rawValue)
    }

    // MARK: The evening

    @Test("Given nobody touches it, when the evening passes, then it ends at the sea, and every line came in its order")
    func untouched() async throws {
        let sut = await makeSUT()
        var said: [String] = []
        let seconds = play(sut, seconds: 400) {
            if let line = sut.line?.text, said.last != line { said.append(line) }
            return !sut.isPlaying && said.last?.hasPrefix("closing") == true
        }
        #expect(said.map { String($0.prefix { $0 != " " }) } == [
            "opening", "crate", "choosing",
            "seat.start", "lower", "straighten", "buckle", "liftOut", "choosing",
            "cot.start", "pillow", "duvet", "bumper", "nest", "press", "turnDown", "choosing",
            "lamp.start", "food", "roughHours", "knowsBabies", "sea", "closing"
        ])
        #expect((150...210).contains(seconds), "\(seconds)")
        let scene = try scene(sut)
        #expect(scene.ending == GameEnding(another: "Another evening", goodNight: "Good night"))
        #expect(scene.help == nil && scene.enough == nil && scene.rehearsals.isEmpty)
        #expect(sut.picture == .sea(isHoldingClose: false))
        #expect(sut.lamps == 4 && sut.clearing == 1)
    }

    /// Hands that never do what the picture asks.
    enum OddHand: CaseIterable { case scribbling, resting, interrupted, heardButtons }

    @Test("Given any odd hand, when the teddy's landing is never told, then the evening still ends", arguments: OddHand.allCases)
    func alwaysEnds(hand: OddHand) async {
        let sut = await makeSUT()
        sut.isHeard = hand == .heardButtons
        sut.takesTime = hand == .heardButtons
        var ticks = 0
        while sut.isPlaying, ticks < 30 * 900 {
            switch hand {
            case .scribbling: sut.touch(at: CGPoint(x: ticks.isMultiple(of: 2) ? 20 : 370, y: 150))
            case .resting: sut.touch(at: CGPoint(x: 195, y: 150))
            case .interrupted:
                sut.touch(at: CGPoint(x: 195, y: 100 + Double(ticks % 40)))
                if ticks % 40 == 20 {
                    sut.appIsActive(false)
                    sut.appIsActive(true)
                }
            case .heardButtons: sut.act()
            }
            sut.tick(seconds: 1 / 30)
            ticks += 1
        }
        #expect(!sut.isPlaying, "\(hand): \(sut.evening.stage)")
    }

    @Test("Given a born child, when the evening opens, then its first line is the other one")
    func openings() async {
        #expect(await makeSUT().line?.text.hasPrefix("opening ") == true)
        #expect(await makeSUT(isChildBorn: true).line?.text.hasPrefix("openingBorn ") == true)
    }

    @Test("Given he has rehearsed nothing yet, then there is no enough; from the first on, it goes straight to the sea")
    func enough() async throws {
        let sut = await makeSUT()
        #expect(try scene(sut).enough == nil)
        start(.cot, sut)
        #expect(try scene(sut).enough == "That's enough for tonight")
        sut.touch(at: CGPoint(x: 100, y: 200))
        sut.enough()
        #expect(sut.line?.text.hasPrefix("sea") == true)
        #expect(sut.picture == .sea(isHoldingClose: true))
        #expect(sut.lamps == 4)
        play(sut, seconds: 11)
        #expect(!sut.isPlaying)
    }

    @Test("Given an evening that ended, when he plays another, or opens the game again, then it isn't the same")
    func another() async {
        let sut = await makeSUT()
        start(.cot, sut)
        let first = sut.evening.gifts
        sut.anotherEvening()
        #expect(Set(sut.evening.gifts) != Set(first))
        #expect(sut.line?.text.hasPrefix("opening") == true)
        #expect(sut.lamps == 0 && sut.clearing == 0)
        let second = sut.evening.gifts
        sut.close()
        #expect(await Set(makeSUT().evening.gifts) != Set(second))
    }

    // MARK: The words

    /// How somebody plays.
    enum Player: CaseIterable { case hand, buttons, nobody }

    @Test("Given any hand, when lines follow each other, then each stays until it can be read, and only a button cuts one",
          arguments: Player.allCases)
    func everyLineCanBeRead(player: Player) async throws {
        for rehearsal in Rehearsal.allCases {
            let sut = await makeSUT()
            start(rehearsal, sut)
            var line = sut.line, age = 0.0
            for _ in 0..<(60 * 30) where sut.evening.stage == .rehearsing(rehearsal) {
                switch player {
                case .hand: briskly(sut)
                case .buttons: sut.act()
                case .nobody: break
                }
                play(sut, seconds: 1 / 30)
                age += 1 / 30
                guard let now = sut.line, let before = line, now.id != before.id else { continue }
                #expect(age >= Double(before.text.count) / 17 - 0.05, "\(player): \(before.text), \(age)")
                (line, age) = (now, 0)
            }
            #expect(sut.evening.rehearsed == [rehearsal])
        }
    }

    @Test("Given a quick hand, when he does three and looks at the sea, then no word of it held him up for long")
    func brisk() async {
        let sut = await makeSUT()
        var rehearsals: [Rehearsal] = [.seat, .cot, .lamp]
        var longestWait = 0.0, wait = 0.0, seconds = 0.0
        while sut.isPlaying, seconds < 300 {
            if sut.evening.stage == .choosing, !rehearsals.isEmpty { sut.choose(rehearsals.removeFirst().rawValue) }
            briskly(sut)
            play(sut, seconds: 1 / 30)
            seconds += 1 / 30
            wait = sut.evening.current == nil && sut.evening.stage != .sea ? wait + 1 / 30 : 0
            longestWait = max(longestWait, wait)
        }
        #expect((35...85).contains(seconds), "\(seconds)")
        #expect(longestWait < 9.5, "\(longestWait)")
    }

    /// One frame of a finger that knows what to do: 12 units a frame, which nobody calls abrupt.
    func briskly(_ sut: HarbourEveningViewModel) {
        let from: CGPoint, way: CGVector
        switch sut.evening.current {
        case nil: return sut.touchEnded()
        case .pull, .buckle, .turnDown: (from, way) = (CGPoint(x: 190, y: 120), CGVector(dx: 0, dy: 12))
        case .lower: (from, way) = (CGPoint(x: 195, y: 20), CGVector(dx: 0, dy: 12))
        case .liftOut: (from, way) = (CGPoint(x: 195, y: 130), CGVector(dx: 0, dy: -12))
        case .take(let gift): (from, way) = ((sut.places.gifts[gift] ?? .zero), CGVector(dx: 10, dy: -8))
        case .press: (from, way) = (CGPoint(x: 150, y: 200), .zero)
        case .call, .straighten, .verse, .chorus: (from, way) = (CGPoint(x: 60, y: 150), CGVector(dx: 5, dy: 0))
        }
        guard let finger = sut.hands.finger, !sut.hands.isSpent else {
            sut.touchEnded()
            return sut.touch(at: from)
        }
        let isFar = abs(finger.place.x - finger.start.x) + abs(finger.place.y - finger.start.y) > 100
        if isFar { sut.touchEnded() } else { sut.touch(at: finger.place + way) }
    }

    @Test("Given the choice, when he listens to the buttons, then he has time for all of them before one is started")
    func listening() async {
        for takesTime in [false, true] {
            let sut = await makeSUT()
            sut.takesTime = takesTime
            toChoice(sut)
            let seconds = play(sut, seconds: 120) { sut.evening.stage != .choosing }
            #expect(takesTime ? (44...46).contains(seconds) : (8.9...9.1).contains(seconds), "\(seconds)")
        }
    }

    // MARK: The song

    @Test("Given the song, when it starts, he leaves and comes back, and it ends, then the music keeps to it")
    func song() async {
        let sut = await makeSUT()
        var started = music.started.makeAsyncIterator()
        var returned = music.returned.makeAsyncIterator()
        start(.song, sut)
        _ = await started.next()
        sut.appIsActive(false)
        _ = await returned.next()
        sut.appIsActive(true)
        _ = await started.next()
        #expect(music.sounding != nil)
        play(sut, seconds: 60) { sut.evening.current == nil }
        _ = await returned.next()
        #expect(music.sounding == nil)
    }
}
