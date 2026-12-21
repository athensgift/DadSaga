import Application
import Domain
import Foundation
import Presentation
import Synchronization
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

    @Test("Given a quest sheet left open past midnight, when confirming without a pick, then it is recorded on that day")
    func recordsWhenConfirmedNotWhenOpened() async throws {
        let clock = HomeClock()
        let sut = makeHomeViewModel(profile: HeroStub.profile, progress: progress, now: { clock.now })
        await sut.onAppear()
        sut.select(cardID: "q1")
        clock.advance(days: 1)

        await sut.completeSelectedQuest(date: nil)

        #expect(await progress.events.map(\.date) == [clock.now])
    }

    @Test("Given today's day picked from a sheet left open, when confirming, then it is recorded at the confirming moment")
    func todayPickedIsTheConfirmingMoment() async throws {
        let clock = HomeClock()
        let sut = makeHomeViewModel(profile: HeroStub.profile, progress: progress, now: { clock.now })
        await sut.onAppear()
        sut.select(cardID: "q1")
        let opened = try #require(sut.selectedQuest?.dateWindow.latest)
        clock.advance(seconds: 600)

        await sut.completeSelectedQuest(date: opened)

        #expect(await progress.events.map(\.date) == [clock.now])
    }
}

/// A clock the test moves by hand, from home's fixed day.
final class HomeClock: Sendable {
    private let time = Mutex(HeroStub.today)

    var now: Date { time.withLock(\.self) }

    func advance(seconds: Double) {
        time.withLock { $0 += seconds }
    }

    func advance(days: Double) {
        advance(seconds: days * 86_400)
    }
}
