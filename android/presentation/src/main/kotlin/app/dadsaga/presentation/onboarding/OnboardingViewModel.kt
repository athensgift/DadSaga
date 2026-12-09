package app.dadsaga.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dadsaga.application.LoadContentCatalogUseCase
import app.dadsaga.application.SaveProfileUseCase
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildGender
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.datatransfer.DataImportViewModel
import app.dadsaga.presentation.shared.ChildCardState
import app.dadsaga.presentation.shared.ChildDraft
import app.dadsaga.presentation.shared.FamilyDraft
import app.dadsaga.presentation.shared.HeroOption
import app.dadsaga.presentation.shared.avatarSkin
import app.dadsaga.presentation.shared.bilingual
import app.dadsaga.presentation.shared.calendarDay
import app.dadsaga.presentation.shared.gender
import app.dadsaga.presentation.shared.heroStyle
import app.dadsaga.presentation.shared.localDate
import app.dadsaga.presentation.shared.skinTone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * Onboarding (ADR-0097 §2), iOS's `OnboardingViewModel`: the dad's children (one to four) and whether he raises them
 * with a partner, then his hero class and skin tone, saved as his profile. It imports neither Compose nor `android.*`,
 * so its tests run on the JVM. Its actions run on the main thread, as the screen's are, and act only once the catalog
 * has loaded.
 *
 * @param onFinished called once the profile is saved, as the last thing [finish] does: the root ends the session this
 *   view model lives in (ADR-0097 §5).
 * @param now read for "today" at start, on [addChild] and on [onForeground], and for the save's date.
 * @param zone the zone "today" is read in.
 * @param newID the ids of the player and of each child.
 * @param makeImport builds "Import data"'s view model in this one's scope (ADR-0109 §11), iOS's `MakeImport`; `null`
 *   hides the button.
 * @param scope where the load and the save run, cancelled when the view model is cleared.
 */
@Suppress("TooManyFunctions") // The screen's actions, one function each (ADR-0097 §2).
class OnboardingViewModel(
    private val loadCatalog: LoadContentCatalogUseCase,
    private val saveProfile: SaveProfileUseCase,
    private val onFinished: () -> Unit,
    private val now: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val newID: () -> UUID = UUID::randomUUID,
    private val makeImport: ((CoroutineScope) -> DataImportViewModel)? = null,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope),
    OnboardingActions {
    private val mutableState = MutableStateFlow<OnboardingViewState>(OnboardingViewState.Loading)
    val state: StateFlow<OnboardingViewState> = mutableState.asStateFlow()
    private val mutableImporter = MutableStateFlow<DataImportViewModel?>(null)

    /** "Import data"'s sheet while it is open; kept here, so a recreation keeps the open sheet (ADR-0109 §11). */
    val importer: StateFlow<DataImportViewModel?> = mutableImporter.asStateFlow()

    /** Whether step 1 offers "Import data". */
    val canImport: Boolean get() = makeImport != null

    /** "Import data": opens the sheet with a new import; ignored while one is open. */
    fun openImport() {
        if (mutableImporter.value != null) return
        mutableImporter.value = makeImport?.invoke(viewModelScope)
    }

    /** The sheet closed; ignored while its import works. A copy read but not answered is let go. */
    fun closeImport() {
        val open = mutableImporter.value ?: return
        if (open.isWorking) return
        open.closed()
        mutableImporter.value = null
    }

    private var today: CalendarDay = readToday()
    private var family = FamilyDraft(children = listOf(ChildDraft(id = newID(), birthDay = today)))
    private var heroes: List<HeroOption> = emptyList()
    private var isLoaded = false
    private var step = OnboardingStep.CHILDREN
    private var selectedHeroID: String? = null
    private var isSaving = false
    private var error: LocalizedText? = null

    init {
        load()
    }

    override fun retry() {
        if (mutableState.value !is OnboardingViewState.Failed) return
        mutableState.value = OnboardingViewState.Loading
        load()
    }

    /** Back in the app, perhaps a day later: a child can be born today. */
    override fun onForeground() {
        today = readToday()
        publish()
    }

    override fun addChild() =
        change {
            if (!family.canAddChild) return@change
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

    override fun setHasPartner(hasPartner: Boolean) = change { family = family.copy(hasPartner = hasPartner) }

    override fun continueToHero() = change { if (family.isComplete) step = OnboardingStep.HERO }

    override fun backToChildren() = change { step = OnboardingStep.CHILDREN }

    override fun setDadSkin(skin: AvatarSkin) = change { family = family.copy(dadSkinTone = skin.skinTone) }

    override fun selectHero(id: String) =
        change {
            selectedHeroID = id
            error = null
        }

    // A broad catch, as iOS's: whatever the save throws, the dad reads "Couldn't save" and can try again. Nothing is
    // logged, as on iOS: the profile is the dad's data.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun finish() {
        val heroID = selectedHeroID
        if (!isLoaded || heroID == null || isSaving) return
        // Who this player is, from now on the author of every entry (ADR-0065 §5). The look is the standard one for
        // the tone (ADR-0044 §2), PlayerProfile's default.
        val profile =
            PlayerProfile(
                id = newID(),
                children = family.children.map { it.child() },
                heroClassID = heroID,
                dadSkinTone = family.dadSkinTone,
                hasPartner = family.hasPartner,
            )
        // Set before the save suspends, so a second tap does nothing; the last error goes, so the same one is read
        // out again.
        isSaving = true
        error = null
        publish()
        viewModelScope.launch {
            try {
                saveProfile.execute(profile, now())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                isSaving = false
                error = Strings.saveFailed
                publish()
                return@launch
            }
            // The last thing: it ends the session this view model lives in (ADR-0097 §5).
            onFinished()
        }
    }

    // A broad catch, as iOS's: whatever the content throws, the dad reads that it failed and can try again. The
    // content is bundled, so a failure is the build's and its tests', not one to log.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun load() {
        viewModelScope.launch {
            val loaded =
                try {
                    loadCatalog.execute().heroClasses.map {
                        HeroOption(it.id, it.title.bilingual(), it.tagline.bilingual(), heroStyle(it.look))
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    null
                }
            if (loaded == null) {
                mutableState.value = OnboardingViewState.Failed(Strings.contentFailedToLoad, Strings.tryAgain)
            } else {
                heroes = loaded
                isLoaded = true
                publish()
            }
        }
    }

    /** Runs [action] once the catalog has loaded, then shows the form as it is. */
    private inline fun change(action: () -> Unit) {
        if (!isLoaded) return
        action()
        publish()
    }

    private fun publish() {
        if (!isLoaded) return
        mutableState.value =
            OnboardingViewState.Loaded(
                step = step,
                children = family.children.mapIndexed { index, child -> ChildCardState.of(child, index + 1, today) },
                canAddChild = family.canAddChild,
                canRemoveChild = family.canRemoveChild,
                canContinue = family.isComplete,
                hasPartner = family.hasPartner,
                latestBirthDay = today.localDate,
                heroes = heroes,
                dadSkin = family.dadSkinTone.avatarSkin,
                selectedHeroID = selectedHeroID,
                isSaving = isSaving,
                error = error,
            )
    }

    private fun readToday(): CalendarDay = CalendarDay.of(now(), zone())
}
