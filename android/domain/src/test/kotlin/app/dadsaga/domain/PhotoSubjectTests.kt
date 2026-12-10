package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The Swift core's `PhotoSubjectTests`: what the film's camera looks at in a photo (ADR-0047 §3). */
class PhotoSubjectTests {
    private fun framing(vararg faces: Pair<PhotoRegion, Boolean?>): PhotoFraming =
        checkNotNull(PhotoSubject.framing(faces.map { (region, isChild) -> PhotoFace(region, isChild) }, emptyList()))

    @Test
    fun `given faces of several sizes, when asking which are near, then those under a third of the tallest are not`() {
        val near = PhotoRegion.of(0.1, 0.2, 0.3, 0.3)
        val smaller = PhotoRegion.of(0.5, 0.2, 0.1, 0.11)
        val far = PhotoRegion.of(0.85, 0.1, 0.05, 0.05)
        val all = listOf(near, smaller, far)

        assertEquals(listOf(true, true, false), all.map { PhotoSubject.isInForeground(it, all) })
        assertTrue(PhotoSubject.isInForeground(far, listOf(far)))
    }

    @Test
    fun `given a child and an adult, when finding the subject, then it is the child's face with a margin`() {
        val child = PhotoRegion.of(0.1, 0.4, 0.2, 0.2)
        val adult = PhotoRegion.of(0.6, 0.1, 0.25, 0.25)

        val subject = framing(adult to false, child to true).region

        assertTrue(subject.left < child.left && subject.right > child.right)
        assertTrue(subject.top < child.top && subject.bottom > child.bottom)
        assertTrue(subject.right < adult.left)
    }

    @Test
    fun `given two children, when finding the subject, then it holds both`() {
        val first = PhotoRegion.of(0.1, 0.4, 0.2, 0.2)
        val second = PhotoRegion.of(0.6, 0.3, 0.2, 0.2)

        val subject = framing(first to true, second to true).region

        assertTrue(subject.left < first.left && subject.right > second.right)
    }

    @Test
    fun `given no face looks like a child, when finding the subject, then it holds all the faces`() {
        val one = PhotoRegion.of(0.1, 0.1, 0.2, 0.2)
        val other = PhotoRegion.of(0.6, 0.5, 0.2, 0.2)

        val subject = framing(one to false, other to null).region

        assertTrue(subject.left < one.left && subject.right > other.right && subject.bottom > other.bottom)
    }

    @Test
    fun `given a small face in the background, when finding the subject, then it is left out`() {
        val far = PhotoRegion.of(0.85, 0.1, 0.05, 0.05)

        val subject = framing(PhotoRegion.of(0.1, 0.2, 0.3, 0.3) to true, far to true).region

        assertTrue(subject.right < far.left)
    }

    @Test
    fun `given two adults up close and a small child behind, when framing, then the camera stays on the adults`() {
        val stranger = PhotoRegion.of(0.94, 0.7, 0.05, 0.05)

        val framing =
            framing(
                PhotoRegion.of(0.1, 0.2, 0.3, 0.4) to false,
                PhotoRegion.of(0.5, 0.2, 0.3, 0.4) to false,
                stranger to true,
            )

        assertTrue(framing.region.right < stranger.left)
        assertFalse(framing.showsChild)
    }

    @Test
    fun `given no face, when finding the subject, then it is the salient objects, and with neither, none`() {
        val ball = PhotoRegion.of(0.2, 0.5, 0.1, 0.1)
        val dog = PhotoRegion.of(0.5, 0.6, 0.2, 0.2)

        val subject = checkNotNull(PhotoSubject.framing(emptyList(), listOf(ball, dog))).region

        assertEquals(0.2 to 0.5, subject.left to subject.top)
        assertEquals(0.7, subject.right, 1e-9)
        assertEquals(0.8, subject.bottom, 1e-9)
        assertNull(PhotoSubject.framing(emptyList(), emptyList()))
    }

    @Test
    fun `given a face at the photo's edge, when finding the subject, then it stays inside the photo`() {
        val subject = framing(PhotoRegion.of(0.85, 0.85, 0.15, 0.15) to null).region

        assertTrue(subject.left >= 0 && subject.top >= 0 && subject.right <= 1 && subject.bottom <= 1)
    }

    @Test
    fun `given faces with and without a child, when framing, then it says whether a child is in it`() {
        val face = PhotoRegion.of(0.4, 0.3, 0.2, 0.2)

        assertEquals(listOf(true, false, false), listOf(true, false, null).map { framing(face to it).showsChild })
        assertEquals(false, PhotoSubject.framing(emptyList(), listOf(face))?.showsChild)
    }
}
