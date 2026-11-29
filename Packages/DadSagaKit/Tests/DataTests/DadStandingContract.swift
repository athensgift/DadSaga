import ContractCatalogSupport
import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/dad-standing.json`: `TitleRules.reached`, `KeptStanding.keeping`, `DadStanding(progress:catalog:kept:)`
/// and `DadStanding.asOf` on the fixture catalog and on `valid/no-titles`, named by `overlay`. Titles and gear are named
/// by their current ids; a standing's `news` lists gear in title order, its `gearIDs` by slot.
struct DadStandingContract: Codable, Equatable {
    struct Reached: Codable, Equatable {
        let overlay: String?
        let cardsDone: Int
        let xp: Int
        let titleID: String?
    }

    struct TieTitle: Codable, Equatable {
        let id: String
        let order: Int
        let minCards: Int
        let minXP: Int
    }

    struct OrderTie: Codable, Equatable {
        let titles: [TieTitle]
        let cardsDone: Int
        let xp: Int
        let titleID: String?
    }

    struct Kept: Codable, Equatable {
        let titleID: String?
        let seenTitleID: String?

        init(_ kept: KeptStanding) {
            titleID = kept.titleID
            seenTitleID = kept.seenTitleID
        }

        var standing: KeptStanding { KeptStanding(titleID: titleID, seenTitleID: seenTitleID) }
    }

    struct Keeping: Codable, Equatable {
        let overlay: String?
        let kept: Kept
        let other: String?
        let result: Kept
    }

    struct News: Codable, Equatable {
        let titleID: String
        let gearIDs: [String]
    }

    struct Standing: Codable, Equatable {
        let titleID: String?
        let gearIDs: [String]
        let news: News?
        let seenAfterUndoID: String?
        let titleToKeepID: String?

        init(_ standing: DadStanding) {
            titleID = standing.title?.id
            gearIDs = standing.gear.map(\.id)
            news = standing.news.map { News(titleID: $0.title.id, gearIDs: $0.gear.map(\.id)) }
            seenAfterUndoID = standing.seenAfterUndo?.id
            titleToKeepID = standing.titleToKeep?.id
        }
    }

    struct StandingCase: Codable, Equatable {
        let name: String
        let overlay: String?
        let playerID: String
        let events: [EventCase]
        let kept: Kept
        let standing: Standing
    }

    struct AsOf: Codable, Equatable {
        let name: String
        let overlay: String?
        let playerID: String
        let events: [EventCase]
        let standing: Standing
    }

    let reached: [Reached]
    let orderTies: [OrderTie]
    let keeping: [Keeping]
    let standings: [StandingCase]
    let asOf: [AsOf]

    static let noTitles = "valid/no-titles"

    static func recorded() async throws -> DadStandingContract {
        let catalog = try await ContractCatalog.load()
        let bare = try await ContractCatalog.load(overlay: noTitles)
        return DadStandingContract(
            reached: reached(catalog, bare),
            orderTies: DadStandingCases.ties.map(orderTie),
            keeping: keeping(catalog, bare),
            standings: try standings(catalog, bare),
            asOf: try asOf(catalog, bare)
        )
    }

    static func progress(_ events: [ProgressEvent], catalog: ContentCatalog) -> DadProgress {
        DadProgress(of: DadProgressContract.player(SagaCases.dad), events: events, catalog: catalog)
    }

    private static func reached(_ catalog: ContentCatalog, _ bare: ContentCatalog) -> [Reached] {
        let near = catalog.titles.flatMap { title in
            [-1, 0, 1].flatMap { cards in [-1, 0, 1].map { (title.minCards + cards, title.minXP + $0) } }
        }
        let far = [(Int(Int32.max), Int(Int32.max)), (0, Int(Int32.max)), (Int(Int32.max), 0)]
        let ask = { (overlay: String?, titles: [DadTitle], pairs: [(Int, Int)]) in
            pairs.map { cards, xp in
                Reached(overlay: overlay, cardsDone: cards, xp: xp,
                        titleID: TitleRules.reached(cardsDone: cards, xp: xp, in: titles)?.id)
            }
        }
        return ask(nil, catalog.titles, near + far) + ask(noTitles, bare.titles, [(0, 0), (12, 600)])
    }

    private static func orderTie(_ ties: DadStandingCases.Ties) -> OrderTie {
        let titles = ties.titles.map {
            DadTitle(id: $0.id, order: $0.order, minCards: $0.minCards, minXP: $0.minXP, name: LocalizedText(el: "x", en: "x"))
        }
        return OrderTie(
            titles: ties.titles.map { TieTitle(id: $0.id, order: $0.order, minCards: $0.minCards, minXP: $0.minXP) },
            cardsDone: ties.cardsDone, xp: ties.xp,
            titleID: TitleRules.reached(cardsDone: ties.cardsDone, xp: ties.xp, in: titles)?.id
        )
    }

    private static func keeping(_ catalog: ContentCatalog, _ bare: ContentCatalog) -> [Keeping] {
        let ask = { (overlay: String?, catalog: ContentCatalog, seen: String?, cases: [DadStandingCases.Keeping]) in
            cases.map { item in
                let kept = KeptStanding(titleID: item.kept, seenTitleID: seen)
                return Keeping(overlay: overlay, kept: Kept(kept), other: item.other,
                               result: Kept(kept.keeping(titleID: item.other, catalog: catalog)))
            }
        }
        return ask(nil, catalog, "t-new", DadStandingCases.keepings) + ask(nil, catalog, nil, DadStandingCases.keepings)
            + ask(noTitles, bare, nil, DadStandingCases.noTitlesKeepings)
    }

    private static func standings(_ catalog: ContentCatalog, _ bare: ContentCatalog) throws -> [StandingCase] {
        let onCatalog = try DadStandingCases.progressions.flatMap { progression in
            let progress = progress(progression.events, catalog: catalog)
            let held = DadStanding(progress: progress, catalog: catalog, kept: KeptStanding()).title?.id ?? ""
            let kept = DadStandingCases.kept(holding: held) + (try DadStandingCases.extraKept(for: progression))
            return try kept.map { try standing(progression, overlay: nil, catalog: catalog, kept: $0) }
        }
        guard let legend = DadStandingCases.progressions.first(where: { $0.name == "legend" }) else {
            throw ContractValueError(text: "legend")
        }
        return try onCatalog + DadStandingCases.noTitlesKept.map {
            try standing(legend, overlay: noTitles, catalog: bare, kept: $0)
        }
    }

    private static func standing(
        _ progression: DadStandingCases.Progression, overlay: String?, catalog: ContentCatalog, kept: KeptStanding
    ) throws -> StandingCase {
        let standing = DadStanding(progress: progress(progression.events, catalog: catalog), catalog: catalog, kept: kept)
        return StandingCase(
            name: progression.name, overlay: overlay, playerID: SagaCases.dad.uuidString,
            events: try progression.events.map(EventCase.init), kept: Kept(kept), standing: Standing(standing)
        )
    }

    private static func asOf(_ catalog: ContentCatalog, _ bare: ContentCatalog) throws -> [AsOf] {
        let onBare = DadStandingCases.progressions.filter { ["none", "legend"].contains($0.name) }
        let ask = { (overlay: String?, catalog: ContentCatalog, progressions: [DadStandingCases.Progression]) in
            try progressions.map { progression in
                AsOf(
                    name: progression.name, overlay: overlay, playerID: SagaCases.dad.uuidString,
                    events: try progression.events.map(EventCase.init),
                    standing: Standing(.asOf(progress(progression.events, catalog: catalog), catalog: catalog))
                )
            }
        }
        return try ask(nil, catalog, DadStandingCases.progressions) + ask(noTitles, bare, onBare)
    }
}
