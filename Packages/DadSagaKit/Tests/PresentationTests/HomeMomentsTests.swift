import Application
import Domain
import Foundation
import Presentation
import Testing

@MainActor
@Suite("HomeViewModel, legendary moments: the grid and a first's page")
struct HomeMomentsTests {
    let progress = FakeProgress()

    func makeSUT(profile: PlayerProfile? = HeroStub.profile) async -> HomeViewModel {
        let sut = makeHomeViewModel(profile: profile, progress: progress)
        await sut.onAppear()
        return sut
    }

    func loadedMoments(_ sut: HomeViewModel) -> MomentsSection? {
        guard case .loaded(let content) = sut.state else { return nil }
        return content.moments
    }

    func firsts(_ sut: HomeViewModel) -> [MomentOption]? {
        sut.momentCapture?.firsts
    }

    @Test("Given no moments, when appearing, then the section is empty and counts all firsts")
    func emptyMoments() async {
        let sut = await makeSUT()
        let moments = loadedMoments(sut)
        #expect(moments?.title == "Θρυλικές στιγμές")
        #expect(moments?.progress == "0")
        #expect(moments?.cards.isEmpty == true)
        #expect(moments?.isComplete == false)
    }

    @Test("Given the grid, when picking first steps, then their page opens, dated now, and nothing is recorded")
    func pickingOpensThePage() async throws {
        let sut = await makeSUT()
        sut.startCapture()
        let id = try #require(sut.momentCapture?.id)
        #expect(sut.momentCapture?.title == "Νίκος")
        #expect(firsts(sut)?.map(\.title) == ["Βήματα"])
        #expect(sut.momentCapture?.page == nil)

        sut.pickFirst(id: "f1")

        #expect(sut.momentCapture?.id == id)
        let page = try #require(sut.momentCapture?.page)
        #expect(page.entry == .new(firstID: "f1"))
        #expect(page.momentID == nil)
        #expect(page.title == "👣 Βήματα")
        #expect(page.date == HeroStub.today)
        #expect(page.latestDate == HeroStub.today)
        #expect(page.dateLabel == "Πότε έγινε;")
        #expect(page.photoIDs.isEmpty)
        #expect(page.photosMayDate)
        #expect(await progress.eventCount == 0)
        #expect(loadedMoments(sut)?.cards.isEmpty == true)
    }

    @Test("Given a first's page open, when its tile is tapped again, then the page keeps its date")
    func secondTapKeepsThePage() async throws {
        let clock = FilmClock()
        let sut = makeHomeViewModel(profile: HeroStub.profile, progress: progress, now: { clock.now })
        await sut.onAppear()
        sut.startCapture()
        sut.pickFirst(id: "f1")
        let page = try #require(sut.momentCapture?.page)
        clock.advance(seconds: 60)

        sut.pickFirst(id: "f1")

        #expect(sut.momentCapture?.page == page)
    }

    @Test("Given a first's page saving slowly, when going back meanwhile, then the page stays until the save ends")
    func backWhileSaving() async throws {
        let sut = await makeSUT()
        sut.startCapture()
        sut.pickFirst(id: "f1")
        await progress.slowNext()
        let saving = Task { await sut.saveMoment(date: HeroStub.today, note: "", photos: PhotoDrafts()) }
        while !sut.isCompleting { await Task.yield() }

        sut.backToFirsts()
        #expect(sut.momentCapture?.page != nil)

        await progress.finishSlowSave()
        await saving.value
        #expect(sut.momentCapture == nil)
        #expect(await progress.eventCount == 1)
    }

    @Test("Given a first's page saving, when the dad leaves home meanwhile, then it is saved and celebrated with no Undo")
    func leftWhileSaving() async throws {
        let sut = await makeSUT()
        sut.startCapture()
        sut.pickFirst(id: "f1")
        await progress.slowNext()
        let saving = Task { await sut.saveMoment(date: HeroStub.today, note: "", photos: PhotoDrafts()) }
        while !sut.isCompleting { await Task.yield() }

        sut.leftForAnotherTab()
        await progress.finishSlowSave()
        await saving.value

        #expect(await progress.eventCount == 1)
        #expect(sut.celebration?.momentText == "👣 Βήματα")
        #expect(sut.undoOffer == nil)
    }

    @Test("Given a first's page, when going back, then the grid shows again and nothing is recorded")
    func backToTheGrid() async throws {
        let sut = await makeSUT()
        sut.startCapture()
        sut.pickFirst(id: "f1")

        sut.backToFirsts()

        #expect(sut.momentCapture?.page == nil)
        #expect(firsts(sut)?.map(\.id) == ["f1"])
        #expect(await progress.eventCount == 0)
    }

    @Test("Given a first's page, when closing it unsaved, then nothing is recorded and nothing celebrates")
    func closingRecordsNothing() async throws {
        let sut = await makeSUT()
        sut.startCapture()
        sut.pickFirst(id: "f1")

        sut.dismissSelection()

        #expect(sut.momentCapture == nil)
        #expect(sut.celebration == nil)
        #expect(sut.undoOffer == nil)
        #expect(await progress.eventCount == 0)
    }

    @Test("Given a first's page, when saving a note and three photos, then the first is recorded with them in one write")
    func saveRecordsEverything() async throws {
        let sut = await makeSUT()
        var photos = PhotoDrafts()
        photos.append([Data([1]), Data([2]), Data([3])])
        photos.makeCover(id: try #require(photos.items.last?.id))

        await sut.saveFirst("f1", note: "Τρία βήματα!", photos: photos)

        #expect(sut.momentCapture == nil)
        #expect(await progress.eventCount == 1)
        #expect(await progress.recordedPhotos == [[Data([3]), Data([1]), Data([2])]])
        let card = try #require(loadedMoments(sut)?.cards.first)
        #expect(card.subtitle.hasSuffix(" · Τρία βήματα!"))
        #expect(card.photoCount == "3 φωτογραφίες")
        #expect(await sut.photoData(id: try #require(card.photoIDs.first), maxPixelSize: 192) == Data([3]))
        #expect(loadedMoments(sut)?.viewer.showPhotos == "Δες τις φωτογραφίες")
        #expect(loadedMoments(sut)?.isComplete == true)
        guard case .loaded(let content) = sut.state else { throw StubError.boom }
        #expect(content.dadTitle?.text == "Επίπεδο 1 · Νέος στο ταξίδι")
    }

    @Test("Given a first's page, when saving an earlier date, then the first is recorded on that date")
    func saveRecordsTheDate() async throws {
        let sut = await makeSUT()
        let lastWeek = HeroStub.today.addingTimeInterval(-7 * 86_400)

        await sut.saveFirst("f1", date: lastWeek)

        sut.editMoment(id: try #require(loadedMoments(sut)?.cards.first?.id))
        #expect(sut.momentCapture?.page?.date == lastWeek)
    }

    @Test("Given a captured moment with photos, when editing it, then its page opens alone, with Delete and no celebration")
    func editingOpensItsPage() async throws {
        await progress.seedMoment(photos: [Data([1]), Data([2])])
        let sut = await makeSUT()
        let card = try #require(loadedMoments(sut)?.cards.first)

        sut.editMoment(id: card.id)

        #expect(sut.momentCapture?.firsts == nil)
        let page = try #require(sut.momentCapture?.page)
        #expect(page.momentID == card.id)
        #expect(page.photoIDs == ["photo-1", "photo-2"])
        #expect(!page.photosMayDate)
        #expect(page.labels.delete == "Διαγραφή στιγμής")

        var photos = PhotoDrafts(storedIDs: page.photoIDs)
        photos.makeCover(id: "photo-2")
        await sut.saveMoment(date: HeroStub.today, note: "μετά", photos: photos)

        #expect(sut.momentCapture == nil)
        #expect(sut.celebration == nil)
        #expect(sut.undoOffer == nil)
        #expect(loadedMoments(sut)?.cards.first?.photoIDs == ["photo-2", "photo-1"])
    }

    @Test("Given saving fails, when saving a first's page, then the page stays with an error and nothing is recorded")
    func saveFailure() async throws {
        let sut = await makeSUT()
        sut.startCapture()
        sut.pickFirst(id: "f1")
        await progress.failNext()

        await sut.saveMoment(date: HeroStub.today, note: "x", photos: PhotoDrafts())

        #expect(sut.momentCapture?.page?.entry == .new(firstID: "f1"))
        #expect(sut.errorMessage == "Δεν αποθηκεύτηκε. Δοκίμασε ξανά.")
        #expect(sut.celebration == nil)
        #expect(await progress.eventCount == 0)
    }

    @Test("Given saving an edited moment fails, when saving, then its page stays open with an error")
    func editFailure() async throws {
        await progress.seedMoment(photos: [])
        let sut = await makeSUT()
        sut.editMoment(id: try #require(loadedMoments(sut)?.cards.first?.id))
        await progress.failNext()

        await sut.saveMoment(date: HeroStub.today, note: "x", photos: PhotoDrafts())

        #expect(sut.momentCapture?.page != nil)
        #expect(sut.errorMessage == "Δεν αποθηκεύτηκε. Δοκίμασε ξανά.")
    }

    @Test("Given every first captured, when opening the grid, then there is nothing left to choose")
    func nothingLeft() async {
        await progress.seedMoment(photos: [])
        let sut = await makeSUT()
        sut.startCapture()
        #expect(firsts(sut)?.isEmpty == true)
    }

    @Test("Given a first not on the grid, when picking it, then no page opens")
    func pickingAnotherFirst() async {
        await progress.seedMoment(photos: [])
        let sut = await makeSUT()
        sut.startCapture()

        sut.pickFirst(id: "f1")

        #expect(sut.momentCapture?.page == nil)
    }

    @Test("Given a first the partner captured, when appearing and opening the grid, then it shows captured and isn't offered")
    func partnersMomentIsTheChilds() async {
        await progress.seedMoment(photos: [Data([1])], by: .partner)
        let sut = await makeSUT()

        sut.startCapture()

        #expect(loadedMoments(sut)?.cards.count == 1)
        #expect(loadedMoments(sut)?.progress == "1")
        #expect(firsts(sut)?.isEmpty == true)
        #expect(await progress.current.totalXP == 0)
    }

    @Test("Given an edited moment, when deleting it, then the card and its XP are gone and the sheet closes")
    func deletesAnEditedMoment() async throws {
        await progress.seedMoment(photos: [Data([1])])
        let sut = await makeSUT()
        sut.editMoment(id: try #require(loadedMoments(sut)?.cards.first?.id))

        await sut.deleteMoment()

        #expect(sut.momentCapture == nil)
        #expect(loadedMoments(sut)?.cards.isEmpty == true)
        guard case .loaded(let content) = sut.state else { throw StubError.boom }
        #expect(content.dadTitle?.text == "Επίπεδο 1 · Νέος στο ταξίδι")
    }

    @Test("Given home fails to reload, when a first's page saves, then it still celebrates and offers its Undo")
    func savedWithoutReload() async throws {
        let sut = await makeSUT()
        sut.startCapture()
        sut.pickFirst(id: "f1")
        await progress.freezeOverview()

        await sut.saveMoment(date: HeroStub.today, note: "", photos: PhotoDrafts())

        #expect(sut.momentCapture == nil)
        #expect(sut.celebration?.momentText == "👣 Βήματα")
        #expect(sut.undoOffer != nil)
        #expect(await progress.eventCount == 1)
    }

    @Test("Given a moment with photos, a note, both or neither, when asking to delete it, then it says what goes, for good",
          arguments: [
              (photos: 1, note: "πρώτα", goes: "Μαζί θα σβηστούν οι φωτογραφίες και η σημείωσή σου, χωρίς επιστροφή. "),
              (photos: 1, note: nil, goes: "Μαζί θα σβηστούν οι φωτογραφίες σου, χωρίς επιστροφή. "),
              (photos: 0, note: "πρώτα", goes: "Μαζί θα σβηστεί η σημείωσή σου, χωρίς επιστροφή. "),
              (photos: 0, note: nil, goes: "")
          ])
    func deleteQuestionSaysWhatGoes(photos: Int, note: String?, goes: String) async throws {
        await progress.seedMoment(photos: Array(repeating: Data([1]), count: photos), note: note)
        let sut = await makeSUT()
        sut.editMoment(id: try #require(loadedMoments(sut)?.cards.first?.id))

        guard case .recorded(_, let question) = try #require(sut.momentCapture?.page).entry else { throw StubError.boom }
        #expect(question.title == "Διαγραφή από το χρονολόγιο;")
        #expect(question.message == goes + "Ο τίτλος σου και ό,τι πήρες μένουν.")
    }

    @Test("Given an edited moment, when deleting it fails, then the page stays open and says it wasn't deleted")
    func failedDeletionSaysSo() async throws {
        await progress.seedMoment(photos: [])
        let sut = await makeSUT()
        sut.editMoment(id: try #require(loadedMoments(sut)?.cards.first?.id))
        await progress.failNext()

        await sut.deleteMoment()

        #expect(sut.momentCapture != nil)
        #expect(sut.errorMessage == "Δεν διαγράφηκε. Δοκίμασε ξανά.")
        #expect(loadedMoments(sut)?.cards.count == 1)
    }
}
