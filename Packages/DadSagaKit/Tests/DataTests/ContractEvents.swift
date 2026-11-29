import ContractTestSupport
import Domain
import Foundation

/// A `ProgressEvent` as the rule goldens write it: its id, author, kind (`quest`, `boss` or `first`), content id, child,
/// instant, note and photo ids. A missing note is a missing key; an empty one is `""`.
struct EventCase: Codable, Equatable {
    let id: String
    let authorID: String
    let kind: String
    let contentID: String
    let childID: String
    let date: String
    let note: String?
    let photoIDs: [String]

    init(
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

    init(_ event: ProgressEvent) throws {
        id = event.id.uuidString
        authorID = event.authorID.uuidString
        (kind, contentID) = SagaCases.kind(event.kind)
        childID = event.childID.uuidString
        date = try ContractValues.instantText(event.date)
        note = event.note
        photoIDs = event.photoIDs
    }

    func event() throws -> ProgressEvent {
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
}

/// The sagas `timeline.json` and `family-moments.json` both record: hand-written ones for each trap, then one seeded
/// saga, written out in full so the Kotlin replay needs no generator.
enum SagaCases {
    typealias Saga = (name: String, events: [ProgressEvent])

    static let dad = id("D0000000-0000-4000-8000-00000000000D")
    static let partner = id("B0000000-0000-4000-8000-00000000000B")
    /// A player with no entries in any saga.
    static let stranger = id("E0000000-0000-4000-8000-00000000000E")
    static let firstChild = id("C1000000-0000-4000-8000-000000000001")
    static let secondChild = id("C2000000-0000-4000-8000-000000000002")
    static let thirdChild = id("C3000000-0000-4000-8000-000000000003")
    /// A child no saga has an entry for.
    static let childWithNone = id("C9000000-0000-4000-8000-000000000009")
    static let noon = instant("2025-06-11T12:00:00Z")

    static func sagas() -> [Saga] {
        [("empty", []), ("ties", ties), ("renamedRetiredUnknown", renamedRetiredUnknown), ("twoParents", twoParents),
         ("notesAndPhotos", notesAndPhotos), ("dates", dates), ("seeded", seeded())]
    }

    /// Ids whose order as strings and as Java's two signed `long`s disagree: in the high half (`0A…` and `F0…`), in the
    /// low half (`…-0123-…` and `…-8123-…`, the first not RFC 4122's variant, which both sides still read), and a
    /// digit against a letter. Six at one instant, one a second before and one a second after.
    static let tiedIDs = [
        "F0000000-0000-4000-8000-000000000001", "0A000000-0000-4000-8000-000000000001",
        "12345678-9ABC-4DEF-8123-456789ABCDEF", "12345678-9ABC-4DEF-0123-456789ABCDEF",
        "A0000000-0000-4000-8000-000000000001", "9FFFFFFF-0000-4000-8000-000000000001"
    ]

    private static var ties: [ProgressEvent] {
        let kinds: [ProgressEvent.Kind] = [
            .quest(id: "q-w1-rock"), .boss(id: "b-w1-nights"), .first(id: "f-smile"), .quest(id: "q-w1-walk"),
            .first(id: "f-roll"), .boss(id: "b-w2-teeth")
        ]
        let tied = zip(tiedIDs, kinds).map { text, kind in
            ProgressEvent(id: id(text), authorID: dad, kind: kind, childID: firstChild, date: noon)
        }
        return tied + [
            ProgressEvent(id: id("00000000-0000-4000-8000-0000000000A1"), authorID: dad, kind: .quest(id: "q-w1-hum"),
                          childID: firstChild, date: noon.addingTimeInterval(1)),
            ProgressEvent(id: id("FFFFFFFF-FFFF-4FFF-BFFF-FFFFFFFFFFB1"), authorID: dad, kind: .quest(id: "q-w1-nap"),
                          childID: firstChild, date: noon.addingTimeInterval(-1))
        ]
    }

    /// Former ids listed under the current one, a retired card listed, and unknown ones skipped: a quest, a boss and a
    /// first no catalog has, and a world's id used as a quest's.
    private static var renamedRetiredUnknown: [ProgressEvent] {
        let kinds: [ProgressEvent.Kind] = [
            .quest(id: "q-w1-older"), .quest(id: "q-w1-oldest"), .quest(id: "q-w1-old"), .quest(id: "q-w2-pause"),
            .boss(id: "b-w1-team"), .first(id: "f-turn"), .first(id: "f-old"), .quest(id: "q-gone"),
            .boss(id: "b-gone"), .first(id: "f-gone"), .quest(id: "w1-nest")
        ]
        return kinds.enumerated().map { index, kind in
            ProgressEvent(id: numbered(0x100 + index), authorID: dad, kind: kind, childID: firstChild,
                          date: noon.addingTimeInterval(Double(index) * 3600))
        }
    }

    /// `f-smile` by both parents for one child at different instants and for another at one instant; a boss twice by
    /// one parent and once by the other; a quest three times.
    private static var twoParents: [ProgressEvent] {
        // swiftlint:disable:next large_tuple
        let rows: [(UUID, ProgressEvent.Kind, UUID, Double)] = [
            (partner, .first(id: "f-smile"), firstChild, 0), (dad, .first(id: "f-smile"), firstChild, 86_400),
            (dad, .first(id: "f-smile"), secondChild, 0), (partner, .first(id: "f-smile"), secondChild, 0),
            (dad, .boss(id: "b-w1-nights"), firstChild, 3600), (dad, .boss(id: "b-w1-nights"), firstChild, 7200),
            (partner, .boss(id: "b-w1-nights"), firstChild, 10_800), (dad, .quest(id: "q-w1-rock"), firstChild, 60),
            (dad, .quest(id: "q-w1-rock"), firstChild, 120), (partner, .quest(id: "q-w1-rock"), firstChild, 180)
        ]
        return rows.enumerated().map { index, row in
            ProgressEvent(id: numbered(0x200 + index), authorID: row.0, kind: row.1, childID: row.2,
                          date: noon.addingTimeInterval(row.3))
        }
    }

    /// No note, an empty one, Greek with an emoji, one with a newline; no photo, one, and five (ids as the app makes
    /// them, and one that isn't a UUID, passed through as it is). Each a first of its own, so each is a moment too.
    private static var notesAndPhotos: [ProgressEvent] {
        let photos = (1...5).map { "E\($0)000000-0000-4000-8000-000000000000" }
        let rows: [(String?, [String])] = [
            (nil, []), ("", ["p1"]), ("Πρώτη βόλτα στη θάλασσα 🌊", Array(photos.prefix(1))),
            ("Line one\nLine two", photos)
        ]
        return rows.enumerated().map { index, row in
            ProgressEvent(id: numbered(0x300 + index), authorID: dad,
                          kind: .first(id: ["f-smile", "f-word", "f-roll", "f-scan"][index]), childID: firstChild,
                          date: noon.addingTimeInterval(Double(index) * 60), note: row.0, photoIDs: row.1)
        }
    }

    /// Before 1970, before Swift's 2001 epoch, on it, and far ahead, given out of order.
    private static var dates: [ProgressEvent] {
        ["2100-01-01T00:00:00Z", "1969-07-20T20:17:40Z", "2001-01-01T00:00:00Z", "2000-12-31T23:59:59Z"]
            .enumerated().map { index, text in
                ProgressEvent(id: numbered(0x400 + index), authorID: dad, kind: .quest(id: "q-w1-rock"),
                              childID: firstChild, date: instant(text))
            }
    }

    /// 48 events from a fixed seed: random 128-bit ids with no version bits forced, two authors, three children, ids
    /// drawn from the catalog's current, former and unknown ones, dates from six instants so most share one.
    private static func seeded() -> [ProgressEvent] {
        var random = SplitMix64(seed: 20_261_129)
        let kinds: [ProgressEvent.Kind] = [
            .quest(id: "q-w1-rock"), .quest(id: "q-w1-older"), .quest(id: "q-w2-wait"), .quest(id: "q-gone"),
            .boss(id: "b-w1-nights"), .boss(id: "b-w1-team"), .boss(id: "b-w2-teeth"), .first(id: "f-smile"),
            .first(id: "f-turn"), .first(id: "f-roll"), .first(id: "f-word"), .first(id: "f-gone")
        ]
        let authors = [dad, partner]
        let children = [firstChild, secondChild, thirdChild]
        let instants = (0..<6).map { noon.addingTimeInterval(Double($0) * 86_400) }
        return (0..<48).map { _ in
            let high = random.next()
            let low = random.next()
            let bytes = (0..<8).map { UInt8(truncatingIfNeeded: high >> (56 - 8 * $0)) }
                + (0..<8).map { UInt8(truncatingIfNeeded: low >> (56 - 8 * $0)) }
            let id = UUID(uuid: (bytes[0], bytes[1], bytes[2], bytes[3], bytes[4], bytes[5], bytes[6], bytes[7],
                                 bytes[8], bytes[9], bytes[10], bytes[11], bytes[12], bytes[13], bytes[14], bytes[15]))
            return ProgressEvent(
                id: id,
                authorID: authors[Int(random.next() % 2)],
                kind: kinds[Int(random.next() % UInt64(kinds.count))],
                childID: children[Int(random.next() % 3)],
                date: instants[Int(random.next() % 2 == 0 ? 0 : random.next() % 6)]
            )
        }
    }

    /// Whether two ids order differently as strings and as Java's `UUID.compareTo`, two signed big-endian halves.
    static func ordersDiffer(_ lhs: UUID, _ rhs: UUID) -> Bool {
        let byString = lhs.uuidString < rhs.uuidString
        let left = halves(lhs)
        let right = halves(rhs)
        let bySigned = left.high != right.high ? left.high < right.high : left.low < right.low
        return lhs != rhs && byString != bySigned
    }

    private static func halves(_ id: UUID) -> (high: Int64, low: Int64) {
        let bytes = withUnsafeBytes(of: id.uuid) { Array($0) }
        let value = { (range: Range<Int>) in bytes[range].reduce(UInt64(0)) { $0 << 8 | UInt64($1) } }
        return (Int64(bitPattern: value(0..<8)), Int64(bitPattern: value(8..<16)))
    }

    static func id(_ text: String) -> UUID {
        guard let id = try? ContractValues.uuid(text) else { preconditionFailure(text) }
        return id
    }

    /// A kind as the goldens write it: `quest`, `boss` or `first`, and the content id as recorded.
    static func kind(_ kind: ProgressEvent.Kind) -> (kind: String, contentID: String) {
        switch kind {
        case .quest(let id): ("quest", id)
        case .boss(let id): ("boss", id)
        case .first(let id): ("first", id)
        }
    }

    static func numbered(_ number: Int) -> UUID {
        id(String(format: "00000000-0000-4000-8000-%012X", number))
    }

    static func instant(_ text: String) -> Date {
        guard let date = try? ContractValues.instant(text) else { preconditionFailure(text) }
        return date
    }
}

/// SplitMix64 (Steele, Lea and Flood, 2014): a fixed seed gives the same numbers on every Mac. Only ever a local `var`.
struct SplitMix64 {
    private var state: UInt64

    init(seed: UInt64) {
        state = seed
    }

    mutating func next() -> UInt64 {
        state &+= 0x9E37_79B9_7F4A_7C15
        var value = state
        value = (value ^ (value >> 30)) &* 0xBF58_476D_1CE4_E5B9
        value = (value ^ (value >> 27)) &* 0x94D0_49BB_1331_11EB
        return value ^ (value >> 31)
    }
}
