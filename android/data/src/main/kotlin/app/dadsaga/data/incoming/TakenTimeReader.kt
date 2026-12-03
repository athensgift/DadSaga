package app.dadsaga.data.incoming

import app.dadsaga.application.PhotoTakenTime
import java.nio.file.Path

/** When the photo in a file was taken, as written in it; `null` when it says none (ADR-0103 §5). Blocking. */
internal fun interface TakenTimeReader {
    fun takenTime(file: Path): PhotoTakenTime?
}
