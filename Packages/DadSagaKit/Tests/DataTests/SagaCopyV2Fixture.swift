import Domain
import Foundation

/// What the format-2 copy in `Fixtures/SagaCopyV2` holds (ADR-0131 §5): looks 1.0 has no name for, on the dad, on a
/// child and on a removed one, beside a child with nothing chosen. Its one photo is format 1's fixture's. Recorded by
/// `SagaCopyV2Tests.record`, again only until a 1.1 build is on TestFlight.
enum SagaCopyV2Fixture {
    static let photoID = SagaCopyV1Fixture.photoIDs[0]

    static let copy: SagaCopy = {
        var (eleni, baby, iris) = (SagaCopyV1Fixture.eleni, SagaCopyV1Fixture.baby, SagaCopyV1Fixture.iris)
        eleni.look = ChildLook(hair: .pigtails, hairColor: .darkBlond, accessory: .off, glasses: .square)
        baby.look = ChildLook()
        iris.look = ChildLook(accessory: .headband)
        return SagaCopy(
            saga: StoredSaga(
                profile: PlayerProfile(
                    id: SagaCopyV1Fixture.heroID, children: [eleni, baby], heroClassID: "h-smart", dadSkinTone: .medium,
                    dadAppearance: DadAppearance(hair: .turban, hairColor: .saltAndPepper, beard: .goatee, glasses: .off),
                    hasPartner: true, removedChildren: [iris]
                ),
                events: [ProgressEvent(
                    id: SagaCopyV1Fixture.id("E0000000-0000-0000-0000-000000000021"), authorID: SagaCopyV1Fixture.heroID,
                    kind: .first(id: "f-smile"), childID: eleni.id, date: Date(timeIntervalSinceReferenceDate: 818_000_000.5),
                    note: "Χαμογέλασε", photoIDs: [photoID]
                )],
                outfit: Outfit(choices: [.care: .item("g-burp-cloth"), .play: .hidden]),
                kept: KeptStanding(titleID: "t-apprentice-dad", seenTitleID: "t-new-to-the-journey")
            ),
            answeredOccasionIDs: ["eleni/birthday/1"],
            madeAt: Date(timeIntervalSinceReferenceDate: 818_100_000.25)
        )
    }()

    static var file: URL {
        URL(filePath: #filePath).deletingLastPathComponent().appending(path: "Fixtures/SagaCopyV2/copy.dadsaga")
    }
}
