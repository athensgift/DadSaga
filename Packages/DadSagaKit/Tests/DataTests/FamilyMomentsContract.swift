import ContractCatalogSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/family-moments.json`: `FamilyMoments` on the fixture catalog, over `SagaCases` and four sagas of its
/// own, one recorded with its events in both orders. Each saga asks for every child of its events, by `uuidString`,
/// then for a child with none. `capturedFirstIDs` is a set, so ascending.
struct FamilyMomentsContract: Codable, Equatable {
    struct Moment: Codable, Equatable {
        let eventID: String
        let authorID: String
        let firstID: String
        let date: String
        let note: String?
        let photoIDs: [String]
    }

    struct ChildMoments: Codable, Equatable {
        let childID: String
        let capturedFirstIDs: [String]
        let moments: [Moment]
    }

    struct Saga: Codable, Equatable {
        let name: String
        let events: [EventCase]
        let children: [ChildMoments]
    }

    let sagas: [Saga]

    static let childWithNone = SagaCases.id("C9000000-0000-4000-8000-000000000009")

    static func recorded() async throws -> FamilyMomentsContract {
        let catalog = try await ContractCatalog.load()
        return try FamilyMomentsContract(sagas: (SagaCases.sagas() + ownSagas).map { name, events in
            let moments = FamilyMoments(events: events, catalog: catalog)
            let children = Set(events.map(\.childID)).sorted { $0.uuidString < $1.uuidString } + [childWithNone]
            return Saga(
                name: name,
                events: try events.map(EventCase.init),
                children: try children.map { child in
                    ChildMoments(
                        childID: child.uuidString,
                        capturedFirstIDs: moments.capturedFirstIDs(for: child).sorted(),
                        moments: try moments.moments(for: child).map(moment)
                    )
                }
            )
        })
    }

    /// Both parents at one instant, recorded with the events in both orders; one parent twice; two firsts of one child
    /// at one instant; a first under its former id, then under its current one; a first before birth.
    static let ownSagas: [SagaCases.Saga] = {
        let child = SagaCases.firstChild
        let noon = SagaCases.noon
        let byDad = ProgressEvent(id: SagaCases.id("F0000000-0000-4000-8000-0000000000F1"), authorID: SagaCases.dad,
                                  kind: .first(id: "f-smile"), childID: child, date: noon, note: "Dad's")
        let byPartner = ProgressEvent(id: SagaCases.id("0A000000-0000-4000-8000-0000000000F2"),
                                      authorID: SagaCases.partner, kind: .first(id: "f-smile"), childID: child,
                                      date: noon, note: "Partner's")
        let event = { (text: String, first: String, seconds: Double) in
            ProgressEvent(id: SagaCases.id(text), authorID: SagaCases.dad, kind: .first(id: first), childID: child,
                          date: noon.addingTimeInterval(seconds))
        }
        return [
            ("bothParentsOneInstant", [byDad, byPartner]),
            ("bothParentsOneInstantReversed", [byPartner, byDad]),
            ("oneParentTwice", [event("00000000-0000-4000-8000-0000000005A2", "f-smile", 60),
                                event("00000000-0000-4000-8000-0000000005A1", "f-smile", 0)]),
            ("twoFirstsOneInstant", [event("80000000-0000-4000-8000-0000000005B1", "f-smile", 0),
                                     event("10000000-0000-4000-8000-0000000005B2", "f-roll", 0)]),
            ("formerIDFirst", [event("00000000-0000-4000-8000-0000000005C2", "f-roll", 60),
                               event("00000000-0000-4000-8000-0000000005C1", "f-turn", 0),
                               event("00000000-0000-4000-8000-0000000005C3", "f-news", -86_400 * 200)])
        ]
    }()

    private static func moment(_ moment: CapturedMoment) throws -> Moment {
        Moment(
            eventID: moment.eventID.uuidString, authorID: moment.authorID.uuidString, firstID: moment.first.id,
            date: try ContractValues.instantText(moment.date), note: moment.note, photoIDs: moment.photoIDs
        )
    }
}
