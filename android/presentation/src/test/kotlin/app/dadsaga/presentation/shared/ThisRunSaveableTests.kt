package app.dadsaga.presentation.shared

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** A sheet's viewer and open section come back after a rotation, never after Android ended the app (ADR-0103, D9). */
class ThisRunSaveableTests {
    private val scope = SaverScope { true }
    private val request = PhotoViewerRequest(listOf("picked-a", "stored-b"), startIndex = 1)

    private fun <T> roundTrip(
        saved: Saver<MutableState<T>, Any>,
        restoring: Saver<MutableState<T>, Any>,
        value: T,
    ): T {
        val bundle = with(saved) { scope.save(mutableStateOf(value)) }!!
        return restoring.restore(bundle)!!.value
    }

    @Test
    fun `given a viewer open, when the same run restores it, then it comes back`() {
        val saver = thisRunSaver(PhotoViewerRequest.Saver, { null }, run = "a")
        assertEquals(request, roundTrip(saver, saver, request))
    }

    @Test
    fun `given a viewer open, when a later run restores it, then it is gone`() {
        val before = thisRunSaver(PhotoViewerRequest.Saver, { null }, run = "a")
        val after = thisRunSaver(PhotoViewerRequest.Saver, { null }, run = "b")
        assertNull(roundTrip(before, after, request))
    }

    @Test
    fun `given the section open, when a later run restores it, then it starts as the draft says`() {
        val bool = Saver<Boolean, Any>(save = { it }, restore = { it as Boolean })
        assertEquals(true, roundTrip(thisRunSaver(bool, { false }, "a"), thisRunSaver(bool, { false }, "a"), true))
        assertEquals(false, roundTrip(thisRunSaver(bool, { false }, "a"), thisRunSaver(bool, { false }, "b"), true))
    }
}
