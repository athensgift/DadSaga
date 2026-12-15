package app.dadsaga.presentation.hero

import app.dadsaga.application.GetHeroChoiceUseCase
import app.dadsaga.application.UpdateHeroUseCase
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.LookOption
import app.dadsaga.domain.LookPart
import app.dadsaga.domain.SkinTone
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.HeroOption
import app.dadsaga.presentation.shared.LookRow
import app.dadsaga.presentation.shared.MenuOption
import app.dadsaga.presentation.shared.avatarSkin
import app.dadsaga.presentation.shared.bilingual
import app.dadsaga.presentation.shared.heroFeatures
import app.dadsaga.presentation.shared.heroStyle
import app.dadsaga.presentation.shared.skinTone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * "Your hero" (ADR-0108 §5), iOS's `HeroSettingsViewModel`: the dad changes his hero, skin tone and look after
 * onboarding. Each change shows and is stored at once; progress and wardrobe stay as they are (ADR-0030, ADR-0044 §2).
 * A plain class in Settings' scope, so a save under way when the dad goes back still finishes (ADR-0108 §4). Its
 * actions run on the main thread.
 *
 * @param scope Settings' scope, where the read and the saves run.
 */
class HeroSettingsViewModel(
    private val getHeroChoice: GetHeroChoiceUseCase,
    private val updateHero: UpdateHeroUseCase,
    private val scope: CoroutineScope,
) : HeroSettingsActions {
    private val mutableState = MutableStateFlow<HeroSettingsViewState>(HeroSettingsViewState.Loading)
    val state: StateFlow<HeroSettingsViewState> = mutableState.asStateFlow()

    private data class Selection(
        val heroID: String,
        val skinTone: SkinTone,
        val appearance: DadAppearance,
    ) {
        /**
         * What changed since [stored]: only those parts are sent, so a part this version can't name, or a hero the
         * content lost, stays as stored (ADR-0065 §1).
         */
        fun edit(since: Selection): HeroEdit =
            HeroEdit(
                heroClassID = heroID.takeIf { it != since.heroID },
                dadSkinTone = skinTone.takeIf { it != since.skinTone },
                hair = appearance.hair.takeIf { it != since.appearance.hair },
                hairColor = appearance.hairColor.takeIf { it != since.appearance.hairColor },
                beard = appearance.beard.takeIf { it != since.appearance.beard },
                glasses = appearance.glasses.takeIf { it != since.appearance.glasses },
            )
    }

    private var heroes: List<HeroOption> = emptyList()
    private var options: List<LookOption> = emptyList()

    /** What is shown. */
    private var current: Selection? = null

    /** What the store holds. */
    private var stored: Selection? = null
    private var error: LocalizedText? = null

    /** Saves reach the store in the order asked: the lock is fair. */
    private val saves = Mutex()

    /** Counts changes, so a failed save knows whether a newer change is on its way. */
    private var generation = 0

    init {
        load()
    }

    override fun selectHero(id: String) = change { copy(heroID = id) }

    override fun setSkinTone(skin: AvatarSkin) =
        change {
            val tone = skin.skinTone
            copy(skinTone = tone, appearance = appearance.changingSkinTone(skinTone, tone))
        }

    /** The option already marked is ignored too: it may name a stored value that isn't its own (ADR-0131 §8). */
    override fun selectOption(
        part: String,
        option: String,
    ) {
        val row = (mutableState.value as? HeroSettingsViewState.Loaded)?.looks?.firstOrNull { it.part == part }
        val isNew = row != null && row.selectedID != option && row.options.any { it.id == option }
        val domainPart = DadAppearance.Part.of(part)
        if (!isNew || domainPart == null) return
        val look = current?.appearance?.choosing(option, domainPart) ?: return
        change { copy(appearance = look) }
    }

    // A broad catch, as iOS's: whatever the read throws, the page says the content failed to load. Nothing is logged:
    // the profile is the dad's data.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun load() {
        scope.launch {
            val choice =
                try {
                    getHeroChoice.execute()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    mutableState.value = HeroSettingsViewState.Failed(Strings.contentFailedToLoad)
                    return@launch
                }
            if (choice == null) {
                mutableState.value = HeroSettingsViewState.Failed(Strings.noProfileFound)
                return@launch
            }
            heroes =
                choice.heroClasses.map {
                    HeroOption(it.id, it.title.bilingual(), it.tagline.bilingual(), heroStyle(it.look))
                }
            options = choice.lookOptions
            val selection = Selection(choice.heroClassID, choice.skinTone, choice.appearance)
            stored = selection
            show(selection)
        }
    }

    /**
     * Shows the change, then, after any save already under way, stores what differs from what the store holds, so the
     * store ends with the newest and a failed save's part goes again with the next change. A failed save puts the page
     * back to what is stored, unless a newer change is on its way.
     *
     * A broad catch, as iOS's: whatever the save throws, the dad reads "Couldn't save". Nothing is logged.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun change(edit: Selection.() -> Selection) {
        val before = current ?: return
        val changed = before.edit()
        if (changed == before) return
        error = null
        show(changed)
        generation += 1
        val thisChange = generation
        scope.launch {
            saves.withLock {
                try {
                    val heldBefore = stored ?: return@withLock
                    val heroEdit = changed.edit(since = heldBefore)
                    if (!heroEdit.isEmpty) updateHero.execute(heroEdit)
                    stored = changed
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    val held = stored
                    if (thisChange != generation || held == null) return@withLock
                    error = Strings.saveFailed
                    show(held)
                }
            }
        }
    }

    private fun show(selection: Selection) {
        current = selection
        mutableState.value =
            HeroSettingsViewState.Loaded(
                heroes = heroes,
                selectedHeroID = selection.heroID,
                skin = selection.skinTone.avatarSkin,
                features = selection.appearance.heroFeatures,
                looks = lookRows(selection),
                error = error,
            )
    }

    /**
     * "Your look", iOS's `AppearanceSection`: the rows in the Domain's part order, each in the content's order. "The
     * hero's own" glasses are offered only for a hero who has a pair (ADR-0131 §8).
     */
    private fun lookRows(selection: Selection): List<LookRow> {
        val hasOwnGlasses = heroes.firstOrNull { it.id == selection.heroID }?.style?.hasOwnGlasses == true
        val shown = selection.appearance.asNamed(hasOwnGlasses)
        val offered =
            options.filter { it.part != glassesPart || it.id != herosOwnGlasses || hasOwnGlasses }
        return DadAppearance.Part.entries.map { part ->
            LookRow(
                part = part.rawValue,
                title = part.title,
                options =
                    offered.filter { it.part == LookPart.Dad(part) }.map { MenuOption(it.id, it.title.bilingual()) },
                selectedID = shown.optionID(part),
            )
        }
    }

    /**
     * This look in the choices the menus name: what 1.0 stored for the glasses reads as what the hero is drawn with,
     * his own pair when he [has one][hasOwnGlasses], or none or round (ADR-0131 §8).
     */
    private fun DadAppearance.asNamed(hasOwnGlasses: Boolean): DadAppearance =
        when (glasses) {
            DadAppearance.Glasses.HEROS -> {
                if (hasOwnGlasses) this else copy(glasses = DadAppearance.Glasses.OFF)
            }

            DadAppearance.Glasses.ROUND_UNDER_HEROS -> {
                copy(glasses = if (hasOwnGlasses) DadAppearance.Glasses.HEROS else DadAppearance.Glasses.ROUND)
            }

            DadAppearance.Glasses.OFF, DadAppearance.Glasses.ROUND, DadAppearance.Glasses.SQUARE -> {
                this
            }
        }

    private val DadAppearance.Part.title: LocalizedText
        get() =
            when (this) {
                DadAppearance.Part.HAIR -> Strings.hair
                DadAppearance.Part.HAIR_COLOR -> Strings.hairColour
                DadAppearance.Part.BEARD -> Strings.beard
                DadAppearance.Part.GLASSES -> Strings.glasses
            }

    private companion object {
        val glassesPart = LookPart.Dad(DadAppearance.Part.GLASSES)
        val herosOwnGlasses =
            DadAppearance(glasses = DadAppearance.Glasses.HEROS).optionID(DadAppearance.Part.GLASSES)
    }
}
