package app.dadsaga.presentation.home

import app.dadsaga.application.PickedFile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent

/** The first's sheet open on home, or `null`; iOS's `momentCapture`. */
val HomeViewModel.capture: MomentCapture?
    get() = sheet?.card as? MomentCapture

/** The grid's firsts, or `null` when no grid shows. */
val HomeViewModel.firsts: List<MomentOption>?
    get() = (capture?.step as? MomentStep.Choice)?.firsts

/** The first's page open on home, or `null`. */
val HomeViewModel.page: MomentStep.Details?
    get() = capture?.step as? MomentStep.Details

/** A picked file the fake reads as [byte], saying it was taken at [takenAt] when asked. */
fun FakeLoadPhotos.file(
    name: String,
    byte: Int,
    takenAt: java.time.Instant? = null,
): PickedFile =
    PickedFile("content://picker/$name").also { file ->
        bytes[file] = byteArrayOf(byte.toByte())
        takenAt?.let { takenDates[file] = it }
    }

/** Opens the grid, picks [firstID], writes [note] and saves the page; the save done. iOS's `saveFirst`. */
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.saveFirst(
    sut: HomeViewModel,
    firstID: String = "f1",
    note: String = "",
) {
    sut.startCapture()
    sut.pickFirst(firstID)
    if (note.isNotEmpty()) sut.noteChanged(note)
    sut.saveMoment()
    runCurrent()
}
