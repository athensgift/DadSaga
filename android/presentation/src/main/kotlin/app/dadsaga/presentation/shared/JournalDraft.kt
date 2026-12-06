package app.dadsaga.presentation.shared

import app.dadsaga.application.CameraShot
import app.dadsaga.application.JournalInput

/**
 * The one shot the phone's camera app is writing (ADR-0103 §3, §9).
 *
 * @property isLaunched the screen has opened the camera for it, so a recreated screen doesn't open it again.
 */
data class CameraRequest(
    val shot: CameraShot,
    val isLaunched: Boolean = false,
)

/**
 * An entry's note and photos while its sheet is open (ADR-0103 §9), iOS's `JournalDraft` with the field's state beside
 * it. Pure: each change returns the new value. A photo edit clears both notes below.
 *
 * @property savedNote the note as the entry keeps it: empty for a new entry, a recorded first's own otherwise.
 * @property savedPhotoKeys the photos as the entry keeps them, in order: none for a new entry (ADR-0103, "2.6d-iii, as
 *   built" D4).
 * @property unreadCount picks of the last batch that couldn't be opened: a note, never "a change to save".
 * @property cameraFailed a camera shot that couldn't be kept: a note, never "a change to save".
 * @property camera the shot the camera app is writing, while it is open.
 * @property isPreparingShot "Take a photo" is making the camera's shot (on IO), before [camera] is set.
 */
data class JournalDraft(
    val note: String = "",
    val photos: PhotoDrafts = PhotoDrafts(),
    val unreadCount: Int = 0,
    val cameraFailed: Boolean = false,
    val camera: CameraRequest? = null,
    val isPreparingShot: Boolean = false,
    val savedNote: String = "",
    val savedPhotoKeys: List<String> = emptyList(),
) {
    /**
     * Nothing is on its way: no photo loading, no shot being made, no camera out. The save button and the view model
     * both wait for it (ADR-0103, D7).
     */
    val canRecord: Boolean get() = !photos.isLoading && camera == null && !isPreparingShot

    /**
     * Words changed, photos added, removed or moved, or photos still arriving: what a close would lose. As iOS's, the
     * note isn't trimmed.
     */
    val hasUnsavedChanges: Boolean
        get() = note != savedNote || photos.items.map { it.key } != savedPhotoKeys || photos.isLoading

    /** What the save records: the note as written (the use case trims it, blank to none) and the picked photos. */
    fun input(): JournalInput = JournalInput(note, photos.pickedPhotos())

    fun withNote(note: String): JournalDraft = copy(note = note)

    companion object {
        /** A recorded entry's note and photos, opened to edit: nothing in it is unsaved yet. */
        fun saved(
            note: String,
            photoIDs: List<String>,
        ): JournalDraft {
            val photos = PhotoDrafts.of(photoIDs)
            return JournalDraft(note, photos, savedNote = note, savedPhotoKeys = photos.items.map { it.key })
        }
    }

    fun startLoading(count: Int): JournalDraft = photoEdit(photos.startLoading(count))

    /** A batch has been read (see [PhotoDrafts.finishLoading]); the note says how many of it were left out. */
    fun finishLoading(
        reserved: Int,
        readable: List<PickedPhoto> = emptyList(),
        picked: Int = 0,
    ): JournalDraft {
        val arrived = photos.finishLoading(reserved, readable, picked)
        return copy(photos = arrived.drafts, unreadCount = arrived.unread, cameraFailed = false)
    }

    fun makeCover(key: String): JournalDraft = photoEdit(photos.makeCover(key))

    fun remove(key: String): JournalDraft = photoEdit(photos.remove(key))

    /** A shot is ready for the camera app; the screen opens it. */
    fun withCamera(shot: CameraShot): JournalDraft =
        copy(camera = CameraRequest(shot), isPreparingShot = false, unreadCount = 0, cameraFailed = false)

    fun cameraLaunched(): JournalDraft = copy(camera = camera?.copy(isLaunched = true))

    fun cameraEnded(): JournalDraft = copy(camera = null)

    /** A shot that couldn't be kept, or no room for one: "That photo couldn't be kept." */
    fun shotFailed(): JournalDraft = copy(camera = null, isPreparingShot = false, unreadCount = 0, cameraFailed = true)

    private fun photoEdit(photos: PhotoDrafts): JournalDraft =
        copy(photos = photos, unreadCount = 0, cameraFailed = false)
}
