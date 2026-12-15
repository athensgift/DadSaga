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

    /// A night whose need is the first one offered (`rocking`), and whose lines are each pool's first.
    func makeSUT(
        lullaby: URL? = URL(filePath: "/lullaby.m4a"), locale: String = "en_US", random: @escaping (Int) -> Int = { _ in 0 }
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

    /// Plays `seconds` at 30 frames a second, or until `isDone`.
    func play(_ sut: SwampNightViewModel, seconds: Double, until isDone: () -> Bool = { false }) {
        for _ in 0..<Int(seconds * 30) where !isDone() { sut.tick(seconds: 1 / 30) }
    }

    // MARK: The night

    @Test("Given a dad who only holds the baby, when the night passes, then it ends asleep in the cot with a closing line")
    func untouched() async throws {
        let sut = await makeSUT()
        #expect(sut.line?.text == "opening 1")
        #expect(try scene(sut).mood == .crying)
        #expect(sut.isPlaying)

        play(sut, seconds: 120)

        let scene = try scene(sut)
        #expect(scene.picture == .inCot)
        #expect(scene.mood == .asleep)
        #expect(scene.comforts.isEmpty)
        #expect(scene.ending == SwampNightScene.Ending(another: "Another night", goodNight: "Good night"))
        #expect(sut.line?.text == "unfoundEndings 1")
        #expect(sut.calm == 1)
        #expect(!sut.isPlaying)
        #expect(sensor.starts == 0)
    }

    @Test("Given tonight's answer, when he rocks, then the crying stops, and the cot brings the line for a night he solved")
    func found() async throws {
        let sut = await makeSUT()
        sut.choose(.rock)
        #expect(sut.line?.text == "rocking.during 1")
        #expect(try scene(sut).comforts.map(\.isCurrent) == [true, false, false, false])
        for _ in 0..<5 {
            sut.rockOnce()
            play(sut, seconds: 2)
        }
        #expect(sut.line?.text == "rocking.answer 1")
        #expect(try scene(sut).mood == .awake)
        #expect(try scene(sut).comforts.map(\.id) == [.rock, .sing, .hug])

        play(sut, seconds: 40) { (try? scene(sut).layDown) != nil }
        #expect(sut.line?.text == "drowsy 1")
        #expect(try scene(sut).layDown == "Into the cot")
        sut.layDown()
        #expect(try scene(sut).picture == .inCot)
        #expect(sut.line?.text == "foundEndings 1")
    }

    @Test("Given a comfort that ends as the crying stops by itself, when both have a line, then each stays long enough to read")
    func linesWait() async throws {
        let sut = await makeSUT()
        play(sut, seconds: 55.5)
        sut.choose(.nappy)
        play(sut, seconds: 10) { sut.line?.text == "nappy.tried 1" }
        play(sut, seconds: 1)
        #expect(sut.line?.text == "nappy.tried 1")
        #expect(try scene(sut).mood == .awake)
        play(sut, seconds: 2)
        #expect(sut.line?.text == "awake 1")
    }

    @Test("Given a nappy, when he changes it, then the picture goes from the old one to the clean one")
    func nappyProgress() async throws {
        let sut = await makeSUT()
        sut.choose(.nappy)
        #expect(try scene(sut).picture == .changing(progress: 0))
        play(sut, seconds: 2)
        guard case .changing(let progress) = try scene(sut).picture else { throw StubError.boom }
        #expect(abs(progress - 0.5) < 0.02)
    }

    @Test("Given a night that ended, when he plays another, then the baby wants something else and everything starts over")
    func anotherNight() async throws {
        var asked: [Int] = []
        let sut = await makeSUT { count in
            asked.append(count)
            return 0
        }
        #expect(asked.first == 4)
        play(sut, seconds: 120)
        asked = []
        sut.anotherNight()
        #expect(asked.first == 3, "last night's need isn't offered again")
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

    // MARK: Rocking

    @Test("Given the phone swung gently, when he rocks, then the deck sways with it and each end of a swing taps")
    func gentleTilt() async {
        let sut = await makeSUT()
        sut.choose(.rock)
        var widest = 0.0
        for frame in 0..<(6 * 30) {
            sensor.reading = RockingSample(tilt: 10 * sin(Double(frame) / 30 * 2 * .pi / 2.5))
            sut.tick(seconds: 1 / 30)
            widest = max(widest, abs(sut.sway))
        }
        #expect(widest > 2)
        #expect(sut.swings >= 3)
    }

    @Test("Given an abrupt move, when he rocks, then it says gently, the deck comes to rest and nothing is lost")
    func abrupt() async {
        let sut = await makeSUT()
        sut.choose(.rock)
        sensor.reading = RockingSample(tilt: 0)
        play(sut, seconds: 2)
        let calm = sut.calm
        sensor.reading = RockingSample(tilt: 0, jolt: 2)
        play(sut, seconds: 1)
        #expect(sut.line?.text == "gently 1")
        #expect(abs(sut.sway) < 0.1)
        #expect(sut.calm >= calm)
        #expect(sut.swings == 0)

        sensor.reading = RockingSample(tilt: 0)
        play(sut, seconds: 3)
        #expect(sut.line?.text == "rocking.during 1")
    }

    @Test("Given a device with no sensor, when he drags or taps Rock once, then the rocking is as good")
    func withoutSensor() async throws {
        sensor.isAvailable = false
        let dragged = await makeSUT()
        dragged.choose(.rock)
        #expect(try scene(dragged).rocking?.hint == "Drag slowly across the picture, from side to side.")
        for frame in 0..<(9 * 30) {
            dragged.drag(across: 0.2 * sin(Double(frame) / 30 * 2 * .pi / 2.5))
            dragged.tick(seconds: 1 / 30)
        }
        dragged.dragEnded()
        #expect(try scene(dragged).mood == .awake)

        let tapped = await makeSUT()
        tapped.choose(.rock)
        for _ in 0..<5 {
            tapped.rockOnce()
            play(tapped, seconds: 2)
        }
        #expect(try scene(tapped).mood == .awake)
    }

    @Test("Given the sensor, when he stops rocking in any way, then it stops too")
    func sensorRunsOnlyWhileRocking() async {
        let sut = await makeSUT()
        #expect(!sensor.isRunning)
        sut.choose(.rock)
        #expect(sensor.isRunning)
        sut.choose(.hug)
        #expect(!sensor.isRunning)

        sut.choose(.rock)
        sut.appIsActive(false)
        #expect(!sensor.isRunning)
        let calm = sut.calm
        play(sut, seconds: 5)
        #expect(sut.calm == calm, "the night waits for him")
        sut.appIsActive(true)
        #expect(sensor.isRunning)

        sut.close()
        play(sut, seconds: 1)
        #expect(!sensor.isRunning)
    }

    @Test("Given a drag the system interrupted, when he is back and tilts, then the deck follows the phone")
    func interruptedDrag() async {
        let sut = await makeSUT()
        sut.choose(.rock)
        sut.drag(across: 0)
        sut.appIsActive(false)
        sut.appIsActive(true)
        var widest = 0.0
        for frame in 0..<(5 * 30) {
            sensor.reading = RockingSample(tilt: 14 * sin(Double(frame) / 30 * 2 * .pi / 2.5))
            sut.tick(seconds: 1 / 30)
            widest = max(widest, abs(sut.sway))
        }
        #expect(widest > 3, "sitting still sways by 2")
    }

    // MARK: The song

    @Test("Given the app left in the middle of the song, when he is back, then it plays again")
    func songComesBack() async {
        let sut = await makeSUT()
        var started = music.started.makeAsyncIterator()
        var returned = music.returned.makeAsyncIterator()
        sut.choose(.sing)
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

    @Test("Given the lullaby, when he sings and then does something else, or leaves, then it stops")
    func songStops() async {
        let sut = await makeSUT()
        var started = music.started.makeAsyncIterator()
        var returned = music.returned.makeAsyncIterator()
        let leaving: [@MainActor (SwampNightViewModel) -> Void] = [
            { $0.choose(.hug) }, { $0.close() }
        ]
        for leave in leaving {
            sut.choose(.sing)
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
        sut.choose(.sing)
        play(sut, seconds: 12.5)
        #expect(sut.line?.text == "song.tried 1")
        #expect(music.played.isEmpty)
    }
}

// MARK: - Home's way in

@MainActor
@Suite("The Swamp's card on home")
struct SwampInvitationTests {
    func invitation(_ child: Child, worldID: String = SwampNight.worldID) async throws -> SwampInvitation? {
        let text = LocalizedText(el: "x", en: "x")
        let stub = HeroStub.catalog
        let catalog = ContentCatalog(
            worlds: [World(id: worldID, order: 1, title: text, tagline: text, span: .months(min: 0, max: nil))],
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
        guard case .loaded(let content) = home.state else { throw StubError.boom }
        if child.isBorn { #expect(content.worldTitle == "x") }
        return content.swampInvitation
    }

    @Test("Given a born child of any age and the Swamp, when home loads, then it offers the night with that child")
    func offered() async throws {
        for months in [0, 7, 40] {
            let child = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -months))
            let invitation = try #require(try await invitation(child))
            #expect(invitation.title == "Μια νύχτα στον Βάλτο")
            #expect(invitation.players.child.id == child.id)
        }
    }

    @Test("Given another world, or a child not born yet, when home loads, then there is no card")
    func notOffered() async throws {
        let born = Child(name: "Νίκος", birthDay: CalendarDay(HeroStub.today, in: .gmt).adding(months: -2))
        #expect(try await invitation(born, worldID: "w2-plains") == nil)
        #expect(try await invitation(Child(name: "Μπέμπης", birthDay: nil)) == nil)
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
        func pool(_ name: String) -> [SwampLine] {
            (1...2).map { SwampLine(text: LocalizedText(el: "\(name) \($0)", en: "\(name) \($0)")) }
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

private extension SwampPlayers {
    static let stub = SwampPlayers(
        hero: .cool, heroSkin: .medium, heroAppearance: DadAppearanceChoice(DadAppearance()), gear: [], medals: 0,
        child: CompanionModel(
            id: UUID(), name: "Νίκος", spokenName: "Νίκος", stage: .baby, gender: .boy, skin: .medium,
            look: ChildLookChoice(), traits: []
        )
    )
}
