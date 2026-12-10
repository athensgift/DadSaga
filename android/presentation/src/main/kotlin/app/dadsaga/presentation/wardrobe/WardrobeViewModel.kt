package app.dadsaga.presentation.wardrobe

import app.dadsaga.application.GetWardrobeUseCase
import app.dadsaga.application.SetOutfitChoiceUseCase
import app.dadsaga.application.Wardrobe
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.skillName
import app.dadsaga.presentation.shared.SagaTexts
import app.dadsaga.presentation.shared.avatarSkin
import app.dadsaga.presentation.shared.bilingual
import app.dadsaga.presentation.shared.heroFeatures
import app.dadsaga.presentation.shared.heroItem
import app.dadsaga.presentation.shared.heroStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The wardrobe (ADR-0108 §6), iOS's `WardrobeViewModel`: choose, per slot, which earned item the hero wears, or
 * nothing, or Automatic. Only what the hero has is shown, without XP (ADR-0055 §8). A plain class in Settings'
 * scope, so a save under way when the dad goes back still finishes (ADR-0108 §4). Its actions run on the main thread.
 *
 * @param scope Settings' scope, where the reads and the saves run.
 */
class WardrobeViewModel(
    private val getWardrobe: GetWardrobeUseCase,
    private val setChoice: SetOutfitChoiceUseCase,
    private val scope: CoroutineScope,
) : WardrobeActions {
    private val mutableState = MutableStateFlow<WardrobeViewState>(WardrobeViewState.Loading)
    val state: StateFlow<WardrobeViewState> = mutableState.asStateFlow()

    private var wardrobe: Wardrobe? = null
    private var error: LocalizedText? = null

    /**
     * Slots with a save under way, and the choice tapped meanwhile, which is saved next: one save at a time for each
     * slot, so the last tap is the one stored.
     */
    private val savingSlots = mutableSetOf<Skill>()
    private val nextChoices = mutableMapOf<Skill, OutfitChoice>()

    /** Each read takes a number; only the latest may change the page. A tap makes any read under way stale. */
    private var generation = 0

    init {
        load()
    }

    /** Settings' tab shows again: the page reads again, as iOS's `.task`, unless one of its saves is under way. */
    fun settingsShown() {
        if (savingSlots.isEmpty()) load()
    }

    override fun select(
        slot: String,
        option: String,
    ) {
        val wardrobe = wardrobe
        val skill = Skill.of(slot)
        if (wardrobe == null || skill == null) return
        val choice = choice(option, skill, wardrobe) ?: return
        generation += 1
        // Only this slot changes on screen, so a reply for another slot never undoes a tap made meanwhile.
        val stored = wardrobe.outfit.choices[skill]
        // The last error goes as the next try starts, so the same error again is read out again.
        error = null
        show(choice.takeIf { it != OutfitChoice.Automatic }, skill)
        if (savingSlots.add(skill)) {
            scope.launch {
                try {
                    save(choice, skill, stored)
                } finally {
                    savingSlots.remove(skill)
                }
            }
        } else {
            nextChoices[skill] = choice
        }
    }

    /** The choice [option] names in [skill]'s slot; `null` for an item the hero hasn't earned. */
    private fun choice(
        option: String,
        skill: Skill,
        wardrobe: Wardrobe,
    ): OutfitChoice? =
        when (option) {
            AUTOMATIC_ID -> OutfitChoice.Automatic
            HIDDEN_ID -> OutfitChoice.Hidden
            else -> OutfitChoice.Item(option).takeIf { wardrobe.isEarned(option, skill) }
        }

    // A broad catch, as iOS's: whatever the read throws, the page says the wardrobe failed to load, or keeps the one
    // it showed (ADR-0108 §6). Nothing is logged: the wardrobe is the dad's data.
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun load() {
        generation += 1
        val number = generation
        scope.launch {
            val read =
                try {
                    getWardrobe.execute()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    if (number == generation && wardrobe == null) {
                        mutableState.value = WardrobeViewState.Failed(Strings.theWardrobeFailedToLoad)
                    }
                    return@launch
                }
            if (number != generation) return@launch
            wardrobe = read
            publish()
        }
    }

    /**
     * Saves [choice], then the one tapped meanwhile, until none is waiting. Only the last one's reply shows: what is
     * stored then, the one before it if it failed.
     *
     * A broad catch, as iOS's: whatever the save throws, the dad reads "Couldn't save". Nothing is logged.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun save(
        choice: OutfitChoice,
        skill: Skill,
        before: OutfitChoice?,
    ) {
        var stored = before
        var next: OutfitChoice? = choice
        while (next != null) {
            val didFail =
                try {
                    stored = setChoice.execute(skill, next).choices[skill]
                    false
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    true
                }
            next = nextChoices.remove(skill)
            if (next != null) continue
            if (didFail) error = Strings.saveFailed
            show(stored, skill)
        }
    }

    private fun show(
        choice: OutfitChoice?,
        skill: Skill,
    ) {
        val wardrobe = wardrobe ?: return
        val choices =
            if (choice ==
                null
            ) {
                wardrobe.outfit.choices - skill
            } else {
                wardrobe.outfit.choices + (skill to choice)
            }
        this.wardrobe = wardrobe.copy(outfit = wardrobe.outfit.copy(choices = choices))
        publish()
    }

    private fun publish() {
        val wardrobe = wardrobe ?: return
        val profile = wardrobe.profile
        mutableState.value =
            WardrobeViewState.Loaded(
                WardrobeContent(
                    heroStyle = heroStyle(wardrobe.hero?.look),
                    skin = (profile?.dadSkinTone ?: SkinTone.MEDIUM_LIGHT).avatarSkin,
                    features = (profile?.dadAppearance ?: DadAppearance()).heroFeatures,
                    gear = wardrobe.equipped.mapNotNull { heroItem(it.look) },
                    medals = wardrobe.progress.allDefeatedBossIDs.size,
                    slots = Skill.entries.mapNotNull { slot(it, wardrobe) },
                    emptyMessage = Strings.heroEarningsEmpty.takeIf { wardrobe.earned.isEmpty() },
                ),
                error,
            )
    }

    /** `null` while the hero has nothing for this slot. */
    private fun slot(
        skill: Skill,
        wardrobe: Wardrobe,
    ): WardrobeSlot? {
        val items = wardrobe.earned.filter { it.skill == skill }
        if (items.isEmpty()) return null
        val choice = wardrobe.outfit.choice(skill)
        // An item chosen before a rename is still the one shown as chosen (ADR-0048 §5).
        val chosenID = (choice as? OutfitChoice.Item)?.id
        val options =
            listOf(
                WardrobeOption(
                    id = AUTOMATIC_ID,
                    title = Strings.automatic,
                    detail = Strings.theBestOne,
                    isSelected = choice == OutfitChoice.Automatic,
                    item = null,
                ),
                WardrobeOption(
                    id = HIDDEN_ID,
                    title = Strings.nothing,
                    detail = null,
                    isSelected = choice == OutfitChoice.Hidden,
                    item = null,
                ),
            ) +
                items.map { item ->
                    WardrobeOption(
                        id = item.id,
                        title = item.title.bilingual(),
                        detail = null,
                        isSelected = chosenID != null && item.has(chosenID),
                        item = heroItem(item.look),
                    )
                }
        return WardrobeSlot(skill.rawValue, skillName(skill), SagaTexts.symbol(skill), options)
    }

    private companion object {
        const val AUTOMATIC_ID = "automatic"
        const val HIDDEN_ID = "hidden"
    }
}
