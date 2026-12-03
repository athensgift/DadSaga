import Domain
import Foundation
import Presentation
import Testing

/// The Undo on home's bar, a first's too, and what ends it (ADR-0021, ADR-0055 §3, ADR-0104 §4).
@MainActor
@Suite("HomeViewModel, undo offers")
struct HomeUndoTests {
    let progress = FakeProgress()

    func makeSUT() async -> HomeViewModel {
        let sut = makeHomeViewModel(profile: HeroStub.profile, progress: progress)
        await sut.onAppear()
        return sut
    }

    /// A quest, then a first saved on its page: the bar holds the first's Undo (ADR-0104 §4).
    func questThenMoment(_ sut: HomeViewModel) async {
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()
        await sut.saveFirst("f1")
    }

    @Test("Given a quest then a first, when the bar's Undo is used, then only the first goes, with the title it brought")
    func barUndoesTheFirst() async throws {
        let sut = await makeSUT()
        await questThenMoment(sut)
        let offer = try #require(sut.undoOffer)
        #expect(offer.id == sut.celebration?.id)

        await sut.undoLastRecord()

        #expect(await progress.eventCount == 1)
        #expect(sut.undoOffer == nil)
        guard case .loaded(let content) = sut.state else { throw StubError.boom }
        #expect(content.moments.cards.isEmpty)
        #expect(content.companions.first?.traits.isEmpty == true)
    }

    @Test("Given a first alone, when the bar's Undo is used, then nothing is left of it, title included")
    func barUndoesALoneFirst() async throws {
        let sut = await makeSUT()
        await sut.saveFirst("f1")

        await sut.undoLastRecord()

        #expect(await progress.eventCount == 0)
        #expect(await progress.kept == KeptStanding())
        guard case .loaded(let content) = sut.state else { throw StubError.boom }
        #expect(content.dadTitle?.text == "Επίπεδο 0 · Σε αναμονή")
        #expect(sut.titleCard == nil)
    }

    @Test("Given a first's Undo on the bar, when undoing fails, then the bar says it couldn't undo and the first stays")
    func failedMomentUndoSaysSo() async throws {
        let sut = await makeSUT()
        await sut.saveFirst("f1")
        await progress.failNext()

        await sut.undoLastRecord()

        #expect(await progress.eventCount == 1)
        #expect(sut.undoOffer?.didFail == true)
    }

    @Test("Given a quest's Undo on home, when the dad leaves for the timeline, then the offer is over when he is back")
    func leavingForTheTimelineEndsTheBar() async throws {
        let sut = await makeSUT()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()
        #expect(sut.undoOffer != nil)

        sut.leftForAnotherTab()
        await sut.onAppear()

        #expect(sut.undoOffer == nil)
        await sut.undoLastRecord()
        #expect(await progress.eventCount == 1)
        // The celebration is not the Undo's: it stays.
        #expect(sut.celebration != nil)
    }

    @Test("Given a quest still saving, when the dad leaves for the timeline before it is saved, then no Undo waits on home")
    func leavingWhileAQuestSavesOffersNoUndo() async throws {
        let sut = await makeSUT()
        sut.select(cardID: "q1")
        await progress.slowNext()
        let saving = Task { await sut.completeSelectedQuest() }
        while !sut.isCompleting { await Task.yield() }

        sut.leftForAnotherTab()
        await progress.finishSlowSave()
        await saving.value

        #expect(await progress.eventCount == 1)
        #expect(sut.undoOffer == nil)
        // The card is saved and still celebrated: only its Undo belongs to the visit he left.
        #expect(sut.celebration != nil)
    }

    @Test("Given an Undo still saving, when the dad leaves for the timeline and it fails, then no Undo waits on home")
    func leavingWhileAnUndoFailsOffersItNoMore() async throws {
        let sut = await makeSUT()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()
        await progress.slowNext()
        await progress.failNext()
        let undoing = Task { await sut.undoLastRecord() }
        while !sut.isCompleting { await Task.yield() }

        sut.leftForAnotherTab()
        await progress.finishSlowSave()
        await undoing.value

        #expect(await progress.eventCount == 1)
        #expect(sut.undoOffer == nil)
    }

    @Test("Given a title card closed and its quest undone, when home can't be read just then, then the card still comes again")
    func undoForgetsTheClosedCardWithoutAReload() async throws {
        let sut = await makeSUT()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()
        await sut.closeTitleCard()
        await progress.failOverview()

        await sut.undoLastRecord()
        #expect(await progress.eventCount == 0)
        await progress.mendOverview()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()

        #expect(sut.titleCard?.title == "Έγινες «Νέος στο ταξίδι».")
    }

    @Test("Given a title card still open and its quest undone, when home can't be read just then, then the card goes too")
    func undoTakesTheOpenCardWithoutAReload() async throws {
        let sut = await makeSUT()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()
        #expect(sut.titleCard != nil)
        await progress.failOverview()

        await sut.undoLastRecord()
        #expect(await progress.eventCount == 0)
        // Nothing to close for a title he no longer holds: closing it would mark it seen for good.
        #expect(sut.titleCard == nil)
        await sut.closeTitleCard()
        #expect(await progress.kept.seenTitleID == nil)
        await progress.mendOverview()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()

        #expect(sut.titleCard?.title == "Έγινες «Νέος στο ταξίδι».")
    }

    @Test("Given a quest's Undo on home, when the dad deletes a moment he opened to edit, then the Undo is over")
    func deletingAMomentEndsTheBar() async throws {
        await progress.seedMoment(photos: [])
        let sut = await makeSUT()
        sut.select(cardID: "q1")
        await sut.completeSelectedQuest()
        guard case .loaded(let before) = sut.state else { throw StubError.boom }
        sut.editMoment(id: try #require(before.moments.cards.first).id)

        await sut.deleteMoment()

        #expect(sut.undoOffer == nil)
        await sut.undoLastRecord()
        #expect(await progress.eventCount == 1)
        // The deletion kept the title he held, and nothing can lower it now.
        #expect(await progress.kept.titleID == "t1")
        guard case .loaded(let content) = sut.state else { throw StubError.boom }
        #expect(content.dadTitle?.text == "Επίπεδο 1 · Νέος στο ταξίδι")
    }

    @Test("Given a title card just closed, when a load from before its card finishes late, then the card stays closed")
    func staleLoadKeepsAClosedCardClosed() async throws {
        let sut = await makeSUT()
        // A slow load reads home while there is no entry yet.
        await progress.holdOverviews(afterReading: true)
        let slow = Task { await sut.reload() }
        await progress.waitUntilHeld(1)
        sut.select(cardID: "q1")
        let recording = Task { await sut.completeSelectedQuest() }
        await progress.waitUntilHeld(2)
        await progress.releaseNewestOverview()
        await recording.value
        #expect(sut.titleCard != nil)
        // The store can't save the close: only home remembers it, for this session.
        await progress.failMarkingSeen()
        await sut.closeTitleCard()

        await progress.releaseAllOverviews()
        await slow.value
        await sut.reload()

        #expect(sut.titleCard == nil)
    }
}
