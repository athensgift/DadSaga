import ContractCatalogSupport
import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/timeline.json`: `Timeline.entries(from:catalog:)` on the fixture catalog, over `SagaCases`. An entry
/// names its card by the current id; equal instants keep the order of `id.uuidString`, never of Java's `UUID.compareTo`
/// (contract/README.md, "Ids, hashes and ties").
struct TimelineContract: Codable, Equatable {
    struct Entry: Codable, Equatable {
        let id: String
        let authorID: String
        let kind: String
        let contentID: String
        let childID: String
        let date: String
        let note: String?
        let photoIDs: [String]
        let xp: Int
    }

    struct Saga: Codable, Equatable {
        let name: String
        let events: [EventCase]
        let entries: [Entry]
    }

    let sagas: [Saga]

    static func recorded() async throws -> TimelineContract {
        let catalog = try await ContractCatalog.load()
        return try TimelineContract(sagas: SagaCases.sagas().map { name, events in
            Saga(
                name: name,
                events: try events.map(EventCase.init),
                entries: try Timeline.entries(from: events, catalog: catalog).map(entry)
            )
        })
    }

    private static func entry(_ entry: TimelineEntry) throws -> Entry {
        let kind: String
        let contentID: String
        switch entry.kind {
        case .quest(let quest): (kind, contentID) = ("quest", quest.id)
        case .boss(let boss): (kind, contentID) = ("boss", boss.id)
        case .first(let first): (kind, contentID) = ("first", first.id)
        }
        return Entry(
            id: entry.id.uuidString, authorID: entry.authorID.uuidString, kind: kind, contentID: contentID,
            childID: entry.childID.uuidString, date: try ContractValues.instantText(entry.date), note: entry.note,
            photoIDs: entry.photoIDs, xp: entry.xp
        )
    }
}
