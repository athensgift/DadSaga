import Application
import Domain
import Foundation
import Presentation
import Testing

/// The day a quest is recorded for.
extension HomeViewModelTests {
    @Test("Given a quest card, when it opens, then its sheet offers today and any day back to the birth")
    func questSheetOffersTheDays() async throws {
        let sut = makeSUT(profile: HeroStub.profile)
        await sut.onAppear()

        sut.select(cardID: "q1")

        let window = try #require(sut.selectedQuest?.dateWindow)
        #expect(window.label == "Πότε έγινε;")
        #expect(window.earliest <= window.latest)
        #expect(window.range.contains(window.latest))
    }

    @Test("Given a quest and a day he picked, when confirming, then it is recorded on that day, not today")
    func recordsOnThePickedDay() async throws {
        let sut = makeSUT(profile: HeroStub.profile)
        await sut.onAppear()
        sut.select(cardID: "q1")
        let window = try #require(sut.selectedQuest?.dateWindow)
        let picked = window.latest.addingTimeInterval(-3 * 86_400)

        await sut.completeSelectedQuest(date: picked)

        #expect(await progress.events.map(\.date) == [picked])
    }
}
