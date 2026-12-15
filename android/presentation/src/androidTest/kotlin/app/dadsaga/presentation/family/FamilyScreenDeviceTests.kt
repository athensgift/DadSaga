package app.dadsaga.presentation.family

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.ChildGender
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.LocalizedText.Verbatim
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import app.dadsaga.presentation.shared.ChildCardState
import app.dadsaga.presentation.shared.ChildLookSection
import app.dadsaga.presentation.shared.CompanionStage
import app.dadsaga.presentation.shared.LookRow
import app.dadsaga.presentation.shared.MenuOption
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

/**
 * "My family" (ADR-0108 §8), with fixed states and a recorder. Run by hand on the emulator:
 * `./gradlew :presentation:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class FamilyScreenDeviceTests {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val resources = InstrumentationRegistry.getInstrumentation().targetContext.resourcesInAppLanguage()

    private fun LocalizedText.string(): String = resolve(resources)

    private val asked = mutableListOf<String>()

    private val actions =
        object : FamilyActions {
            // The name field reports its text as it is first drawn: not an act of the dad's.
            override fun setName(
                id: UUID,
                name: String,
            ) = Unit

            override fun setBorn(
                id: UUID,
                born: Boolean,
            ) = Unit

            override fun pickBirthDay(
                id: UUID,
                day: LocalDate,
            ) = Unit

            override fun setGender(
                id: UUID,
                gender: ChildGender,
            ) = Unit

            override fun setSkinTone(
                id: UUID,
                skin: AvatarSkin,
            ) = Unit

            override fun removeChild(id: UUID) = Unit

            override fun addChild() {
                asked += "add"
            }

            override fun selectLookOption(
                id: UUID,
                part: String,
                option: String,
            ) {
                asked += "$part $option for $id"
            }

            override fun setHasPartner(hasPartner: Boolean) = Unit

            override fun save() {
                asked += "save"
            }

            override fun goBack() {
                asked += "back"
            }

            override fun discard() {
                asked += "discard"
            }

            override fun keepEditing() {
                asked += "keep editing"
            }

            override fun bringBack(id: UUID) {
                asked += "bring back $id"
            }

            override fun requestDeletion(id: UUID) {
                asked += "ask to delete $id"
            }

            override fun cancelDeletion() {
                asked += "cancel deletion"
            }

            override fun confirmDeletion(id: UUID) {
                asked += "delete $id"
            }
        }

    private val today = LocalDate.of(2026, 12, 8)
    private val eleniID = UUID.randomUUID()

    private val look =
        ChildLookSection(
            listOf(
                LookRow(
                    "childHair",
                    Strings.hair,
                    listOf(MenuOption("automatic", Strings.automatic), MenuOption("curly", Verbatim("Curly"))),
                    "automatic",
                ),
                LookRow("childGlasses", Strings.glasses, listOf(MenuOption("none", Verbatim("No glasses"))), "none"),
            ),
        )

    private fun child(
        name: String,
        look: ChildLookSection? = this.look,
    ) = ChildCardState(
        UUID.randomUUID(),
        1,
        name,
        isBorn = true,
        birthDay = today.minusMonths(4),
        gender = ChildGender.BOY,
        skin = AvatarSkin.MEDIUM_LIGHT,
        features = ChildFeatures.STANDARD,
        companion = CompanionStage.BABY,
        look = look,
    )

    private val eleni =
        RemovedChildRow(
            eleniID,
            "Ελένη",
            bringBackLabel = Strings.bringBackNamed(Verbatim("Ελένη")),
            deleteLabel = Strings.deleteNamedForGood(Verbatim("Ελένη")),
        )

    private fun form(
        children: List<ChildCardState> = listOf(child("Νίκος")),
        removed: List<RemovedChildRow> = listOf(eleni),
        isFamilyFull: Boolean = false,
        canSave: Boolean = false,
        hasUnsavedChanges: Boolean = false,
        deletion: DeletionPrompt? = null,
        isAskingToDiscard: Boolean = false,
    ) = FamilyForm(
        children = children,
        canAddChild = !isFamilyFull,
        canRemoveChild = children.size > 1,
        hasPartner = true,
        latestBirthDay = today,
        removed = removed,
        isFamilyFull = isFamilyFull,
        canBringBack = !isFamilyFull,
        canSave = canSave,
        hasUnsavedChanges = hasUnsavedChanges,
        isSaving = false,
        error = null,
        deletion = deletion,
        isAskingToDiscard = isAskingToDiscard,
    )

    private fun show(form: FamilyForm) {
        rule.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                FamilyScreen(FamilyViewState.Loaded(form), actions)
            }
        }
        rule.waitForIdle()
    }

    private fun lookHeader(index: Int = 0) = rule.onAllNodes(hasText(Strings.look.string()) and hasClickAction())[index]

    private val offersToExpand = SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)
    private val offersToCollapse = SemanticsMatcher.keyIsDefined(SemanticsActions.Collapse)

    @Test
    fun givenAChildsLook_whenItsRowIsTapped_thenItOpensAndTalkBackHearsItExpandedThenCollapsed() {
        show(form())
        val hair = hasContentDescription(Strings.hair.string())
        lookHeader().performScrollTo().assert(offersToExpand).assert(!offersToCollapse)
        rule.onNode(hair).assertDoesNotExist()

        lookHeader().performClick()

        lookHeader().assert(offersToCollapse).assert(!offersToExpand)
        rule.onNode(hair).performScrollTo().assertIsDisplayed()
        lookHeader().performScrollTo().performSemanticsAction(SemanticsActions.Collapse)
        rule.onNode(hair).assertDoesNotExist()
        assertEquals(emptyList<String>(), asked)
    }

    @Test
    fun givenTheOpenLook_whenAnOptionIsChosen_thenItIsSentForThatChild() {
        val child = child("Νίκος")
        show(form(children = listOf(child)))
        lookHeader().performScrollTo().performClick()

        rule
            .onNode(
                hasContentDescription(Strings.hair.string()) and
                    SemanticsMatcher.expectValue(
                        SemanticsProperties.StateDescription,
                        Strings.automatic.string(),
                    ),
            ).performScrollTo()
            .performClick()
        rule.onNodeWithText("Curly").performClick()

        assertEquals(listOf("childHair curly for ${child.id}"), asked)
    }

    @Test
    fun givenTwoChildren_whenOneLookIsOpenAndThePageIsMadeAgain_thenThatOneAloneIsStillOpen() {
        val restoration = StateRestorationTester(rule)
        val form = form(children = listOf(child("Νίκος"), child("Μαρία")))
        restoration.setContent {
            DadSagaTheme(darkTheme = false, increasedContrast = false) {
                FamilyScreen(FamilyViewState.Loaded(form), actions)
            }
        }
        lookHeader(1).performScrollTo().performClick()

        restoration.emulateSavedInstanceStateRestore()

        lookHeader(0).assert(offersToExpand)
        lookHeader(1).assert(offersToCollapse)
    }

    @Test
    fun givenACardWithNoLook_whenShown_thenItHasNoRowForIt() {
        show(form(children = listOf(child("Νίκος", look = null))))
        rule.onNodeWithText(Strings.look.string()).assertDoesNotExist()
    }

    @Test
    fun givenARemovedChild_whenShown_thenTheCardNamesHerAndNothingElse() {
        show(form())
        rule.onNodeWithText(Strings.removedFromTheFamily.string()).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Ελένη").assertIsDisplayed()
    }

    @Test
    fun givenARemovedChild_whenHerButtonsAreTapped_thenTheyAreNamedForHerAndSendHerID() {
        show(form())
        val bringBack = Strings.bringBackNamed(Verbatim("Ελένη")).string()
        val delete = Strings.deleteNamedForGood(Verbatim("Ελένη")).string()
        rule.onNodeWithContentDescription(bringBack).performScrollTo().performClick()
        rule.onNodeWithContentDescription(delete).performScrollTo().performClick()
        assertEquals(listOf("bring back $eleniID", "ask to delete $eleniID"), asked)
    }

    @Test
    fun givenAFullFamily_whenShown_thenBringBackIsGoneAndTheLineSaysWhy() {
        show(form(children = List(4) { child("Παιδί") }, isFamilyFull = true))
        rule.onNodeWithText(Strings.bringBack.string()).assertDoesNotExist()
        rule.onNodeWithText(Strings.familyFull.string()).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(Strings.addAChild.string()).assertDoesNotExist()
    }

    @Test
    fun givenNothingToSave_whenShown_thenSaveIsDisabledUntilItCanSave() {
        show(form(canSave = false))
        rule.onNode(hasText(Strings.save.string()) and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun givenAChangeToSave_whenSaveIsTapped_thenItSaves() {
        show(form(canSave = true, hasUnsavedChanges = true))
        rule.onNode(hasText(Strings.save.string()) and hasClickAction()).assertIsEnabled().performClick()
        assertEquals(listOf("save"), asked)
    }

    @Test
    fun givenThePage_whenBackIsTapped_thenItAsksTheViewModel() {
        show(form())
        rule.onNodeWithContentDescription(Strings.back.string()).performClick()
        assertEquals(listOf("back"), asked)
    }

    @Test
    fun givenTheDiscardQuestion_whenDiscardOrKeepEditing_thenEachIsSent() {
        show(form(canSave = true, hasUnsavedChanges = true, isAskingToDiscard = true))
        rule.onNodeWithText(Strings.discardChangesQuestion.string()).assertIsDisplayed()
        rule.onNodeWithText(Strings.keepEditing.string()).performClick()
        rule.onNodeWithText(Strings.discard.string()).performClick()
        assertEquals(listOf("keep editing", "discard"), asked)
    }

    @Test
    fun givenTheDeletionQuestion_whenShown_thenItNamesTheChildWithNoNumber() {
        val prompt =
            DeletionPrompt(
                eleniID,
                Strings.deleteNamedForGoodQuestion(Verbatim("Ελένη")),
                Strings.removeChildWarning(Verbatim("Ελένη")),
            )
        show(form(deletion = prompt))
        rule.onNodeWithText(prompt.title.string()).assertIsDisplayed()
        rule.onNodeWithText(prompt.message.string()).assertIsDisplayed()
        assertEquals(false, prompt.message.string().any(Char::isDigit))
        rule.onNodeWithText(Strings.cancel.string()).performClick()
        assertEquals(listOf("cancel deletion"), asked)
    }
}
