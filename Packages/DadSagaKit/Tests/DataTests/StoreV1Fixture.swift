import Domain
import Foundation

/// What `Fixtures/StoreV1` holds: the saga store as the code of 1.0.0 (3), the build submitted for the first App Store
/// release, writes it (ADR-0060 §5), with what ADR-0065 freezes with it: the profile id, entries by both parents, a
/// removed child and ids kept in history. Recorded once by `StoreV1FixtureTests.record`, through `LocalStore.live(in:)`
/// with the Mac's SwiftData under `swift test` (the app runs it on iOS 26 and later), and never regenerated.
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
        dadAppearance: DadAppearance(hair: .long, hairColor: .red, beard: .short, glasses: .roundUnderHeros),
        hasPartner: true, removedChildren: [iris]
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
    /// Added, removed from the family and deleted for good, so the store's history keeps its id (ADR-0065 §4, §5).
    static let goneForGood = Child(
        id: id("C2000000-0000-4000-8000-00000000000C"), name: "Άλκης", birthDay: CalendarDay(year: 2024, month: 1, day: 9)
    )
    /// Recorded and then deleted, so the store's history keeps its id (ADR-0065 §5).
    static let deleted = ProgressEvent(
        id: id("E1000000-0000-0000-0000-0000000000DE"), authorID: heroID, kind: .quest(id: "q-w0-appointment"),
        childID: baby.id, date: Date(timeIntervalSinceReferenceDate: 790_300_000)
    )
    static let outfit = Outfit(choices: [.care: .item("g-burp-cloth"), .play: .hidden])
    /// Chosen and then set back to automatic, which deletes its row, so the history keeps the skill (ADR-0065 §5).
    static let resetSkill = Skill.patience
    /// A kept title, and the closed card of the one before it: two ids, so a swap of the two columns shows.
    static let kept = KeptStanding(titleID: "t-apprentice-dad", seenTitleID: "t-new-to-the-journey")

    /// `DadSaga.store` with its `-wal` and `-shm`: the rows are in the `-wal`, so the three files always go together.
    static var directory: URL {
        URL(filePath: #filePath).deletingLastPathComponent().appending(path: "Fixtures/StoreV1")
    }
}
