import Foundation
import Presentation
import Testing

/// Which first's page lets its photos set the date (ADR-0101 §1).
@MainActor
@Suite("HomeViewModel, a first's date from its photos")
struct HomeMomentPhotoDateTests {
    let progress = FakeProgress()

    func makeSUT() async -> HomeViewModel {
        let sut = makeHomeViewModel(profile: HeroStub.profile, progress: progress)
        await sut.onAppear()
        return sut
    }

    @Test("Given step 1's date left alone, when the first is recorded, then step 2's photos may date it")
    func defaultDateLetsPhotosDate() async throws {
        let sut = await makeSUT()
        sut.startCapture()

        await sut.captureMoment(firstID: "f1", date: HeroStub.today)

        let details = try #require(sut.momentCapture?.details)
        #expect(details.photosMayDate)
        #expect(details.dateFromPhoto == "Ημερομηνία από τη φωτογραφία σου")
        let day = Date(timeIntervalSince1970: 5_000_000).formatted(
            Date.FormatStyle(date: .long, time: .omitted).locale(Locale(identifier: "el_GR"))
        )
        #expect(details.labels.dateFromPhoto(on: Date(timeIntervalSince1970: 5_000_000))
            == "Ημερομηνία από τη φωτογραφία σου: \(day)")
    }

    @Test("Given a date the dad set in step 1, when the first is recorded, then step 2's photos never change it")
    func handSetDateInStepOneWins() async throws {
        let sut = await makeSUT()
        sut.startCapture()

        await sut.captureMoment(firstID: "f1", date: HeroStub.today, dateSetByHand: true)

        #expect(sut.momentCapture?.details?.photosMayDate == false)
    }

    @Test("Given a first, when opening it with no photo and then with one, then only the first time may photos date it")
    func editedFirstWithPhotosKeepsItsDate() async throws {
        let sut = await makeSUT()
        sut.startCapture()
        await sut.captureMoment(firstID: "f1", date: HeroStub.today)
        sut.dismissSelection()
        guard case .loaded(let content) = sut.state else { throw StubError.boom }
        let id = try #require(content.moments.cards.first?.id)

        sut.editMoment(id: id)
        #expect(sut.momentCapture?.details?.photosMayDate == true)
        var photos = PhotoDrafts()
        photos.append([Data([1])])
        await sut.saveMomentDetails(date: HeroStub.today, note: "", photos: photos)

        sut.editMoment(id: id)
        #expect(sut.momentCapture?.details?.photosMayDate == false)
    }

    @Test("Given a picked photo, when asking when it was taken, then home reads it through its use case")
    func readsTakenDate() async {
        let sut = await makeSUT()
        let taken = Date(timeIntervalSince1970: 5_000_000)
        await progress.setTakenDate(taken, of: Data([7]))

        #expect(await sut.photoTakenDate(of: Data([7])) == taken)
        #expect(await sut.photoTakenDate(of: Data([8])) == nil)
    }
}
