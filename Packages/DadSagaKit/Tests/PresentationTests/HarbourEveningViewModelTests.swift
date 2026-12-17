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

    /// Three gifts, `pillow, duvet, bumper`, so the gull is in the car seat, and lines that are each pool's first.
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
        until(sut) { sut.evening.stage == .choosing }
    }

    func start(_ rehearsal: Rehearsal, _ sut: HarbourEveningViewModel) {
        toChoice(sut)
        sut.choose(rehearsal.rawValue)
    }

    /// Plays with the buttons alone, and reads every line.
    func until(_ sut: HarbourEveningViewModel, isDone: () -> Bool) {
        play(sut, seconds: 600) {
            sut.act()
            return isDone()
        }
    }

    // MARK: The evening

    @Test("Given any act or choice, when ten minutes pass and he does nothing, then everything is as he left it")
    func timeAlone() async {
        let sut = await makeSUT()
        var rehearsals: [Rehearsal] = [.seat, .cot, .song]
        while sut.evening.stage != .sea {
            let left = sut.evening
            play(sut, seconds: 60)
            #expect(sut.evening == left)
            let line = sut.line, picture = sut.picture
            for _ in 0..<1200 { sut.tick(seconds: 0.5) }
            #expect(sut.evening == left)
            #expect(sut.line == line && sut.picture == picture)
            if sut.evening.stage == .choosing {
                sut.choose(rehearsals.removeFirst().rawValue)
            } else {
                until(sut) { sut.evening.isDone }
                play(sut, seconds: 60) { !sut.evening.isDone }
            }
        }
    }

    @Test("Given an evening, when he plays it, then every line comes in its order, and the last ones are the sea's")
    func lines() async throws {
        let sut = await makeSUT()
        var rehearsals: [Rehearsal] = [.seat, .cot, .lamp]
        var said: [String] = []
        until(sut) {
            if let line = sut.line?.text, said.last != line { said.append(line) }
            if sut.evening.stage == .choosing { sut.choose(rehearsals.removeFirst().rawValue) }
            return said.last?.hasPrefix("closing") == true
        }
        #expect(said.map { String($0.prefix { $0 != " " }) } == [
            "opening", "crate",
            "seat.gull", "lower", "buckle", "liftOut",
            "cot.start", "pillow", "duvet", "bumper", "press", "turnDown",
            "lamp.start", "food", "roughHours", "knowsBabies", "sea", "closing"
        ])
        let scene = try scene(sut)
        #expect(scene.ending == GameEnding(another: "Another evening", leave: "Good night"))
        #expect(scene.help == nil && scene.enough == nil && scene.rehearsals.isEmpty)
        #expect(sut.picture == .sea)
        #expect(sut.lamps == 4 && sut.clearing == 1)
        let last = sut.line
        play(sut, seconds: 600)
        #expect(sut.line == last)
    }

    @Test("Given two minutes without his hand, when they pass, then the phone may lock, until he does something again")
    func screenStaysOn() async {
        let sut = await makeSUT()
        #expect(sut.keepsScreenOn)
        play(sut, seconds: 119)
        #expect(sut.keepsScreenOn)
        play(sut, seconds: 2)
        #expect(!sut.keepsScreenOn)
        sut.touch(at: CGPoint(x: 100, y: 100))
        play(sut, seconds: 1)
        #expect(sut.keepsScreenOn)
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
        #expect(sut.picture == .sea)
        #expect(sut.lamps == 4)
        #expect(try scene(sut).ending == nil)
        play(sut, seconds: 9)
        #expect(sut.line?.text.hasPrefix("sea") == true, "its hint is new")
        play(sut, seconds: 6)
        #expect(sut.line?.text.hasPrefix("closing") == true)
        #expect(try scene(sut).ending != nil)
        #expect(!sut.keepsScreenOn)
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
    enum Player: CaseIterable { case hand, buttons }

    @Test("Given any hand, however fast, when it plays an evening, then every line has its full time and none is skipped",
          arguments: Player.allCases)
    func everyLineCanBeRead(player: Player) async {
        for first in Rehearsal.allCases {
            let sut = await makeSUT()
            var rehearsals = [first] + Rehearsal.allCases.filter { $0 != first }
            var line = sut.line, age = 0.0, count = 1
            while !sut.isClosing, age < 60 {
                if sut.evening.stage == .choosing { sut.choose(rehearsals.removeFirst().rawValue) }
                switch player {
                case .hand: briskly(sut)
                case .buttons: sut.act()
                }
                play(sut, seconds: 1 / 30)
                age += 1 / 30
                guard let now = sut.line, let before = line, now.id != before.id else { continue }
                #expect(age >= 1 + Double(before.text.count) / 12 - 0.05, "\(player): \(before.text), \(age)")
                (line, age, count) = (now, 0, count + 1)
            }
            let acts = sut.evening.rehearsed.map { [Rehearsal.seat: 4, .cot: 6, .lamp: 4, .song: 3][$0] ?? 0 }
            #expect(count == 2 + acts.reduce(0, +) + 2, "\(player): \(sut.evening.rehearsed)")
        }
    }

    @Test("Given the rope pulled in under a second, when its hint is still new, then it stays its time, or until he taps")
    func hintIsRead() async throws {
        for taps in [false, true] {
            let sut = await makeSUT()
            let opening = sut.line, hint = try #require(try scene(sut).help?.hint)
            sut.act()
            sut.act()
            sut.act()
            play(sut, seconds: 0.9) {
                sut.act()
                return sut.evening.isDone
            }
            #expect(sut.evening.isDone)
            #expect(try scene(sut).help == GameHelp(hint: hint, action: nil))
            if taps {
                sut.goOn()
            } else {
                play(sut, seconds: 1 + Double(opening?.text.count ?? 0) / 12 + max(4, 1 + Double(hint.count) / 12) - 1.2)
                #expect(sut.line == opening)
                #expect(try scene(sut).help?.hint == hint)
                play(sut, seconds: 1.5)
            }
            #expect(sut.line != opening)
            #expect(try scene(sut).help?.hint == "Tap the words to go on.")
        }
    }

    @Test("Given an act that is done, when its words are still new, then nothing comes until he taps the card or has read them")
    func tapsToGoOn() async throws {
        let sut = await makeSUT()
        start(.cot, sut)
        sut.goOn()
        until(sut) { sut.evening.isDone }
        #expect(sut.line?.text.hasPrefix("pillow") == true)
        #expect(try scene(sut).help == GameHelp(hint: "Tap the words to go on.", action: nil))
        play(sut, seconds: 5)
        #expect(sut.evening.current == .take(.pillow))
        sut.goOn()
        #expect(sut.evening.current == .take(.duvet) && !sut.evening.isDone)
        #expect(try scene(sut).help?.action == "Take the next one out")
        #expect(sut.line?.text.hasPrefix("pillow") == true, "it stays until there is another")
    }

    /// One frame of a finger that knows what to do: 12 units a frame, which nobody calls abrupt.
    func briskly(_ sut: HarbourEveningViewModel) {
        let from: CGPoint, way: CGVector
        switch sut.evening.isDone ? nil : sut.evening.current {
        case nil: return sut.touchEnded()
        case .pull, .buckle, .turnDown: (from, way) = (CGPoint(x: 190, y: 120), CGVector(dx: 0, dy: 12))
        case .lower: (from, way) = (CGPoint(x: 195, y: 20), CGVector(dx: 0, dy: 12))
        case .liftOut: (from, way) = (CGPoint(x: 195, y: 130), CGVector(dx: 0, dy: -12))
        case .take(let gift): (from, way) = ((sut.giftPlaces[gift] ?? .zero), CGVector(dx: 10, dy: -8))
        case .press: (from, way) = (CGPoint(x: 150, y: 200), .zero)
        case .call, .straighten, .verse, .chorus: (from, way) = (CGPoint(x: 60, y: 150), CGVector(dx: 5, dy: 0))
        }
        if sut.hands.hasLetGo { return }
        guard let finger = sut.hands.finger, !sut.hands.isSpent else {
            sut.touchEnded()
            return sut.touch(at: from)
        }
        let isFar = abs(finger.place.x - finger.start.x) + abs(finger.place.y - finger.start.y) > 100
        let isAtTheSeat = sut.evening.current == .lower && finger.place.y > sut.places.atTheSeat.y - 12
        if sut.evening.current == .lower ? isAtTheSeat : isFar { sut.touchEnded() } else { sut.touch(at: finger.place + way) }
    }

    // MARK: The song

    @Test("Given the song, when he begins it, he leaves and comes back, and it ends, then the music keeps to it")
    func song() async {
        let sut = await makeSUT()
        var started = music.started.makeAsyncIterator()
        var returned = music.returned.makeAsyncIterator()
        start(.song, sut)
        play(sut, seconds: 5)
        #expect(sut.picture == .waiting && music.sounding == nil, "not a note without him")
        sut.act()
        play(sut, seconds: 1)
        #expect(sut.picture == .singing(gullJoins: false))
        _ = await started.next()
        sut.appIsActive(false)
        _ = await returned.next()
        sut.appIsActive(true)
        _ = await started.next()
        #expect(music.sounding != nil)
        until(sut) { sut.evening.current == .chorus && sut.evening.isDone }
        _ = await returned.next()
        #expect(music.sounding == nil)
    }
}
