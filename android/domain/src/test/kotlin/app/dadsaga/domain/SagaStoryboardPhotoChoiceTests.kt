package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The Swift core's `SagaStoryboardPhotoChoiceTests`: which of an entry's further photos fill its places in the film, by
 * the device's rating (ADR-0047 §2), and the photos that can't be read (ADR-0075).
 */
class SagaStoryboardPhotoChoiceTests {
    private val saga = SagaFixtures()

    private fun oneFirst(vararg photos: String) =
        saga.storyboard(listOf(saga.first(1, months = 0, photos = photos.asList())))

    private fun rating(
        score: Double,
        utility: Boolean = false,
    ) = PhotoRating(score, utility)

    private val SagaStoryboard.sceneSeconds get() = scenes.map { it.seconds }

    @Test
    fun `given a first with four further photos, when rated, then the best three play in the dad's order`() {
        val storyboard = oneFirst("cover", "a", "b", "c", "d")

        val chosen =
            storyboard.choosingPhotos(
                mapOf("a" to rating(0.9), "b" to rating(-0.5), "c" to rating(0.1), "d" to rating(0.4)),
            )

        assertEquals(listOf(listOf("a", "b", "c", "d")), storyboard.photoChoices().map { it.candidates })
        assertEquals(listOf("a", "b", "c"), storyboard.furtherPhotoIDs)
        assertEquals(listOf("a", "c", "d"), chosen.furtherPhotoIDs)
        assertEquals(storyboard.sceneSeconds, chosen.sceneSeconds)
    }

    @Test
    fun `given a utility photo, when places are short, then it goes first, whatever its score`() {
        val ratings =
            mapOf("a" to rating(0.9, utility = true), "b" to rating(-0.5), "c" to rating(0.1), "d" to rating(0.4))

        val chosen = oneFirst("cover", "a", "b", "c", "d").choosingPhotos(ratings)

        assertEquals(listOf("b", "c", "d"), chosen.furtherPhotoIDs)
    }

    @Test
    fun `given every further photo fits, when rated, then nothing is chosen and utility photos play`() {
        val storyboard = oneFirst("cover", "a", "b")

        val chosen = storyboard.choosingPhotos(mapOf("a" to rating(-1.0, utility = true), "b" to rating(1.0)))

        assertTrue(storyboard.photoChoices().isEmpty())
        assertEquals(storyboard, chosen)
    }

    @Test
    fun `given no ratings, equal ratings or one unrated photo, when choosing, then the film is today's`() {
        val storyboard = oneFirst("cover", "a", "b", "c", "d")
        val same = listOf("a", "b", "c", "d").associateWith { rating(0.2) }
        val oneUnrated = mapOf("a" to rating(-1.0), "b" to rating(-1.0), "c" to rating(1.0))

        listOf(emptyMap(), same, oneUnrated).forEach { assertEquals(storyboard, storyboard.choosingPhotos(it)) }
    }

    /** Kotlin only: `Double.compareTo` and a data class tell the two zeros apart, and would play `b`, `c` and `d`. */
    @Test
    fun `given scores of zero and minus zero, when choosing, then they are the same score`() {
        val storyboard = oneFirst("cover", "a", "b", "c", "d")
        val zeros = mapOf("a" to rating(-0.0), "b" to rating(0.0), "c" to rating(0.0), "d" to rating(0.0))

        assertEquals(storyboard, storyboard.choosingPhotos(zeros))
        assertEquals(
            listOf("a", "b", "d"),
            storyboard.choosingPhotos(zeros + ("c" to rating(-1.0))).furtherPhotoIDs,
        )
    }

    @Test
    fun `given a long film, when rated, then each entry keeps as many photos and the cover is never replaced`() {
        val firsts =
            (1..15).map { saga.first(it, months = 0, days = it, photos = listOf("a$it", "b$it", "c$it", "d$it")) }
        val storyboard = saga.storyboard(firsts)
        val ratings =
            (1..15)
                .flatMap { listOf("b$it" to rating(-0.5), "c$it" to rating(0.0), "d$it" to rating(0.5)) }
                .toMap()

        val chosen = storyboard.choosingPhotos(ratings)

        assertEquals(storyboard.sceneSeconds, chosen.sceneSeconds)
        assertEquals(photoCounts(storyboard), photoCounts(chosen))
        assertTrue(chosen.furtherPhotoIDs.none { it.startsWith("a") })
        val single = storyboard.photoChoices().filter { it.chosen.size == 1 }
        assertTrue(single.isNotEmpty())
        single.forEach { assertTrue("d${it.candidates.first().drop(1)}" in chosen.furtherPhotoIDs) }
    }

    @Test
    fun `given a further photo that can't be read, when choosing unrated, then the next one takes its place`() {
        val storyboard = oneFirst("cover", "a", "b", "c", "d")

        val chosen = storyboard.choosingPhotos(emptyMap(), setOf("b"))

        assertEquals(setOf("a", "b", "c", "d"), storyboard.photosShownAlone)
        assertTrue(storyboard.photoChoices(setOf("b")).isEmpty())
        assertEquals(listOf("a", "c", "d"), chosen.furtherPhotoIDs)
        assertEquals(storyboard.sceneSeconds, chosen.sceneSeconds)
    }

    @Test
    fun `given a photo that can't be read, when rated best all the same, then it is never chosen`() {
        val storyboard = oneFirst("cover", "a", "b", "c", "d", "e")
        val ratings =
            mapOf(
                "a" to rating(1.0),
                "b" to rating(-0.5),
                "c" to rating(0.1),
                "d" to rating(0.4),
                "e" to rating(0.2),
            )

        val chosen = storyboard.choosingPhotos(ratings, setOf("a"))

        assertEquals(listOf(listOf("b", "c", "d", "e")), storyboard.photoChoices(setOf("a")).map { it.candidates })
        assertEquals(listOf("c", "d", "e"), chosen.furtherPhotoIDs)
    }

    @Test
    fun `given fewer readable photos than places, when choosing, then the places left over go and it is shorter`() {
        val storyboard =
            saga.storyboard(
                listOf(
                    saga.first(1, months = 0, photos = listOf("cover", "a", "b")),
                    saga.first(2, months = 1, photos = listOf("cover2", "x")),
                ),
            )

        val chosen = storyboard.choosingPhotos(emptyMap(), setOf("a", "x"))

        assertEquals(listOf("b"), chosen.furtherPhotoIDs)
        assertEquals(storyboard.seconds - 5, chosen.seconds)
        assertEquals(storyboard.scenes.size - 2, chosen.scenes.size)
    }

    @Test
    fun `given a quest whose cover can't be read, when choosing, then its scene goes and its further photos stay`() {
        val quest = saga.quest(months = 0, photos = listOf("cover", "a"))
        val first = saga.first(1, months = 1, photos = listOf("first"))
        val storyboard = saga.storyboard(listOf(quest, first))

        val chosen = storyboard.choosingPhotos(emptyMap(), setOf("cover", "first"))

        assertEquals(setOf("cover", "a"), storyboard.photosShownAlone)
        assertEquals(listOf("a"), chosen.furtherPhotoIDs)
        // The first keeps its scene: its words stay on the dark (ADR-0037 §2).
        assertEquals(listOf(first.id), chosen.entryIDs)
        assertEquals(storyboard.scenes.size - 1, chosen.scenes.size)
    }

    @Test
    fun `given three worlds and the middle one's only scene left out, when choosing, then its chapter goes too`() {
        val storyboard =
            saga.storyboard(
                listOf(
                    saga.first(1, months = 0),
                    saga.quest(months = 10, photos = listOf("gone")),
                    saga.first(2, months = 30),
                ),
            )

        assertEquals(listOf("w1" to 1, "w2" to 2, "w3" to 3), storyboard.chapters)
        assertEquals(listOf("w1" to 1, "w3" to 2), storyboard.choosingPhotos(emptyMap(), setOf("gone")).chapters)
    }

    @Test
    fun `given two worlds and one left without a scene, when choosing, then the film has no chapter card`() {
        val storyboard =
            saga.storyboard(listOf(saga.first(1, months = 0), saga.quest(months = 10, photos = listOf("gone"))))

        val chosen = storyboard.choosingPhotos(emptyMap(), setOf("gone"))

        assertEquals(2, storyboard.chapters.size)
        assertTrue(chosen.chapters.isEmpty())
        assertEquals(3, chosen.scenes.size)
    }

    @Test
    fun `given no photo shown alone is unreadable, when choosing, then the film is the same`() {
        val storyboard =
            saga.storyboard(
                listOf(
                    saga.first(1, months = 0, photos = listOf("cover", "a")),
                    saga.quest(months = 10, photos = listOf("quest")),
                ),
            )

        assertEquals(storyboard, storyboard.choosingPhotos(emptyMap()))
        assertEquals(storyboard, storyboard.choosingPhotos(emptyMap(), setOf("cover", "elsewhere")))
    }

    private fun photoCounts(storyboard: SagaStoryboard) =
        storyboard.scenes
            .mapNotNull { (it.kind as? SagaScene.Kind.Photo)?.entry?.id }
            .groupingBy { it }
            .eachCount()
}
