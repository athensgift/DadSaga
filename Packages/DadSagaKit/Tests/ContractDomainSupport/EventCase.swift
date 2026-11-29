import ContractTestSupport
import Domain
import Foundation

/// A `ProgressEvent` as the rule goldens write it: its id, author, kind (`quest`, `boss` or `first`), content id, child,
/// instant, note and photo ids. A missing note is a missing key; an empty one is `""`.
public struct EventCase: Codable, Equatable, Sendable {
    public let id: String
    public let authorID: String
    public let kind: String
    public let contentID: String
    public let childID: String
    public let date: String
    public let note: String?
    public let photoIDs: [String]

    public init(
        id: String, authorID: String, kind: String, contentID: String, childID: String, date: String, note: String?,
        photoIDs: [String]
    ) {
        self.id = id
        self.authorID = authorID
        self.kind = kind
        self.contentID = contentID
        self.childID = childID
        self.date = date
        self.note = note
        self.photoIDs = photoIDs
    }

    public init(_ event: ProgressEvent) throws {
        id = event.id.uuidString
        authorID = event.authorID.uuidString
        (kind, contentID) = Self.names(of: event.kind)
        childID = event.childID.uuidString
        date = try ContractValues.instantText(event.date)
        note = event.note
        photoIDs = event.photoIDs
    }

    public func event() throws -> ProgressEvent {
        let kind: ProgressEvent.Kind
        switch self.kind {
        case "quest": kind = .quest(id: contentID)
        case "boss": kind = .boss(id: contentID)
        case "first": kind = .first(id: contentID)
        default: throw ContractValueError(text: self.kind)
        }
        return ProgressEvent(
            id: try ContractValues.uuid(id), authorID: try ContractValues.uuid(authorID), kind: kind,
            childID: try ContractValues.uuid(childID), date: try ContractValues.instant(date), note: note,
            photoIDs: photoIDs
        )
    }

    /// A kind as the goldens write it: `quest`, `boss` or `first`, and the content id as recorded.
    public static func names(of kind: ProgressEvent.Kind) -> (kind: String, contentID: String) {
        switch kind {
        case .quest(let id): ("quest", id)
        case .boss(let id): ("boss", id)
        case .first(let id): ("first", id)
        }
    }
}
