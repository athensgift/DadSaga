package app.dadsaga.presentation.shared

import app.dadsaga.application.EntryPhoto
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

/** Swift's `PhotoDraftsTests`, ported, with Android's batches that account separately (ADR-0103, D4). */
class PhotoDraftsTests {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private fun picked(vararg values: Int) = values.map { PickedPhoto(bytes(it)) }

    /** The entry photos as comparable values: kept ids, and added photos by their bytes. */
    private fun PhotoDrafts.described(): List<Any> =
        entryPhotos().map {
            when (it) {
                is EntryPhoto.Kept -> it.id
                is EntryPhoto.Added -> it.data.toList()
            }
        }

    @Test
    fun `given an entry's photos, when arranging nothing, then it keeps them all in order`() {
        val drafts = PhotoDrafts.of(listOf("a", "b"))
        assertEquals(listOf("a", "b"), drafts.described())
        assertTrue(drafts.pickedPhotos().isEmpty())
        assertEquals(3, drafts.remaining)
        assertFalse(drafts.isFull)
    }

    @Test
    fun `given three photos, when three more are picked, then two are added after them and the field is full`() {
        val drafts = PhotoDrafts.of((1..3).map { "p$it" }).append(picked(1, 2, 3))
        assertEquals(5, drafts.items.size)
        assertTrue(drafts.isFull)
        assertEquals(0, drafts.remaining)
        assertEquals(listOf(listOf<Byte>(1), listOf<Byte>(2)), drafts.described().takeLast(2))
        assertEquals(listOf(listOf<Byte>(1), listOf<Byte>(2)), drafts.pickedPhotos().map { it.toList() })
    }

    @Test
    fun `given three photos, when making the last the cover, then it moves first and the others keep their order`() {
        var drafts = PhotoDrafts.of(listOf("a", "b")).append(picked(9))
        drafts = drafts.makeCover(drafts.items.last().key)
        assertEquals(listOf(listOf<Byte>(9), "a", "b"), drafts.described())
        assertEquals(drafts, drafts.makeCover("unknown"))
        assertEquals(drafts, drafts.makeCover(drafts.items.first().key))
    }

    @Test
    fun `given a full field, when removing one, then there is room for one more and the rest stay in order`() {
        val drafts = PhotoDrafts.of((1..5).map { "p$it" }).remove("p1")
        assertEquals(1, drafts.remaining)
        assertEquals("p2", drafts.described().first())
        assertEquals(4, drafts.items.size)
    }

    @Test
    fun `given a stored photo, when two equal photos are picked, then each has its own key`() {
        val drafts = PhotoDrafts.of(listOf("a")).append(picked(1, 1))
        assertEquals(
            3,
            drafts.items
                .map { it.key }
                .toSet()
                .size,
        )
    }

    @Test
    fun `given three photos, when three more load, then two fit, it counts as changed, and finishing adds them`() {
        val stored = PhotoDrafts.of((1..3).map { "p$it" })
        val drafts = stored.startLoading(3)
        assertTrue(drafts.isLoading)
        assertEquals(2, drafts.loadingCount)
        assertTrue(drafts.isFull)
        assertNotEquals(stored, drafts)
        val done = drafts.finishLoading(2, picked(1, 2, 3)).drafts
        assertFalse(done.isLoading)
        assertEquals(5, done.items.size)
    }

    @Test
    fun `given photos loading, when the loading is given up, then nothing is added and the room comes back`() {
        val arrived = PhotoDrafts.of(listOf("a")).startLoading(4).finishLoading(4)
        assertEquals(PhotoDrafts.of(listOf("a")), arrived.drafts)
        assertEquals(4, arrived.drafts.remaining)
    }

    @Test
    fun `given three photos picked, when one can't be read, then two are added and one is reported left out`() {
        val arrived = PhotoDrafts().startLoading(3).finishLoading(3, picked(1, 2), picked = 3)
        assertEquals(2, arrived.drafts.items.size)
        assertEquals(1, arrived.unread)
    }

    @Test
    fun `given a photo picked that can't be read, when the reading ends, then the entry is as it was`() {
        val arrived = PhotoDrafts.of(listOf("a")).startLoading(1).finishLoading(1, emptyList(), picked = 1)
        assertEquals(1, arrived.unread)
        assertEquals(PhotoDrafts.of(listOf("a")), arrived.drafts)
    }

    @Test
    fun `given photos loading, when the reading is given up, then nothing is reported left out`() {
        assertEquals(0, PhotoDrafts().startLoading(2).finishLoading(2).unread)
    }

    @Test
    fun `given four photos, when two dated ones are picked, then the one that fits keeps its time`() {
        val first = Instant.ofEpochSecond(1)
        val drafts =
            PhotoDrafts
                .of((1..4).map { "p$it" })
                .finishLoading(
                    0,
                    listOf(PickedPhoto(bytes(1), first), PickedPhoto(bytes(2), Instant.now())),
                    picked = 2,
                ).drafts
        assertEquals(listOf(null, null, null, null, first), drafts.items.map { it.takenAt })
    }

    @Test
    fun `given more stored ids than fit, when made, then only the limit is kept`() {
        assertEquals(PhotoDrafts.LIMIT, PhotoDrafts.of((1..7).map { "p$it" }).items.size)
    }

    @Test
    fun `given two batches in flight, when the first finishes, then only its own places are given back`() {
        val both = PhotoDrafts().startLoading(2).startLoading(2)
        assertEquals(4, both.loadingCount)
        val first = both.finishLoading(2, picked(1, 2), picked = 2).drafts
        assertEquals(2, first.loadingCount)
        assertEquals(2, first.items.size)
        assertEquals(1, first.remaining)
        val second = first.finishLoading(2, picked(3, 4), picked = 2).drafts
        assertEquals(0, second.loadingCount)
        assertEquals(listOf(1, 2, 3, 4), second.pickedPhotos().map { it[0].toInt() })
    }

    @Test
    fun `given picked photos with the same bytes, when compared, then they are equal by content`() {
        assertEquals(PhotoSource.Picked(bytes(1, 2)), PhotoSource.Picked(bytes(1, 2)))
        assertEquals(PhotoSource.Picked(bytes(1, 2)).hashCode(), PhotoSource.Picked(bytes(1, 2)).hashCode())
        assertNotEquals(PhotoSource.Picked(bytes(1, 2)), PhotoSource.Picked(bytes(2, 1)))
        val draft = PhotoDraft.picked(PickedPhoto(bytes(5)), key = "picked-x")
        assertEquals(PhotoDraft("picked-x", PhotoSource.Picked(bytes(5))), draft)
        assertArrayEquals(bytes(5), (draft.source as PhotoSource.Picked).data)
    }
}
