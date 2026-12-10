import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/saga-storyboard.json`: the scenes of a film and how long each lasts (`SagaStoryboard.make`), and the
/// further photos chosen for it (`photosShownAlone`, `photoChoices`, `choosingPhotos`), for the dad's film of one child.
struct SagaStoryboardContract: Codable, Equatable {
    /// Seconds as bits. A chapter has its world and number, an entry its id, a photo its entry's id and its own.
    struct Scene: Codable, Equatable {
        let kind: String
        let seconds: String
        var worldID: String?
        var number: Int?
        var entryID: String?
        var photoID: String?
        var questsDone: Int?
        var bossesBeaten: Int?

        init(_ scene: SagaScene) {
            seconds = ContractValues.fractionText(scene.seconds)
            switch scene.kind {
            case .opening:
                kind = "opening"
            case .chapter(let world, let number):
                kind = "chapter"
                worldID = world.id
                self.number = number
            case .entry(let entry):
                kind = "entry"
                entryID = entry.id.uuidString
            case .photo(let entry, let id):
                kind = "photo"
                entryID = entry.id.uuidString
                photoID = id
            case .credits(let credits):
                kind = "credits"
                questsDone = credits.questsDone
                bossesBeaten = credits.bossesBeaten
            }
        }
    }

    struct Storyboard: Codable, Equatable {
        let asOf: String
        /// Missing before the birth.
        let ageMonths: Int?
        let spanStart: String
        let spanEnd: String
        let seconds: String
        let scenes: [Scene]
        let photosShownAlone: [String]

        init(_ storyboard: SagaStoryboard) throws {
            asOf = try ContractValues.instantText(storyboard.asOf)
            ageMonths = storyboard.childAge.months
            spanStart = try ContractValues.instantText(storyboard.span.start)
            spanEnd = try ContractValues.instantText(storyboard.span.end)
            seconds = ContractValues.fractionText(storyboard.seconds)
            scenes = storyboard.scenes.map(Scene.init)
            photosShownAlone = storyboard.photosShownAlone.sorted()
        }
    }

    struct Rating: Codable, Equatable {
        let photoID: String
        let score: String
        let isUtility: Bool
    }

    struct PhotoChoice: Codable, Equatable {
        let entryID: String
        let candidates: [String]
        let chosen: [String]
    }

    /// The film's photos as rated and read: what there is to choose among, and the film with them chosen.
    struct Choice: Codable, Equatable {
        let name: String
        let ratings: [Rating]
        let unreadable: [String]
        let photoChoices: [PhotoChoice]
        let storyboard: Storyboard
    }

    struct Film: Codable, Equatable {
        let name: String
        let worlds: [SagaFilmRulesContract.WorldCase]
        let zone: String
        let child: ChildCase
        let heroID: String
        let events: [EventCase]
        let period: SagaFilmRulesContract.Period
        let now: String
        /// Missing when the period has no film.
        let storyboard: Storyboard?
        let choices: [Choice]
    }

    let films: [Film]

    static func recorded() throws -> SagaStoryboardContract {
        SagaStoryboardContract(films: try SagaStoryboardCases.all.map(film))
    }

    /// Every film the cases make, and each of its photo choices as `"<film> / <choice>"`: what
    /// `saga-film-timing.json` times.
    static func storyboards() throws -> [(name: String, storyboard: SagaStoryboard)] {
        try SagaStoryboardCases.all.flatMap { item -> [(name: String, storyboard: SagaStoryboard)] in
            guard let storyboard = try storyboard(item) else { return [] }
            return [(item.name, storyboard)] + item.choices.map { choice in
                (
                    "\(item.name) / \(choice.name)",
                    storyboard.choosingPhotos(by: choice.ratings, leavingOut: choice.unreadable)
                )
            }
        }
    }

    private static func hero(_ child: Child) -> PlayerProfile {
        PlayerProfile(id: SagaCases.dad, children: [child], heroClassID: "h")
    }

    private static func storyboard(_ item: SagaStoryboardCases.Film) throws -> SagaStoryboard? {
        SagaStoryboard.make(
            events: item.events, cast: SagaCast(hero: hero(item.child), child: item.child), period: item.period,
            catalog: SagaStoryboardCases.catalog(worlds: item.worlds), now: try ContractValues.instant(item.now),
            timeZone: try ContractValues.zone(item.zone)
        )
    }

    private static func film(_ item: SagaStoryboardCases.Film) throws -> Film {
        let hero = hero(item.child)
        let storyboard = try storyboard(item)
        return Film(
            name: item.name, worlds: item.worlds.map(SagaFilmRulesContract.WorldCase.init), zone: item.zone,
            child: ChildCase(item.child), heroID: hero.id.uuidString, events: try item.events.map(EventCase.init),
            period: SagaFilmRulesContract.Period(item.period), now: item.now,
            storyboard: try storyboard.map(Storyboard.init),
            choices: try storyboard.map { film in try item.choices.map { try choice($0, for: film) } } ?? []
        )
    }

    private static func choice(_ item: SagaStoryboardCases.Choice, for film: SagaStoryboard) throws -> Choice {
        Choice(
            name: item.name,
            ratings: item.ratings.sorted { $0.key < $1.key }.map { id, rating in
                Rating(photoID: id, score: ContractValues.fractionText(rating.score), isUtility: rating.isUtility)
            },
            unreadable: item.unreadable.sorted(),
            photoChoices: film.photoChoices(leavingOut: item.unreadable).map {
                PhotoChoice(entryID: $0.entryID.uuidString, candidates: $0.candidates, chosen: $0.chosen)
            },
            storyboard: try Storyboard(film.choosingPhotos(by: item.ratings, leavingOut: item.unreadable))
        )
    }
}
