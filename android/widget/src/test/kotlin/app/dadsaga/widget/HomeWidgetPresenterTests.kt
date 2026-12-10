package app.dadsaga.widget

import app.dadsaga.application.AppLink
import app.dadsaga.application.WeeklyHighlights
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.CapturedMoment
import app.dadsaga.domain.Child
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.localization.Strings
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import app.dadsaga.localization.LocalizedText as ShownText

/**
 * Swift's `HomeWidgetPresenterTests`. The presenter knows no language (ADR-0114 §2), so a text is compared before it is
 * resolved.
 */
class HomeWidgetPresenterTests {
    private val child = Child(name = "Λένα", birthDay = CalendarDay.of(2023, 11, 14))
    private val quest =
        Quest(
            id = "q-w1-skin-to-skin",
            worldID = "w1",
            title = LocalizedText(el = "Ώρα αγκαλιάς", en = "Cuddle time"),
            description = LocalizedText(el = "x", en = "x"),
            skill = Skill.CARE,
            xp = 15,
            minAgeMonths = 0,
        )
    private val moment =
        CapturedMoment(
            eventID = UUID.randomUUID(),
            authorID = UUID.randomUUID(),
            first =
                FirstMoment(
                    id = "f-steps",
                    order = 1,
                    emoji = "👣",
                    title = LocalizedText(el = "Πρώτα βήματα", en = "First steps"),
                    xp = 30,
                    companionTrait = null,
                ),
            date = Instant.parse("2026-05-28T22:30:00Z"),
            note = "Ιδιωτικό σημείωμα",
            photoIDs = listOf("p1"),
        )
    private val sut = HomeWidgetPresenter { ZoneOffset.UTC }

    private fun highlights(
        slot: WeeklyHighlights.QuestSlot = WeeklyHighlights.QuestSlot.Suggested(quest, isDone = false),
        moment: CapturedMoment? = null,
        photo: ByteArray? = null,
        childCount: Int = 1,
    ) = WeeklyHighlights(
        child = child,
        childCount = childCount,
        quest = slot,
        latestMoment = moment,
        momentPhoto = photo,
        validUntil = Instant.MAX,
    )

    private fun HomeWidgetPresenter.tiles(
        highlights: WeeklyHighlights,
        showsPhoto: Boolean = true,
    ) = content(highlights, showsPhoto) as HomeWidgetContent.Tiles

    @Test
    fun `given the weekly quest not done yet, when presenting, then title and skill, no XP, and nothing more`() {
        assertEquals(
            HomeWidgetContent.QuestTile(
                header = Strings.questOfTheWeek,
                title = ShownText.Bilingual(el = "Ώρα αγκαλιάς", en = "Cuddle time"),
                skill = Strings.care,
                doneText = null,
                link = AppLink.Quest(quest.id, child.id),
            ),
            sut.tiles(highlights()).quest,
        )
    }

    @Test
    fun `given the weekly quest done this week, when presenting, then it says so calmly`() {
        val done = WeeklyHighlights.QuestSlot.Suggested(quest, isDone = true)

        assertEquals(Strings.doneThisWeek, sut.tiles(highlights(done)).quest.doneText)
    }

    @Test
    fun `given a child older than every world, when presenting, then adventures are coming and the tap opens home`() {
        val tile = sut.tiles(highlights(WeeklyHighlights.QuestSlot.ComingSoon)).quest

        assertEquals(Strings.adventuresComingSoon, tile.title)
        assertNull(tile.skill)
        assertNull(tile.doneText)
        assertEquals(AppLink.Child(child.id), tile.link)
    }

    @Test
    fun `given no moment yet, when presenting, then a neutral line shows and nothing is expected`() {
        assertEquals(
            HomeWidgetContent.MomentTile(
                header = Strings.legendaryMoment,
                emoji = "⭐️",
                title = Strings.momentsEmpty,
                date = null,
                photo = null,
                link = AppLink.Child(child.id),
            ),
            sut.tiles(highlights()).moment,
        )
    }

    @Test
    fun `given a moment with a photo, when presenting, then it shows the photo and never the note`() {
        val content = sut.tiles(highlights(moment = moment, photo = "jpeg".toByteArray()))

        assertEquals(
            HomeWidgetContent.MomentTile(
                header = Strings.legendaryMoment,
                emoji = "👣",
                title = ShownText.Bilingual(el = "Πρώτα βήματα", en = "First steps"),
                date = ShownText.Day(LocalDate.of(2026, 5, 28)),
                photo = WidgetPhoto("jpeg".toByteArray()),
                link = AppLink.Moment(moment.eventID, child.id),
            ),
            content.moment,
        )
        assertFalse(content.toString().contains("Ιδιωτικό σημείωμα"))
    }

    @Test
    fun `given photos switched off, when presenting, then the moment shows without its photo`() {
        val tile = sut.tiles(highlights(moment = moment, photo = "jpeg".toByteArray()), showsPhoto = false).moment

        assertNull(tile.photo)
        assertEquals(ShownText.Bilingual(el = "Πρώτα βήματα", en = "First steps"), tile.title)
    }

    @Test
    fun `given no family yet, when presenting, then it asks to open the app`() {
        assertEquals(
            HomeWidgetContent.Message(Strings.openDadsagaToStartThe),
            sut.content(highlights = null, showsPhoto = true),
        )
    }

    @Test
    fun `given one child or several, when presenting, then the name shows only with siblings`() {
        assertNull(sut.tiles(highlights()).childName)
        assertEquals("Λένα", sut.tiles(highlights(childCount = 2)).childName)
    }

    @Test
    fun `given the widget picker, when presenting the sample, then it carries no family data`() {
        val sample = sut.sample(LocalDate.of(2026, 12, 10)) as HomeWidgetContent.Tiles

        assertNull(sample.childName)
        assertEquals(Strings.cuddleTime, sample.quest.title)
        assertEquals(ShownText.Day(LocalDate.of(2026, 12, 10)), sample.moment.date)
        assertNull(sample.moment.photo)
        assertNull(sample.quest.link)
        assertNull(sample.moment.link)
    }

    @Test
    fun `given the phone's zone changes, when presenting again, then the moment's day is the new zone's`() {
        var zone: ZoneId = ZoneOffset.UTC
        val sut = HomeWidgetPresenter { zone }
        assertEquals(ShownText.Day(LocalDate.of(2026, 5, 28)), sut.tiles(highlights(moment = moment)).moment.date)

        zone = ZoneId.of("Europe/Athens")

        assertEquals(ShownText.Day(LocalDate.of(2026, 5, 29)), sut.tiles(highlights(moment = moment)).moment.date)
    }

    @Test
    fun `given two photos, when compared, then they are equal by their bytes`() {
        assertEquals(WidgetPhoto(byteArrayOf(1, 2)), WidgetPhoto(byteArrayOf(1, 2)))
        assertEquals(WidgetPhoto(byteArrayOf(1, 2)).hashCode(), WidgetPhoto(byteArrayOf(1, 2)).hashCode())
        assertNotEquals(WidgetPhoto(byteArrayOf(1, 2)), WidgetPhoto(byteArrayOf(1, 3)))
    }
}
