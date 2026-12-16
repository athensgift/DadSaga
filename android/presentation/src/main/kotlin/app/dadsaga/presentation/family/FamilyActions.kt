package app.dadsaga.presentation.family

import app.dadsaga.presentation.shared.ChildEditorActions
import java.util.UUID

/** What "My family" does (ADR-0108 §8), beside each child's card. */
interface FamilyActions : ChildEditorActions {
    /** None past four. */
    fun addChild()

    /**
     * [part] is a part of the child's look and [option] one its menu offers; anything else is ignored. Unsaved, as
     * every change here, until [save].
     */
    fun selectLookOption(
        id: UUID,
        part: String,
        option: String,
    )

    fun setHasPartner(hasPartner: Boolean)

    /** Saves what changed since the page opened or last saved, then closes, unless the dad edited meanwhile. */
    fun save()

    /** Back: closes with nothing unsaved, else asks first. Ignored while a save or an act runs. */
    fun goBack()

    /** From the question: leaves, dropping the changes. */
    fun discard()

    /** From the question: stays on the page. */
    fun keepEditing()

    /** Brings a removed child back at once, in their place; the dad's unsaved changes stay unsaved. */
    fun bringBack(id: UUID)

    /** Asks before deleting a removed child for good. */
    fun requestDeletion(id: UUID)

    fun cancelDeletion()

    /** Takes the id rather than reading the question: the dialog may close before its button reports. */
    fun confirmDeletion(id: UUID)
}
