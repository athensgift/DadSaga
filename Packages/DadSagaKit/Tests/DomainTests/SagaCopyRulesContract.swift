import ContractDomainSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/saga-copy-rules.json`: `SagaCopyRules.checked(_:)`, what a saga from a copy must be whatever the
/// copy's file is (ADR-0057 §7, ADR-0065 §5), and `StoredSaga.replacingPhotoIDs(_:)`. The file's own limits (sizes,
/// pixels, checksums, versions) are each format's and aren't here (ADR-0084 §4).
struct SagaCopyRulesContract: Codable, Equatable {
    /// A stored saga as the golden writes it. Its hero, wardrobe and kept standing are read by no rule recorded.
    struct Saga: Codable, Equatable, Sendable {
        let playerID: String
        let children: [ChildCase]
        let removedChildren: [ChildCase]
        let events: [EventCase]

        init(_ saga: StoredSaga) throws {
            playerID = saga.profile.id.uuidString
            children = saga.profile.children.map(ChildCase.init)
            removedChildren = saga.profile.removedChildren.map(ChildCase.init)
            events = try saga.events.map(EventCase.init)
        }
    }

    /// The case name of a `SagaCopyRuleError`.
    struct Refusal: Codable, Equatable {
        let code: String
    }

    struct Checked: Codable, Equatable {
        let name: String
        let saga: Saga
        /// Missing when the saga passes.
        let error: Refusal?
    }

    struct Photos: Codable, Equatable {
        let name: String
        let saga: Saga
        let newIDs: [String: String]
        let photoIDs: [String]
        let replaced: [EventCase]
    }

    let checked: [Checked]
    let photos: [Photos]

    static func recorded() throws -> SagaCopyRulesContract {
        try SagaCopyRulesContract(
            checked: SagaCopyCases.checked.map { name, saga in
                Checked(name: name, saga: try Saga(saga), error: refusal(saga))
            },
            photos: SagaCopyCases.photos.map { photo in
                Photos(
                    name: photo.name, saga: try Saga(photo.saga), newIDs: photo.newIDs, photoIDs: photo.saga.photoIDs,
                    replaced: try photo.saga.replacingPhotoIDs(photo.newIDs).events.map(EventCase.init)
                )
            }
        )
    }

    static func refusal(_ saga: StoredSaga) -> Refusal? {
        do {
            try SagaCopyRules.checked(saga)
            return nil
        } catch {
            return Refusal(code: "\(error)")
        }
    }
}
