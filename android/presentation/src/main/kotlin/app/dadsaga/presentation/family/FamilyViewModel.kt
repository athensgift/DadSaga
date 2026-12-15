package app.dadsaga.presentation.family

import app.dadsaga.application.BringBackChildUseCase
import app.dadsaga.application.DeleteChildForGoodUseCase
import app.dadsaga.application.GetFamilyUseCase
import app.dadsaga.application.UpdateFamilyUseCase
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.LookOption
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildGender
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.ChildCardState
import app.dadsaga.presentation.shared.ChildDraft
import app.dadsaga.presentation.shared.FamilyDraft
import app.dadsaga.presentation.shared.calendarDay
import app.dadsaga.presentation.shared.gender
import app.dadsaga.presentation.shared.localDate
import app.dadsaga.presentation.shared.skinTone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * "My family" (ADR-0108 §8), iOS's `FamilyViewModel`: add, edit or remove children after onboarding, mark a child
 * born, choose how a child looks, and the partner answer. Children keep their ids, so progress with them stays linked.
 * Removing a child keeps them, with every entry, to bring back; removing and bringing back change no one's standing
 * (ADR-0006, ADR-0065 §4). Deleting a removed child for good is the one way a child and their entries go, asked first
 * in calm words that show no counts. Removing is a change saved with Save; bringing back and deleting for good are
 * acts saved at once, which keep the dad's unsaved changes. A plain class in Settings' scope (ADR-0108 §4); its
 * actions run on the main thread.
 *
 * @param onClose closes the page: after a save that left nothing unsaved, or when the dad leaves (Settings'
 *   `closePage`).
 * @param now read for "today" at start, on [addChild], [screenStarted] and an act, and for a save's date.
 * @param zone the zone "today" is read in.
 * @param newID the id of each child added.
 * @param scope Settings' scope, where the reads, the saves and the acts run.
 */
@Suppress("TooManyFunctions") // The screen's actions, one function each, as onboarding's.
class FamilyViewModel(
    private val getFamily: GetFamilyUseCase,
    private val updateFamily: UpdateFamilyUseCase,
    private val bringBack: BringBackChildUseCase,
    private val deleteForGood: DeleteChildForGoodUseCase,
    private val onClose: () -> Unit,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val newID: () -> UUID = UUID::randomUUID,
    private val scope: CoroutineScope,
) : FamilyActions {
    private val mutableState = MutableStateFlow<FamilyViewState>(FamilyViewState.Loading)
    val state: StateFlow<FamilyViewState> = mutableState.asStateFlow()

    private var today: CalendarDay = readToday()
    private var family = FamilyDraft(children = emptyList())

    /** The family as last loaded or saved: leaving with anything else would lose the dad's changes. */
    private var stored: FamilyDraft? = null
    private var removed: List<RemovedChildRow> = emptyList()

    /** The names of a child's look options, from the content. */
    private var lookOptions: List<LookOption> = emptyList()

    /** A save or an act is under way. */
    private var isSaving = false
    private var error: LocalizedText? = null
    private var deletion: DeletionPrompt? = null
    private var isAskingToDiscard = false

    private val isFamilyFull: Boolean
        get() = !family.canAddChild || (stored?.children?.size ?: 0) >= PlayerProfile.MAX_CHILDREN
    private val canBringBack: Boolean get() = !isSaving && !isFamilyFull
    private val canSave: Boolean get() = family.isComplete && !isSaving
    private val hasUnsavedChanges: Boolean get() = stored.let { it != null && it != family }

    init {
        load()
    }

    /** Back in the app, perhaps a day later: a child can be born today, as iOS's `appBecameActive`. */
    fun screenStarted() {
        today = readToday()
        publish()
    }

    override fun addChild() =
        change {
            today = readToday()
            family = family.addingChild(newID(), today)
        }

    override fun removeChild(id: UUID) = change { family = family.removingChild(id) }

    override fun setName(
        id: UUID,
        name: String,
    ) = change { family = family.updating(id) { copy(name = name) } }

    override fun setBorn(
        id: UUID,
        born: Boolean,
    ) = change { family = family.updating(id) { settingBorn(born, today) } }

    override fun pickBirthDay(
        id: UUID,
        day: LocalDate,
    ) = change {
        val picked = day.calendarDay
        if (picked > today) return@change
        family = family.updating(id) { pickingBirthDay(picked) }
    }

    override fun setGender(
        id: UUID,
        gender: ChildGender,
    ) = change { family = family.updating(id) { copy(gender = gender.gender) } }

    override fun setSkinTone(
        id: UUID,
        skin: AvatarSkin,
    ) = change { family = family.updating(id) { copy(skinTone = skin.skinTone) } }

    override fun selectLookOption(
        id: UUID,
        part: String,
        option: String,
    ) = change {
        val index = family.children.indexOfFirst { it.id == id }
        if (index < 0) return@change
        val look = card(index).look?.choosing(option, part, family.children[index].look) ?: return@change
        family = family.updating(id) { copy(look = look) }
    }

    override fun setHasPartner(hasPartner: Boolean) = change { family = family.copy(hasPartner = hasPartner) }

    /**
     * Saves what changed since the family was loaded or last saved, never the whole family, so a child or field the dad
     * didn't touch keeps what is stored (ADR-0065 §4). An edit made while it saves stays unsaved, and the page stays
     * open to show it. The last error goes as the save starts, so the same error again is read out again.
     *
     * A broad catch, as iOS's: whatever the save throws, the dad reads "Couldn't save". Nothing is logged: the family
     * is the dad's data.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun save() {
        val shown = stored ?: return
        if (!canSave) return
        isSaving = true
        isAskingToDiscard = false
        error = null
        publish()
        val saving = family
        val edit = FamilyEdit.of(shown.storedChildren, shown.hasPartner, saving.storedChildren, saving.hasPartner)
        scope.launch {
            try {
                updateFamily.execute(edit, now())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                isSaving = false
                error = Strings.saveFailed
                publish()
                return@launch
            }
            stored = saving
            if (family == saving) {
                isSaving = false
                publish()
                onClose()
                return@launch
            }
            // The page stays open: a child just removed joins the removed ones.
            if (edit.removedIDs.isNotEmpty()) readProfileOrNull()?.let { removed = rows(it.removedChildren) }
            isSaving = false
            publish()
        }
    }

    override fun goBack() {
        if (stored == null) {
            // Nothing loaded, so nothing to lose.
            onClose()
            return
        }
        if (isSaving) return
        if (hasUnsavedChanges) {
            isAskingToDiscard = true
            publish()
        } else {
            onClose()
        }
    }

    override fun discard() {
        isAskingToDiscard = false
        publish()
        onClose()
    }

    override fun keepEditing() {
        isAskingToDiscard = false
        publish()
    }

    override fun bringBack(id: UUID) {
        if (!canBringBack) return
        act(id, Strings.saveFailed) { bringBack.execute(id) }
    }

    override fun requestDeletion(id: UUID) {
        if (isSaving) return
        val row = removed.firstOrNull { it.id == id } ?: return
        error = null
        // The name only: no counts of what goes (ADR-0065 §4).
        val name = LocalizedText.Verbatim(row.name)
        deletion =
            DeletionPrompt(id, Strings.deleteNamedForGoodQuestion(name), Strings.removeChildWarning(name))
        publish()
    }

    override fun cancelDeletion() {
        deletion = null
        publish()
    }

    override fun confirmDeletion(id: UUID) {
        deletion = null
        publish()
        if (isSaving) return
        act(id, Strings.deleteFailed) { deleteForGood.execute(id, now()) }
    }

    // A broad catch, as iOS's: whatever the read throws, the page says the family failed to load. Nothing is logged.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun load() {
        scope.launch {
            val overview =
                try {
                    getFamily.execute()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    mutableState.value = FamilyViewState.Failed(Strings.yourFamilyFailedToLoad)
                    return@launch
                }
            if (overview == null) {
                mutableState.value = FamilyViewState.Failed(Strings.noProfileFound)
                return@launch
            }
            today = readToday()
            lookOptions = overview.childLookOptions
            family = FamilyDraft.of(overview.profile, today)
            stored = family
            removed = rows(overview.profile.removedChildren)
            publish()
        }
    }

    /**
     * Runs an act on the removed child [id] that saves at once, then reads the family again and puts the dad's unsaved
     * changes back on it, so a brought-back child shows in their place and a pending rename is still pending. Only the
     * act's own failure says it failed: once it is done, a failed read takes the row away and says the family didn't
     * load, rather than offer an act that already happened.
     *
     * A broad catch, as iOS's: whatever the act or the read throws, the dad reads a calm line. Nothing is logged.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun act(
        id: UUID,
        failure: LocalizedText,
        work: suspend () -> Unit,
    ) {
        isSaving = true
        error = null
        publish()
        scope.launch {
            try {
                work()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failed: Exception) {
                error = failure
                isSaving = false
                publish()
                return@launch
            }
            try {
                getFamily.execute()?.let { rebase(it.profile) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failed: Exception) {
                removed = removed.filter { it.id != id }
                error = Strings.yourFamilyFailedToLoad
            }
            isSaving = false
            publish()
        }
    }

    /** Called after the act's last suspension, so an edit made while the act ran is kept. */
    private fun rebase(profile: PlayerProfile) {
        val shown = stored ?: return
        val pending = FamilyEdit.of(shown.storedChildren, shown.hasPartner, family.storedChildren, family.hasPartner)
        // A draft the dad already has keeps what only the draft holds, such as the picker's day of a child not born.
        val drafts = family.children + shown.children
        today = readToday()

        fun draft(child: Child): ChildDraft =
            drafts.firstOrNull { it.id == child.id && it.child() == child } ?: ChildDraft.of(child, today)
        stored = shown.copy(children = profile.children.map(::draft), hasPartner = profile.hasPartner)
        family =
            family.copy(
                children = pending.appliedTo(profile.children).map(::draft),
                hasPartner = pending.hasPartner ?: profile.hasPartner,
            )
        removed = rows(profile.removedChildren)
    }

    // A broad catch, as iOS's `try?`: the save is done; a failed read only leaves the removed list as it was.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun readProfileOrNull(): PlayerProfile? =
        try {
            getFamily.execute()?.profile
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            null
        }

    private fun rows(children: List<Child>): List<RemovedChildRow> =
        children.map { child ->
            val name = LocalizedText.Verbatim(child.name)
            RemovedChildRow(child.id, child.name, Strings.bringBackNamed(name), Strings.deleteNamedForGood(name))
        }

    /** Runs [action] once the family has loaded, then shows the form as it is. */
    private inline fun change(action: () -> Unit) {
        if (stored == null) return
        action()
        publish()
    }

    private fun publish() {
        if (stored == null) return
        mutableState.value =
            FamilyViewState.Loaded(
                FamilyForm(
                    children = family.children.indices.map(::card),
                    canAddChild = family.canAddChild,
                    canRemoveChild = family.canRemoveChild,
                    hasPartner = family.hasPartner,
                    latestBirthDay = today.localDate,
                    removed = removed,
                    isFamilyFull = isFamilyFull,
                    canBringBack = canBringBack,
                    canSave = canSave,
                    hasUnsavedChanges = hasUnsavedChanges,
                    isSaving = isSaving,
                    error = error,
                    deletion = deletion,
                    isAskingToDiscard = isAskingToDiscard,
                ),
            )
    }

    private fun card(index: Int): ChildCardState =
        ChildCardState.of(family.children[index], index + 1, today, lookOptions)

    private fun readToday(): CalendarDay = CalendarDay.of(now(), zone())

    private val FamilyDraft.storedChildren: List<Child> get() = children.map { it.child() }
}
