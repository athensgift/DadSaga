package app.dadsaga.presentation.shared

import app.dadsaga.application.PickedFile

/**
 * What the journal's note and photos field does (ADR-0103 §9), shared by every sheet that has one: home's quest and
 * boss sheets now, a first's page (2.6d-iii) and the timeline's note sheet (2.7) next. Each is ignored while the sheet
 * saves.
 */
interface JournalActions {
    /** The note as typed; the screen also reports its first text, which changes nothing. */
    fun noteChanged(note: String)

    /** The system picker's photos, as `PickedFile(uri.toString())`, in pick order; only as many as fit are read. */
    fun photosPicked(files: List<PickedFile>)

    /** "Take a photo": asks for a shot; the screen opens the camera app once the draft has one. */
    fun takePhoto()

    /** The screen opened the camera app for the draft's shot, so a recreated screen doesn't open it again. */
    fun cameraLaunched()

    /** The camera app came back: [saved] is `TakePicture`'s result. */
    fun cameraClosed(saved: Boolean)

    /** Moves the photo named by its draft key first. */
    fun makeCover(key: String)

    fun removePhoto(key: String)
}
