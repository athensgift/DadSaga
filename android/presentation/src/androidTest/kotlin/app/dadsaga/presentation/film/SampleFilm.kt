package app.dadsaga.presentation.film

import app.dadsaga.application.Soundtrack
import app.dadsaga.application.SoundtrackLicence
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroItem
import app.dadsaga.heroart.HeroStyle
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.home.Companion
import app.dadsaga.presentation.home.HomeHero
import app.dadsaga.presentation.shared.CompanionStage
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import app.dadsaga.domain.LocalizedText as ContentText

/** A sample family's cards, as the script builder makes them: Νίκος and his dad, in the test's films. */
internal object SampleFilm {
    val music =
        Soundtrack(
            "theme",
            ContentText(el = "Θέμα", en = "Theme"),
            ContentText(el = "Απαλό", en = "Gentle"),
            artist = "DadSaga",
            licence = SoundtrackLicence.CC0,
            audio = "theme.m4a",
        )

    fun family(stage: CompanionStage = CompanionStage.BABY) =
        SagaFilmFamily(
            HomeHero(
                HeroStyle.HERO,
                AvatarSkin.MEDIUM_LIGHT,
                HeroFeatures(hairColor = AvatarSkin.MEDIUM_LIGHT.naturalHair),
                listOf(HeroItem.BLOCKS),
                medals = 2,
            ),
            Companion(
                UUID(0, 1),
                LocalizedText.Verbatim("Νίκος"),
                stage,
                ChildGender.BOY,
                AvatarSkin.LIGHT,
                ChildFeatures.STANDARD,
                emptySet(),
            ),
        )

    val opening =
        SagaFilmCard.Opening(
            LocalizedText.Verbatim("Νίκος"),
            Strings.year(1),
            LocalizedText.MonthSpan(
                LocalDate.of(2025, 3, 1).atStartOfDay(ZoneOffset.UTC).toInstant(),
                LocalDate.of(2026, 3, 1).atStartOfDay(ZoneOffset.UTC).toInstant(),
                ZoneOffset.UTC,
            ),
            family(),
        )

    val chapter =
        SagaFilmCard.Chapter(
            Strings.chapter(1),
            LocalizedText.Bilingual(el = "Ο κόσμος του μωρού", en = "The baby's world"),
            LocalizedText.Bilingual(el = "Μικρά βήματα, μεγάλες στιγμές", en = "Small steps, big moments"),
        )

    fun first(photoID: String?) =
        SagaFilmCard.First(
            "👣",
            LocalizedText.Bilingual(el = "Πρώτα βήματα", en = "First steps"),
            LocalizedText.LongDay(LocalDate.of(2026, 1, 12)),
            "Στο σαλόνι, με τη γιαγιά",
            photoID,
        )

    fun boss(photoID: String?) =
        SagaFilmCard.Boss(
            LocalizedText.Bilingual(el = "Νικητής της νύχτας", en = "Night victor"),
            LocalizedText.Bilingual(el = "Το πρώτο κρυολόγημα", en = "The first cold"),
            LocalizedText.LongDay(LocalDate.of(2025, 11, 3)),
            photoID,
        )

    val credits =
        SagaFilmCard.Credits(
            listOf(
                SagaFilmCreditLine(Strings.starring, LocalizedText.Verbatim("Νίκος")),
                SagaFilmCreditLine(Strings.theHero, LocalizedText.Bilingual(el = "Ήρωας", en = "Hero")),
                SagaFilmCreditLine(Strings.together, LocalizedText.Joined(listOf(Strings.questsCount(12)), " · ")),
                SagaFilmCreditLine(
                    Strings.music,
                    LocalizedText.Joined(listOf(LocalizedText.Verbatim("Theme"), Strings.publicDomainCc0), " · "),
                ),
            ),
            Strings.madeWithDadsaga,
        )

    fun script(
        scenes: List<SagaFilmScene>,
        format: SagaFilmFormat = SagaFilmFormat.VERTICAL,
    ) = SagaFilmScript(format, reduceMotion = false, scenes, music, "DadSaga-Nikos")
}
