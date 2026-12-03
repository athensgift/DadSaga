import Application
import Domain
import Foundation
import Presentation
import Testing

/// A done card folds to one row on home; a tap opens it whole for the visit (ADR-0102).
@MainActor
@Suite("Home's done cards")
struct HomeDoneCardsTests {
    let progress = FakeProgress()

    func makeSUT(profile: PlayerProfile = HeroStub.profile) -> HomeViewModel {
        makeHomeViewModel(profile: profile, progress: progress, locale: "el_GR")
    }

    func card(_ id: String, in sut: HomeViewModel) -> CardModel? {
        guard case .loaded(let content) = sut.state else { return nil }
        return content.cards.first { $0.id == id }
    }

    @Test("Given cards not done, when home loads, then none is folded")
    func notDoneShowsWhole() async throws {
        let sut = makeSUT()
        await sut.onAppear()

        let quest = try #require(card("q1", in: sut))
        let boss = try #require(card("b1", in: sut))
        #expect(!quest.isDone && !sut.isFolded(quest))
        #expect(!boss.isDone && !sut.isFolded(boss))
    }

    @Test("Given a quest, when it is done once and again, then it folds with how many times")
    func doneQuestFolds() async throws {
        let sut = makeSUT()
        await sut.onAppear()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()

        let once = try #require(card("q1", in: sut))
        #expect(sut.isFolded(once))
        #expect(once.doneLine == "Το έκανες 1 φορά")

        sut.open(doneCardID: "q1")
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()

        let twice = try #require(card("q1", in: sut))
        #expect(twice.doneLine == "Το έκανες 2 φορές")
        // Done again: it folds back.
        #expect(sut.isFolded(twice))
    }

    @Test("Given a boss, when it is recorded, then it folds with its badge")
    func defeatedBossFolds() async throws {
        let sut = makeSUT()
        await sut.onAppear()
        sut.select(cardID: "b1")
        await sut.defeatSelectedBoss()

        let boss = try #require(card("b1", in: sut))
        #expect(sut.isFolded(boss))
        #expect(boss.doneLine == "Νικήθηκε · β")
    }

    @Test("Given a folded card, when opened, then it shows whole through a reload, and folds when home is opened again")
    func openedUntilNextVisit() async throws {
        let sut = makeSUT()
        await sut.onAppear()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()

        sut.open(doneCardID: "q1")
        #expect(!sut.isFolded(try #require(card("q1", in: sut))))
        #expect(sut.openDoneCardHint == "Δείχνει ολόκληρη την κάρτα")

        await sut.reload()
        #expect(!sut.isFolded(try #require(card("q1", in: sut))))

        await sut.onAppear()
        #expect(sut.isFolded(try #require(card("q1", in: sut))))
    }

    @Test("Given an opened card, when another child is chosen, then it folds again")
    func foldsWithAnotherChild() async throws {
        let older = Child(name: "Μαρία", birthDay: CalendarDay(HeroStub.today, in: .gmt))
        let sut = makeSUT(profile: PlayerProfile(children: [HeroStub.niko, older], heroClassID: "h-cool"))
        await sut.onAppear()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()
        sut.open(doneCardID: "q1")

        await sut.selectChild(id: older.id)
        await sut.selectChild(id: HeroStub.niko.id)

        #expect(sut.isFolded(try #require(card("q1", in: sut))))
    }

    @Test("Given a quest done for one child, when another child is shown, then that child's card stays whole")
    func perChild() async throws {
        let older = Child(name: "Μαρία", birthDay: CalendarDay(HeroStub.today, in: .gmt))
        let sut = makeSUT(profile: PlayerProfile(children: [HeroStub.niko, older], heroClassID: "h-cool"))
        await sut.onAppear()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()

        await sut.selectChild(id: older.id)
        #expect(!sut.isFolded(try #require(card("q1", in: sut))))
    }

    @Test("Given an opened card, when the current world is shown again from the map, then it folds again")
    func foldsWithAnotherWorld() async throws {
        let sut = makeSUT()
        await sut.onAppear()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()
        sut.open(doneCardID: "q1")

        await sut.showWorld(id: nil)

        #expect(sut.isFolded(try #require(card("q1", in: sut))))
    }

    @Test("Given a card opened for one child, when a link shows another child, then that child's done card is folded")
    func linkToAnotherChildFolds() async throws {
        let older = Child(name: "Μαρία", birthDay: CalendarDay(HeroStub.today, in: .gmt))
        let sut = makeSUT(profile: PlayerProfile(children: [HeroStub.niko, older], heroClassID: "h-cool"))
        await sut.onAppear()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()
        await sut.selectChild(id: older.id)
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()
        sut.open(doneCardID: "q1")

        await sut.open(.child(HeroStub.niko.id))

        #expect(sut.isFolded(try #require(card("q1", in: sut))))
    }

    @Test("Given a quest done once, when it is undone, then it shows whole with no done line")
    func undoUnfolds() async throws {
        let sut = makeSUT()
        await sut.onAppear()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()

        await sut.undoLastRecord()

        let quest = try #require(card("q1", in: sut))
        #expect(quest.doneLine == nil)
        #expect(!sut.isFolded(quest))
    }

    @Test("Given a situational boss recorded, when home loads, then its card in its row is folded, reading You were there")
    func situationalBossFolds() async throws {
        let harbour = BeforeBirthPresentationTests()
        let child = Child(name: "Ελένη", birthDay: CalendarDay(HarbourStub.today, in: .gmt).adding(months: -2))
        let moved = ProgressEvent(kind: .boss(id: "b-w1-move"), childID: child.id, date: HarbourStub.today)
        let sut = harbour.home(harbour.profile([child]), events: [moved])
        await sut.onAppear()

        let card = try #require(try harbour.content(sut).situational?.cards.first { $0.id == "b-w1-move" })
        #expect(sut.isFolded(card))
        #expect(card.doneLine?.hasPrefix("Ήσουν εκεί · ") == true)
    }
}
