package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource

/** The Swift core's `TitleTests`: titles from cards done and XP, never lowered, bringing the hero's gear (ADR-0055). */
class TitleTests {
    private val titles = titleCatalog.titles

    @Test
    fun `given one 100 XP boss and nothing else, when reaching a title, then it is only the first after waiting`() {
        assertEquals(1, TitleRules.reached(cardsDone = 1, xp = 100, titles = titles)?.order)
    }

    @ParameterizedTest
    @MethodSource("bothNeeded")
    fun `given cards or XP alone, when reaching a title, then both are needed`(
        cards: Int,
        xp: Int,
        order: Int,
    ) {
        assertEquals(order, TitleRules.reached(cards, xp, titles)?.order)
    }

    @Test
    fun `given a quest done three times and a boss, when counting cards, then each quest counts and the boss once`() {
        val events =
            List(3) { event(ProgressEvent.Kind.Quest("q"), titleChild) } +
                listOf(
                    event(ProgressEvent.Kind.Boss("b"), titleChild),
                    event(ProgressEvent.Kind.Boss("b"), titleChild),
                    event(ProgressEvent.Kind.Quest("unknown"), titleChild),
                )

        assertEquals(4, progress(events, titleCatalog).cardsDone)
    }

    @Test
    fun `given a kept title above what the entries reach, when reading the standing, then the kept one is his`() {
        val standing = DadStanding.of(titleProgress(quests = 1), titleCatalog, KeptStanding(titleID = "t3"))

        assertEquals("t3", standing.title?.id)
        assertEquals(listOf("g-burp-cloth", "g-duck", "g-mug"), standing.gear.map { it.id })
    }

    @Test
    fun `given a kept title below what the entries reach, or one the content doesn't know, then the entries' is his`() {
        val higher = DadStanding.of(titleProgress(quests = 13), titleCatalog, KeptStanding(titleID = "t1"))
        val unknown = DadStanding.of(titleProgress(quests = 1), titleCatalog, KeptStanding(titleID = "gone"))

        assertEquals("t4", higher.title?.id)
        assertEquals("t1", unknown.title?.id)
    }

    @Test
    fun `given a card that brings a title, when reading what to keep before a deletion, then it is that title once`() {
        val standing = DadStanding.of(titleProgress(quests = 3), titleCatalog, KeptStanding())
        val kept = KeptStanding(titleID = "t2")

        assertEquals("t2", standing.title?.id)
        assertEquals("t2", standing.titleToKeep?.id)
        assertNull(DadStanding.of(titleProgress(quests = 3), titleCatalog, kept).titleToKeep)
        assertNull(DadStanding.of(titleProgress(), titleCatalog, kept).titleToKeep)
    }

    @ParameterizedTest
    @MethodSource("keepings")
    fun `given a kept title and another, in either order, when keeping both, then the higher stays`(
        kept: String?,
        other: String?,
        result: String?,
    ) {
        val merged = KeptStanding(titleID = kept, seenTitleID = "t1").keeping(other, titleCatalog)

        assertEquals(KeptStanding(titleID = result, seenTitleID = "t1"), merged)
    }

    @Test
    fun `given a title the content doesn't know, kept or arriving, when keeping both, then it stays`() {
        assertEquals("t-newer", KeptStanding(titleID = "t-newer").keeping("t9", titleCatalog).titleID)
        assertEquals("t-newer", KeptStanding(titleID = "t9").keeping("t-newer", titleCatalog).titleID)
        assertEquals("t-a", KeptStanding(titleID = "t-a").keeping("t-b", titleCatalog).titleID)
    }

    @Test
    fun `given a kept title the content doesn't know, when reading what to keep before a deletion, then nothing`() {
        val standing = DadStanding.of(titleProgress(quests = 13), titleCatalog, KeptStanding(titleID = "t-newer"))

        assertEquals("t4", standing.title?.id)
        assertNull(standing.titleToKeep)
    }

    @ParameterizedTest
    @MethodSource("afterUndo")
    fun `given a closed card, when an Undo has taken an entry back, then it goes back only to the title still held`(
        quests: Int,
        keptTitle: String?,
        seen: String?,
        goesBackTo: String?,
    ) {
        val kept = KeptStanding(titleID = keptTitle, seenTitleID = seen)

        val after = DadStanding.of(titleProgress(quests = quests), titleCatalog, kept)

        assertEquals(goesBackTo, after.seenAfterUndo?.id)
    }

    @Test
    fun `given the card a title's Undo took back, when a card reaches the title again, then its card comes again`() {
        // Three quests brought t2 and its card was closed; the Undo of the third leaves t1.
        var kept = KeptStanding(seenTitleID = "t2")
        val undone = DadStanding.of(titleProgress(quests = 2), titleCatalog, kept)
        kept = kept.copy(seenTitleID = checkNotNull(undone.seenAfterUndo).id)

        assertNull(DadStanding.of(titleProgress(quests = 2), titleCatalog, kept).news)
        val again = DadStanding.of(titleProgress(quests = 3), titleCatalog, kept)
        assertEquals("t2", again.news?.title?.id)
        assertEquals(listOf("g-burp-cloth"), again.news?.gear?.map { it.id })
    }

    @Test
    fun `given a jump of two titles, when making the card, then it names the higher one and both new items`() {
        val standing = DadStanding.of(titleProgress(quests = 3), titleCatalog, KeptStanding(seenTitleID = "t0"))

        assertEquals("t2", standing.news?.title?.id)
        assertEquals(listOf("g-mug", "g-burp-cloth"), standing.news?.gear?.map { it.id })
    }

    @Test
    fun `given the card for his title closed, when reading the standing, then there is no card`() {
        val kept = KeptStanding(seenTitleID = "t1")

        assertNull(DadStanding.of(titleProgress(quests = 1), titleCatalog, kept).news)
        assertNull(DadStanding.of(titleProgress(), titleCatalog, KeptStanding()).news)
    }

    @Test
    fun `given a film that ended before the dad's later cards, when reading the dad then, then it is his title then`() {
        val then = DadStanding.asOf(titleProgress(bosses = listOf("b")), titleCatalog)

        assertEquals("t1", then.title?.id)
        assertEquals(listOf("g-mug"), then.gear.map { it.id })
        assertNull(then.news)
    }

    companion object {
        @JvmStatic
        fun bothNeeded(): List<Arguments> =
            listOf(
                Arguments.of(1, 59, 1),
                Arguments.of(6, 1000, 3),
                Arguments.of(100, 259, 3),
                Arguments.of(37, 1460, 9),
                Arguments.of(0, 0, 0),
            )

        @JvmStatic
        fun keepings(): List<Arguments> =
            listOf(
                Arguments.of("t2", "t5", "t5"),
                Arguments.of("t5", "t2", "t5"),
                Arguments.of(null, "t3", "t3"),
                Arguments.of("t3", null, "t3"),
                Arguments.of("t3", "t3", "t3"),
            )

        /** Quests left, the kept title, the closed card's title, and the title it goes back to. */
        @JvmStatic
        fun afterUndo(): List<Arguments> =
            listOf(
                // The card of the title the Undo took: back to the title he holds, so it comes again.
                Arguments.of(1, null, "t2", "t1"),
                // A jump of two titles closed as one card, then undone to the lower: that one stays closed.
                Arguments.of(3, null, "t3", "t2"),
                // Closed for a title he still holds, by his entries or by what a deletion kept: it stays as it is.
                Arguments.of(3, null, "t2", null),
                Arguments.of(1, "t2", "t2", null),
                Arguments.of(0, "t3", "t2", null),
                // No card closed yet, or one the content no longer knows: nothing to take back.
                Arguments.of(0, null, null, null),
                Arguments.of(0, null, "gone", null),
            )
    }
}
