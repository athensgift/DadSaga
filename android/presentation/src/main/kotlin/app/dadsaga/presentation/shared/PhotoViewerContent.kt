package app.dadsaga.presentation.shared

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings

/**
 * One page of the full-screen viewer (ADR-0103 §12).
 *
 * @property id the page's place, from 0.
 * @property label "Photo 2 of 5, First steps": what TalkBack reads for it.
 */
data class PhotoViewerPage(
    val id: Int,
    val source: PhotoSource,
    val label: LocalizedText,
)

/**
 * What the full-screen viewer shows, iOS's `PhotoViewerContent`: one entry's photos in order, opened at [startIndex].
 * It has no view model: it shows what it is given and keeps only its page and zoom.
 */
data class PhotoViewerContent(
    val pages: List<PhotoViewerPage>,
    val startIndex: Int,
) {
    /** "2 / 5" at the top, or `null` for a single photo. */
    fun counter(index: Int): String? = if (pages.size > 1) "${index + 1} / ${pages.size}" else null

    companion object {
        /** [entry]'s photos, opened at the one tapped; an index out of range opens the nearest. */
        fun of(
            entry: LocalizedText,
            sources: List<PhotoSource>,
            startingAt: Int = 0,
        ): PhotoViewerContent =
            PhotoViewerContent(
                pages =
                    sources.mapIndexed { index, source ->
                        PhotoViewerPage(
                            index,
                            source,
                            LocalizedText.Joined(listOf(Strings.photoOf(index + 1, sources.size), entry), ", "),
                        )
                    },
                startIndex = startingAt.coerceIn(0, maxOf(sources.lastIndex, 0)),
            )
    }
}

/** How many photos a card or row has ("3 photos"); `null` without photos. */
fun photoCountText(count: Int): LocalizedText? = if (count > 0) Strings.photosCount(count) else null

/**
 * What a sheet's viewer remembers over a rotation: the photos' keys (a stored id or a draft's key) and the page it
 * opened at; never bytes, which the draft already holds.
 */
data class PhotoViewerRequest(
    val keys: List<String>,
    val startIndex: Int,
) {
    companion object {
        val Saver: Saver<PhotoViewerRequest?, Any> =
            listSaver(
                save = { request -> request?.let { listOf<Any>(it.startIndex) + it.keys } ?: emptyList() },
                restore = { saved ->
                    if (saved.isEmpty()) {
                        null
                    } else {
                        PhotoViewerRequest(
                            saved.drop(1).map { it as String },
                            saved[0] as Int,
                        )
                    }
                },
            )
    }
}
