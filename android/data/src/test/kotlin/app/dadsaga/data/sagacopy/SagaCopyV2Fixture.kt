package app.dadsaga.data.sagacopy

import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCopy
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone
import app.dadsaga.domain.StoredSaga
import java.io.File
import java.time.Instant

/**
 * What the format-2 copy in `src/test/resources/sagacopy/v2` holds (ADR-0131 §5), iOS's `SagaCopyV2Fixture`: looks 1.0
 * has no name for, on the dad, on a child and on a removed one, beside a child with nothing chosen. Its one photo is
 * format 1's fixture's. Recorded by `SagaCopyV2Tests`, again only until a 1.1 build is sent to Play.
 */
internal object SagaCopyV2Fixture {
    const val APP = "1.1.0 (0)"
    val file = File("src/test/resources/sagacopy/v2/copy.zip")
    val photoID = SagaCopyFixture.photoIDs[0]

    private val eleni =
        SagaCopyFixture.eleni.copy(
            look =
                ChildLook(
                    ChildLook.Hair.PIGTAILS,
                    ChildLook.HairColor.DARK_BLOND,
                    ChildLook.Accessory.OFF,
                    ChildLook.Glasses.SQUARE,
                ),
        )

    val copy =
        SagaCopy(
            saga =
                StoredSaga(
                    profile =
                        PlayerProfile(
                            id = SagaCopyFixture.heroID,
                            children = listOf(eleni, SagaCopyFixture.baby),
                            heroClassID = "h-smart",
                            dadSkinTone = SkinTone.MEDIUM,
                            dadAppearance =
                                DadAppearance(
                                    DadAppearance.Hair.TURBAN,
                                    DadAppearance.HairColor.SALT_AND_PEPPER,
                                    DadAppearance.Beard.GOATEE,
                                    DadAppearance.Glasses.OFF,
                                ),
                            hasPartner = true,
                            removedChildren =
                                listOf(
                                    SagaCopyFixture.iris.copy(
                                        look = ChildLook(accessory = ChildLook.Accessory.HEADBAND),
                                    ),
                                ),
                        ),
                    events =
                        listOf(
                            ProgressEvent(
                                id = SagaCopyFixture.id("E0000000-0000-0000-0000-000000000021"),
                                authorID = SagaCopyFixture.heroID,
                                kind = ProgressEvent.Kind.First("f-smile"),
                                childID = eleni.id,
                                date = Instant.parse("2026-12-03T17:33:20.500Z"),
                                note = "Χαμογέλασε",
                                photoIDs = listOf(photoID),
                            ),
                        ),
                    outfit =
                        Outfit(
                            mapOf(
                                Skill.CARE to OutfitChoice.Item("g-burp-cloth"),
                                Skill.PLAY to OutfitChoice.Hidden,
                            ),
                        ),
                    kept = KeptStanding(titleID = "t-apprentice-dad", seenTitleID = "t-new-to-the-journey"),
                ),
            answeredOccasionIDs = setOf("eleni/birthday/1"),
            madeAt = Instant.parse("2026-12-04T21:20:00.250Z"),
        )

    /** The fixture's copy as this build writes it. */
    fun written(): ByteArray = CopyFiles.written(copy, APP)
}
