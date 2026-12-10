import Application
import Domain
import Foundation
import Testing
@testable import Presentation

/// Domain's `SagaFilmTiming` decides the fades from the scenes, the renderer from the cards (ADR-0118 §4): the two
/// must say the same of every scene, or Android's golden would record a film iOS doesn't draw.
@Suite("Saga film timing and the cards")
struct SagaFilmTimingCardsTests {
    @Test("Given every kind of scene, when scripted, then each shown scene has a card and is a photo alone as its card is")
    func scenesAndCardsAgree() throws {
        let events = FilmStub.annasSaga + [
            ProgressEvent(kind: .boss(id: "b1"), childID: FilmStub.anna.id, date: FilmStub.months(7),
                          photoIDs: ["p-boss", "p-boss-2"]),
            ProgressEvent(kind: .quest(id: "q1"), childID: FilmStub.anna.id, date: FilmStub.months(8),
                          photoIDs: ["p-walk-3", "p-walk-4", "p-walk-5"])
        ]
        let storyboard = try #require(SagaStoryboard.make(
            events: events, cast: SagaCast(hero: FilmStub.profile, child: FilmStub.anna), period: .everything,
            catalog: FilmStub.catalog, now: FilmStub.today, timeZone: .gmt
        ))
        let film = SagaFilm(
            profile: FilmStub.profile, child: FilmStub.anna, catalog: FilmStub.catalog, storyboard: storyboard,
            availablePeriods: [.everything], medalCount: 0, childFirsts: [], equippedGear: [], title: nil,
            soundtracks: FilmStub.music, soundtrack: FilmStub.theme, showsDates: true
        )

        let script = SagaFilmScriptBuilder(locale: Locale(identifier: "en_US"), calendar: FilmStub.calendar).script(
            for: film, format: .vertical, reduceMotion: false, showsDates: true, music: FilmStub.theme
        )

        let shown = storyboard.scenes.filter(\.isShown)
        #expect(shown.map(\.showsPhotoAlone) == script.scenes.map(\.card.isPhotoAlone))
        #expect(shown.map(\.seconds) == script.scenes.map(\.seconds))
        // Both sides of the mapping are exercised: photos alone, and cards.
        #expect(Set(shown.map(\.showsPhotoAlone)) == [true, false])
        #expect(shown.contains { if case .photo = $0.kind { true } else { false } })
    }
}
