import Application
import Domain
import Foundation
@testable import Presentation
import Testing

@MainActor
@Suite("The Swamp's night on screen")
struct SwampNightViewModelTests {
    let sensor = FakeRockingSensor()
    let music = FakeMusicPreviewer()

    /// A night whose need is `rocking`, the third of the five, and whose lines are each pool's first.
    func makeSUT(
        lullaby: URL? = URL(filePath: "/lullaby.m4a"), locale: String = "en_US",
        random: @escaping (Int) -> Int = { $0 == 5 ? 2 : 0 }
    ) async -> SwampNightViewModel {
        let sut = SwampNightViewModel(
            players: .stub, getNight: StubSwampNight(lullaby: lullaby), sensor: sensor, music: music,
            locale: Locale(identifier: locale), random: random
        )
        await sut.onAppear()
        return sut
    }

    func scene(_ sut: SwampNightViewModel) throws -> SwampNightScene {
        guard case .playing(let scene) = sut.state else { throw StubError.boom }
        return scene
    }

    /// Plays `seconds` at 30 frames a second, or until `isDone`. Gives how long it took.
    @discardableResult
    func play(_ sut: SwampNightViewModel, seconds: Double, until isDone: () -> Bool = { false }) -> Double {
        var ticks = 0
        while ticks < Int(seconds * 30), !isDone() {
            sut.tick(seconds: 1 / 30)
            ticks += 1
        }
        return Double(ticks) / 30
    }

    /// Reads the opening, and starts `comfort`.
    func start(_ comfort: SwampComfort, _ sut: SwampNightViewModel) {
        sut.goOn()
        sut.choose(comfort)
    }

    /// Does all of what he is at with its button, and reads the words, so the baby shows how it took it.
    func finish(_ sut: SwampNightViewModel) {
        for _ in 0..<3 { sut.act() }
        play(sut, seconds: 15) { sut.night.current == nil }
    }

    // MARK: The night

    @Test("Given a dad who only holds the baby, when the night passes, then it settles in his arms, and the cot waits for him")
    func onlyHeld() async throws {
        let sut = await makeSUT()
        var lines = [sut.line?.text]
        #expect(try scene(sut).mood == .crying)
        play(sut, seconds: 200) {
            if sut.line?.text != lines.last { lines.append(sut.line?.text) }
            return false
        }
        #expect(lines == ["opening 1", "holding 1", "holding 2", "awake 1", "drowsy 1"])
        #expect(try scene(sut).layDown == "Into the cot")
        #expect(try scene(sut).picture == .holding)

        sut.layDown()
        let scene = try scene(sut)
        #expect(scene.picture == .inCot)
        #expect(scene.mood == .asleep)
        #expect(scene.comforts.isEmpty && scene.help == nil)
        #expect(scene.ending == GameEnding(another: "Another night", leave: "Good night"))
        #expect(sut.line?.text == "unfoundEndings 1")
        #expect(sut.calm == 1)
        #expect(!sut.keepsScreenOn)
        #expect(sensor.starts == 0)
        sut.goOn()
        play(sut, seconds: 60)
        #expect(sut.line?.text == "unfoundEndings 1", "the last line stays")
    }

    @Test("Given tonight's answer, when he rocks, then the crying stops, and the cot brings the line for a night he solved")
    func found() async throws {
        let sut = await makeSUT()
        start(.rock, sut)
        #expect(sut.line?.text == "rocking.during 1")
        #expect(try scene(sut).help?.action == "Rock once")
        play(sut, seconds: 4.1)
        #expect(try scene(sut).comforts.map(\.isCurrent) == [false, false, true, false, false])
        finish(sut)
        #expect(sut.line?.text == "rocking.answer 1")
        #expect(try scene(sut).mood == .awake)
        sut.goOn()
        #expect(try scene(sut).comforts.map(\.id) == [.rock, .sing, .hug])
        #expect(try scene(sut).help == GameHelp(hint: "Try something, or just hold the baby.", action: nil))

        play(sut, seconds: 40) { (try? scene(sut).layDown) != nil }
        #expect(sut.line?.text == "drowsy 1")
        sut.layDown()
        #expect(try scene(sut).picture == .inCot)
        #expect(sut.line?.text == "foundEndings 1")
    }

    @Test("Given a night that ended, when he plays another, then the baby wants something else and everything starts over")
    func anotherNight() async throws {
        var asked: [Int] = []
        let sut = await makeSUT { count in
            asked.append(count)
            return 0
        }
        #expect(asked.first == 5)
        play(sut, seconds: 150)
        sut.layDown()
        asked = []
        sut.anotherNight()
        #expect(asked.first == 4, "last night's need isn't offered again")
        #expect(sut.calm == 0)
        #expect(try scene(sut).picture == .holding)
        #expect(sut.line?.text == "opening 1")
    }

    @Test("Given a script that can't be read, when the night opens, then it says so and trying again starts it")
    func failure() async throws {
        let getNight = StubSwampNight(lullaby: nil)
        await getNight.gate.fail()
        let sut = SwampNightViewModel(
            players: .stub, getNight: getNight, sensor: sensor, music: music, locale: Locale(identifier: "el_GR")
        )
        await sut.onAppear()
        #expect(sut.state == .failed(LoadFailure(message: "Ο Βάλτος δεν φόρτωσε.", retryTitle: "Δοκίμασε ξανά")))
        await getNight.gate.recover()
        await sut.onAppear()
        #expect(try scene(sut).mood == .crying)
    }

    // MARK: The song

    @Test("Given the song, when he leaves and comes back, then it plays from his first note, and again when he is back")
    func songComesBack() async {
        let sut = await makeSUT()
        var started = music.started.makeAsyncIterator()
        var returned = music.returned.makeAsyncIterator()
        start(.sing, sut)
        play(sut, seconds: 1)
        #expect(music.played.isEmpty, "nothing sounds before his first note")
        sut.act()
        play(sut, seconds: 1)
        _ = await started.next()
        sut.appIsActive(false)
        _ = await returned.next()
        #expect(music.sounding == nil)
        sut.appIsActive(true)
        _ = await started.next()
        #expect(music.sounding != nil)
        sut.close()
        _ = await returned.next()
    }

    @Test("Given the lullaby, when he does something else, finishes or leaves, then it stops")
    func songStops() async {
        var started = music.started.makeAsyncIterator()
        var returned = music.returned.makeAsyncIterator()
        let leaving: [@MainActor (SwampNightViewModel) -> Void] = [
            {
                $0.goOn()
                $0.choose(.hug)
            },
            { self.finish($0) }, { $0.close() }
        ]
        for leave in leaving {
            let sut = await makeSUT()
            start(.sing, sut)
            sut.act()
            play(sut, seconds: 1)
            _ = await started.next()
            #expect(music.sounding != nil)
            leave(sut)
            _ = await returned.next()
            #expect(music.sounding == nil)
        }
    }

    @Test("Given no lullaby, when he sings, then the step works the same")
    func noLullaby() async {
        let sut = await makeSUT(lullaby: nil)
        start(.sing, sut)
        finish(sut)
        #expect(sut.line?.text == "song.tried 1")
        #expect(music.played.isEmpty)
    }
}

// MARK: - Home's way in

@MainActor
@Suite("The games' cards on home")
struct GameInvitationTests {
    func invitation(
        _ child: Child, worldID: String = SwampNight.worldID, span: WorldSpan = .months(min: 0, max: nil), onMap: Bool = false
    ) async throws -> GameInvitation? {
        let text = LocalizedText(el: "x", en: "x")
        let stub = HeroStub.catalog
        let catalog = ContentCatalog(
            worlds: [World(id: worldID, order: 1, title: text, tagline: text, span: span)],
            quests: [], bosses: [], firsts: stub.firsts, heroClasses: stub.heroClasses
        )
        let profile = PlayerProfile(children: [child], heroClassID: "h-cool")
        let home = makeHomeViewModel(
            profile: profile, progress: FakeProgress(), catalog: catalog,
            adventure: { child in
                Adventure(
                    for: child, family: FamilyFacts(profile: profile, child: child), catalog: catalog,
                    on: CalendarDay(HeroStub.today, in: .gmt)
                )
            }
        )
        await home.onAppear()
        if onMap { await home.showWorld(id: worldID) }
        guard case .loaded(let content) = home.state else { throw StubError.boom }
        if child.isBorn { #expect(content.worldTitle == "x") }
        return content.gameInvitation
    }

    @Test("Given a born child of any age and the Swamp, when home loads, then it offers the night with that child")
    func offered() async throws {
        for months in [0, 7, 40] {
            let child = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -months))
            let invitation = try #require(try await invitation(child))
            #expect(invitation.title == "Μια νύχτα στον Βάλτο")
            #expect(invitation.game.swampPlayers?.child.id == child.id)
        }
    }

    @Test("Given another world, or a child not born yet, when home loads, then there is no card")
    func notOffered() async throws {
        let born = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -2))
        #expect(try await invitation(born, worldID: "w3-why") == nil)
        #expect(try await invitation(Child(name: "Μπέμπης", birthDay: nil)) == nil)
    }
}

extension GameInvitationTests {
    @Test("Given the Plains, when home loads, then a child of 9 months or more has the morning; a younger one has no card")
    func plains() async throws {
        func invitation(months: Int) async throws -> GameInvitation? {
            let child = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -months))
            return try await self.invitation(child, worldID: PlainsMorning.worldID, span: .months(min: 9, max: 23), onMap: true)
        }
        for months in [9, 14, 40] {
            let invitation = try #require(try await invitation(months: months))
            #expect(invitation.title == "Πού πάμε, αρχηγέ;")
            guard case .plainsMorning = invitation.game else { throw StubError.boom }
        }
        #expect(try await invitation(months: 8) == nil)
    }

    @Test("Given the Land of No, when home loads, then a child of 2 or more has the rainy day; a younger one has no card")
    func landOfNo() async throws {
        func invitation(months: Int) async throws -> GameInvitation? {
            let child = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -months))
            return try await self.invitation(child, worldID: RainyDay.worldID, span: .months(min: 24, max: 41), onMap: true)
        }
        for months in [24, 30, 50] {
            let invitation = try #require(try await invitation(months: months))
            #expect(invitation.title == "Πάμε για λακκούβες")
            guard case .rainyDay = invitation.game else { throw StubError.boom }
        }
        #expect(try await invitation(months: 23) == nil)
    }

    @Test("Given the Kingdom of Why, when home loads, then a child of 42 months or more has the night; a younger one has no card")
    func why() async throws {
        func invitation(months: Int) async throws -> GameInvitation? {
            let child = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -months))
            return try await self.invitation(child, worldID: WhyNight.worldID, span: .months(min: 42, max: 59), onMap: true)
        }
        for months in [42, 50, 80] {
            let invitation = try #require(try await invitation(months: months))
            #expect(invitation.title == "Γιατί έχει νύχτα;")
            guard case .whyNight = invitation.game else { throw StubError.boom }
        }
        #expect(try await invitation(months: 41) == nil)
    }
}

// MARK: - Fakes

@MainActor
final class FakeRockingSensor: RockingSensing {
    var isAvailable = true
    var reading: RockingSample?
    private(set) var isRunning = false
    private(set) var starts = 0

    func start() {
        guard !isRunning else { return }
        isRunning = true
        starts += 1
    }

    func stop() { isRunning = false }
    func sample() -> RockingSample? { isRunning && isAvailable ? reading : nil }
}

/// A script whose lines are named after their pool: "gently 1", "gently 2".
struct StubSwampNight: GetSwampNightUseCase {
    actor Gate {
        var isFailing = false
        func fail() { isFailing = true }
        func recover() { isFailing = false }
    }

    let lullaby: URL?
    let gate = Gate()

    func execute() async throws -> SwampNightMaterial {
        if await gate.isFailing { throw StubError.boom }
        func pool(_ name: String) -> [GameLine] {
            (1...2).map { GameLine(text: LocalizedText(el: "\(name) \($0)", en: "\(name) \($0)")) }
        }
        let comforts = Comfort.allCases.map { comfort in
            (comfort, SwampScript.Reactions(
                during: pool("\(comfort.rawValue).during"), tried: pool("\(comfort.rawValue).tried"),
                answer: pool("\(comfort.rawValue).answer")
            ))
        }
        let script = SwampScript(
            opening: pool("opening"), comforts: Dictionary(uniqueKeysWithValues: comforts), holding: pool("holding"),
            gently: pool("gently"), awake: pool("awake"), drowsy: pool("drowsy"), foundEndings: pool("foundEndings"),
            unfoundEndings: pool("unfoundEndings")
        )
        return SwampNightMaterial(script: script, lullaby: lullaby)
    }
}

private extension GameInvitation.Game {
    var swampPlayers: GamePlayers? {
        if case .swampNight(let players) = self { players } else { nil }
    }
}

extension GamePlayers {
    static let stub = GamePlayers(
        dad: .stub,
        child: CompanionModel(
            id: UUID(), name: "Νίκος", spokenName: "Νίκος", stage: .baby, gender: .boy, skin: .medium,
            look: ChildLookChoice(), traits: []
        )
    )
}
