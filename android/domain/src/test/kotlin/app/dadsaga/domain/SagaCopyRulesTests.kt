package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

/** The Swift core's `SagaCopyRulesTests`: what a saga from a copy must be before it replaces the one on the phone. */
class SagaCopyRulesTests {
    private val lena = Child(name = "Λένα", birthDay = day(2023, 11, 14))
    private val nikos = Child(name = "Νίκος", birthDay = null)

    private fun saga(
        children: List<Child> = listOf(lena),
        removed: List<Child> = emptyList(),
        events: List<ProgressEvent> = emptyList(),
    ): StoredSaga =
        StoredSaga(
            profile = PlayerProfile(testDad, children, heroClassID = "h-chef", removedChildren = removed),
            events = events,
            outfit = Outfit(),
            kept = KeptStanding(),
        )

    private fun entry(
        photos: List<String> = emptyList(),
        child: UUID = lena.id,
        id: UUID = UUID.randomUUID(),
    ) = ProgressEvent(id, testDad, ProgressEvent.Kind.First("f-steps"), child, Instant.EPOCH, photoIDs = photos)

    private fun refused(saga: StoredSaga): SagaCopyRuleError =
        assertThrows<SagaCopyRuleException> { SagaCopyRules.checked(saga) }.error

    @Test
    fun `given one, four or six children with their own ids, when checked, then the saga passes`() {
        SagaCopyRules.checked(saga(listOf(lena)))
        SagaCopyRules.checked(
            saga(listOf(lena, nikos, Child(name = "Α", birthDay = null), Child(name = "Β", birthDay = null))),
        )
        SagaCopyRules.checked(saga((1..6).map { Child(name = "Παιδί $it", birthDay = null) }))
    }

    @Test
    fun `given no child, or only removed ones, when checked, then it is refused`() {
        assertEquals(SagaCopyRuleError.NO_CHILD, refused(saga(emptyList())))
        assertEquals(SagaCopyRuleError.NO_CHILD, refused(saga(emptyList(), removed = listOf(lena))))
    }

    @Test
    fun `given a removed child, when checked, then it passes, but not with a family child's id or no name`() {
        SagaCopyRules.checked(saga(listOf(lena), removed = listOf(nikos)))
        val twin = Child(id = lena.id, name = "Άλλη", birthDay = null)
        assertEquals(SagaCopyRuleError.DUPLICATE_CHILD, refused(saga(removed = listOf(twin))))
        assertEquals(
            SagaCopyRuleError.EMPTY_CHILD_NAME,
            refused(saga(removed = listOf(Child(name = " ", birthDay = null)))),
        )
    }

    @Test
    fun `given entries by two authors, when checked, then it passes`() {
        val partners =
            ProgressEvent(
                authorID = UUID.randomUUID(),
                kind = ProgressEvent.Kind.Boss("b-colic"),
                childID = lena.id,
                date = Instant.now(),
            )
        SagaCopyRules.checked(saga(events = listOf(entry(), partners)))
    }

    @Test
    fun `given two children with one id or an empty name, when checked, then it is refused`() {
        val twin = Child(id = lena.id, name = "Άλλη", birthDay = null)
        assertEquals(SagaCopyRuleError.DUPLICATE_CHILD, refused(saga(listOf(lena, twin))))
        assertEquals(SagaCopyRuleError.EMPTY_CHILD_NAME, refused(saga(listOf(Child(name = "  ", birthDay = null)))))
        // Foundation trims the zero width space; Kotlin's isBlank() doesn't.
        assertEquals(SagaCopyRuleError.EMPTY_CHILD_NAME, refused(saga(listOf(Child(name = "\u200B", birthDay = null)))))
    }

    @Test
    fun `given two entries with one id, six photos on one, or one photo on two, when checked, then it is refused`() {
        val id = UUID.randomUUID()
        assertEquals(SagaCopyRuleError.DUPLICATE_ENTRY, refused(saga(events = listOf(entry(id = id), entry(id = id)))))
        assertEquals(
            SagaCopyRuleError.TOO_MANY_PHOTOS,
            refused(saga(events = listOf(entry((1..6).map(Int::toString))))),
        )
        assertEquals(
            SagaCopyRuleError.SHARED_PHOTO,
            refused(saga(events = listOf(entry(listOf("a")), entry(listOf("a"))))),
        )
    }

    @Test
    fun `given unknown cards and hero, a birth after today, a child who left, when checked, then it passes`() {
        val inTwoDays = LocalDate.now(ZoneOffset.UTC).plusDays(2)
        val later = day(inTwoDays.year, inTwoDays.monthValue, inTwoDays.dayOfMonth)
        val maria = Child(name = "Μαρία", birthDay = later)
        val future =
            ProgressEvent(
                authorID = testDad,
                kind = ProgressEvent.Kind.Quest("q-from-the-future"),
                childID = maria.id,
                date = Instant.now(),
            )
        val copy = saga(listOf(maria), events = listOf(entry(child = UUID.randomUUID()), future))
        SagaCopyRules.checked(copy.copy(profile = copy.profile.copy(heroClassID = "h-from-the-future")))
    }

    @Test
    fun `given new ids for some photos, when replacing them, then each entry keeps its order and loses the others`() {
        val first = entry(listOf("a", "b", "c"))
        val second = entry(listOf("d"))
        val partners =
            ProgressEvent(
                authorID = UUID.randomUUID(),
                kind = ProgressEvent.Kind.Boss("b-colic"),
                childID = lena.id,
                date = Instant.now(),
            )

        val replaced =
            saga(removed = listOf(nikos), events = listOf(first, second, partners)).replacingPhotoIDs(
                mapOf("a" to "A", "c" to "C"),
            )

        assertEquals(listOf(listOf("A", "C"), emptyList(), emptyList()), replaced.events.map { it.photoIDs })
        assertEquals(listOf(testDad, testDad, partners.authorID), replaced.events.map { it.authorID })
        assertEquals(listOf(nikos), replaced.profile.removedChildren)
        assertEquals("A", replaced.events.first().coverPhotoID)
        assertEquals(listOf(first.id, second.id, partners.id), replaced.events.map { it.id })
    }
}
