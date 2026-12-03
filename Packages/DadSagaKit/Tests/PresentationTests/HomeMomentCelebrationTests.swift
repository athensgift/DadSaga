import Application
import Domain
import Foundation
import Presentation
import Testing

/// A first's celebration plays on home as its sheet closes, after its page's Save, as a quest's does (ADR-0104 §4).
@MainActor
@Suite("HomeViewModel, a new first's celebration")
struct HomeMomentCelebrationTests {
    let progress = FakeProgress()

    func makeSUT() async -> HomeViewModel {
        let sut = makeHomeViewModel(profile: HeroStub.profile, progress: progress)
        await sut.onAppear()
        return sut
    }

    @Test("Given a first's page, when saving it, then home celebrates at once and the bar offers its Undo")
    func celebratesOnSave() async throws {
        let sut = await makeSUT()

        await sut.saveFirst("f1")

        #expect(sut.momentCapture == nil)
        let celebration = try #require(sut.celebration)
        #expect(celebration.momentText == "👣 Βήματα")
        #expect(celebration.skillText == nil)
        #expect(celebration.highlight == .moment)
        #expect(sut.undoOffer?.id == celebration.id)
        sut.celebrationFinished(id: celebration.id)
        #expect(sut.celebration == nil)
        // A first grows no skill, so no mark rises (ADR-0059 §2).
        guard case .loaded(let content) = sut.state else { throw StubError.boom }
        #expect(content.skills.marks.allSatisfy { $0.rises == 0 && $0.growth == 0 })
    }

    @Test("Given a first's page, when closing it unsaved, then nothing celebrates")
    func unsavedPageDoesNotCelebrate() async throws {
        let sut = await makeSUT()
        sut.startCapture()
        sut.pickFirst(id: "f1")

        sut.dismissSelection()

        #expect(sut.celebration == nil)
    }

    @Test("Given a first just saved, when undoing it on the bar, then its celebration goes")
    func undoWithdrawsTheCelebration() async throws {
        let sut = await makeSUT()
        await sut.saveFirst("f1")

        await sut.undoLastRecord()

        #expect(sut.celebration == nil)
        #expect(await progress.eventCount == 0)
    }

    @Test("Given an edited first, when saving it, then nothing celebrates")
    func editDoesNotCelebrate() async throws {
        await progress.seedMoment(photos: [])
        let sut = await makeSUT()
        guard case .loaded(let content) = sut.state else { throw StubError.boom }
        sut.editMoment(id: try #require(content.moments.cards.first).id)

        await sut.saveMoment(date: HeroStub.today, note: "!", photos: PhotoDrafts())

        #expect(sut.celebration == nil)
    }
}
