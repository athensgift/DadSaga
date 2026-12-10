package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The Swift core's `SagaStoryboardPhotoTests`: an entry's further photos, and how they are thinned (ADR-0042 §6). */
class SagaStoryboardPhotoTests {
    private val saga = SagaFixtures()

    @Test
    fun `given quests whose further photos don't fit, when making the film, then those go before covers`() {
        val quests = List(20) { saga.quest(months = 0, days = it, photos = listOf("c$it", "m$it")) }

        val storyboard = saga.storyboard(quests)

        assertTrue(storyboard.seconds <= 90)
        assertEquals(20, storyboard.entryIDs.size)
        assertSpreadEvenly(storyboard.furtherPhotoIDs, List(20) { "m$it" })
    }

    @Test
    fun `given firsts with many photos that don't fit, when making the film, then further photos go, never a card`() {
        val firsts =
            (1..15).map { saga.first(it, months = 0, days = it, photos = listOf("a$it", "b$it", "c$it", "d$it")) }

        val storyboard = saga.storyboard(firsts)
        val cards = storyboard.scenes.filter { it.kind is SagaScene.Kind.Entry }

        assertEquals(List(15) { 4.5 }, cards.map { it.seconds })
        assertTrue(storyboard.seconds <= 90)
        assertSpreadEvenly(storyboard.furtherPhotoIDs, (1..15).flatMap { listOf("b$it", "c$it", "d$it") })
    }

    /** Some but not all of [all] were kept, in order, the first and the last among them, with even gaps. */
    private fun assertSpreadEvenly(
        kept: List<String>,
        all: List<String>,
    ) {
        val positions = kept.map(all::indexOf)
        val gaps = positions.zipWithNext { one, next -> next - one }
        assertTrue(positions.none { it < 0 })
        assertTrue(kept.size > 1 && kept.size < all.size)
        assertEquals(all.first() to all.last(), kept.first() to kept.last())
        assertTrue(gaps.all { it > 0 })
        assertTrue(gaps.max() - gaps.min() <= 1)
    }
}
