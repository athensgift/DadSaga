import Domain
import Foundation

/// What `Fixtures/StoreV1` holds: the saga store as 1.0.0 (3), the build submitted for the first App Store release,
/// writes it (ADR-0060 §5), with what ADR-0065 freezes with it: the profile id, entries by both parents, a removed
/// child and an id kept in history. Recorded once by `StoreV1FixtureTests.record` and never regenerated.
enum StoreV1Fixture {
    static func id(_ text: String) -> UUID { UUID(uuidString: text) ?? UUID() }

    static let heroID = id("D1000000-0000-4000-8000-00000000000D")
    static let partnerID = id("F1000000-0000-4000-8000-00000000000F")
    static let lena = Child(
        id: id("A1000000-0000-4000-8000-00000000000A"), name: "Λένα",
        birthDay: CalendarDay(year: 2025, month: 3, day: 14), gender: .girl, skinTone: .light
    )
    /// Not born yet.
    static let baby = Child(
        id: id("B1000000-0000-4000-8000-00000000000B"), name: "Μπέμπης", birthDay: nil, gender: .boy, skinTone: .dark
    )
    /// Removed from the family (ADR-0065 §4), with an entry by the partner.
    static let iris = Child(
        id: id("C1000000-0000-4000-8000-00000000000C"), name: "Ίρις", birthDay: CalendarDay(year: 2023, month: 6, day: 1),
        gender: .girl, skinTone: .medium
    )
    static let profile = PlayerProfile(
        id: heroID, children: [lena, baby], heroClassID: "h-chef", dadSkinTone: .mediumDark,
        dadAppearance: DadAppearance(hair: .long, hairColor: .red, beard: .short, glasses: .round),
        hasPartner: false, removedChildren: [iris]
    )
    static let events = [
        ProgressEvent(id: id("E1000000-0000-0000-0000-000000000001"), authorID: heroID,
                      kind: .quest(id: "q-w0-car-seat"), childID: baby.id,
                      date: Date(timeIntervalSinceReferenceDate: 780_000_000), note: "Έτοιμο 🚗",
                      photoIDs: ["11111111-1111-4111-8111-111111111111"]),
        ProgressEvent(id: id("E1000000-0000-0000-0000-000000000002"), authorID: heroID,
                      kind: .boss(id: "b-w1-endless-cry"), childID: lena.id,
                      date: Date(timeIntervalSinceReferenceDate: 790_000_000.25),
                      photoIDs: ["22222222-2222-4222-8222-222222222222", "33333333-3333-4333-8333-333333333333"]),
        ProgressEvent(id: id("E1000000-0000-0000-0000-000000000003"), authorID: heroID,
                      kind: .first(id: "f-first-hold"), childID: lena.id,
                      date: Date(timeIntervalSinceReferenceDate: 790_100_000), note: "Τα καταφέραμε 💪\nμαζί",
                      photoIDs: ["44444444-4444-4444-8444-444444444444"]),
        ProgressEvent(id: id("E1000000-0000-0000-0000-000000000004"), authorID: partnerID,
                      kind: .first(id: "f-smile"), childID: iris.id,
                      date: Date(timeIntervalSinceReferenceDate: 790_200_000), note: "Χαμογέλασε")
    ]
    /// Recorded and then deleted, so the store's history keeps its id (ADR-0065 §5).
    static let deleted = ProgressEvent(
        id: id("E1000000-0000-0000-0000-0000000000DE"), authorID: heroID, kind: .quest(id: "q-w0-appointment"),
        childID: baby.id, date: Date(timeIntervalSinceReferenceDate: 790_300_000)
    )
    static let outfit = Outfit(choices: [.care: .item("g-burp-cloth"), .play: .hidden])
    /// A kept title whose card was closed.
    static let kept = KeptStanding(titleID: "t-new-to-the-journey", seenTitleID: "t-new-to-the-journey")

    static var directory: URL {
        URL(filePath: #filePath).deletingLastPathComponent().appending(path: "Fixtures/StoreV1")
    }
}
