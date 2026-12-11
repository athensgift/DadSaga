import Application
import Domain
import FilmKit
import Foundation
import Testing
@testable import Presentation

/// Domain's `SagaFilmTiming` is what Android's golden records; iOS's renderer builds its timeline from the cards
/// (ADR-0118 §5). The two must give the same clips, or the golden would record a film iOS doesn't draw.
@Suite("Saga film timing and the cards")
struct SagaFilmTimingCardsTests {
    @Test("Given every kind of scene, when the film's timeline is built, then its clips are SagaFilmTiming's")
    func timelineIsTheTiming() throws {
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

        let timeline = SagaFilmTimelineBuilder(
            spec: .vertical,
            photos: SagaFilmPhotoLoader(getPhoto: StubPhotos(), findSubject: FixedPhotoSubject(subject: nil))
        ).timeline(for: script)
        let timing = SagaFilmTiming.clips(for: storyboard.scenes, framesPerSecond: 30)

        // Every scene has its card, in order: the photo-alone mapping is the cards' own.
        #expect(storyboard.scenes.map(\.showsPhotoAlone) == script.scenes.map(\.card.isPhotoAlone))
        // The golden's glides are asked with the scenes' photos, the film's with the cards': the same (ADR-0122 §2).
        #expect(storyboard.scenes.map(\.photoID) == script.scenes.map(\.card.photoID))
        #expect(timeline.clips.map(\.frames) == timing.map(\.frames))
        #expect(timeline.clips.map(\.fadeFrames) == timing.map { $0.transitionFrames ?? 0 })
        // Every kind of scene is in the film: opening, chapters, a first, a boss and a quest, further photos, credits.
        let kinds = Set(storyboard.scenes.map { scene -> String in
            switch scene.kind {
            case .opening: "opening"
            case .chapter: "chapter"
            case .entry(let entry):
                switch entry.kind {
                case .first: "first"
                case .boss: "boss"
                case .quest: "quest"
                }
            case .photo: "photo"
            case .credits: "credits"
            }
        })
        #expect(kinds == ["opening", "chapter", "first", "boss", "quest", "photo", "credits"])
    }
}
