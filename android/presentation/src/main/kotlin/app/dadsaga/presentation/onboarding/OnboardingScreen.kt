package app.dadsaga.presentation.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.presentation.R
import app.dadsaga.presentation.datatransfer.ImportSheet
import app.dadsaga.presentation.shared.ContentUnavailable
import app.dadsaga.presentation.shared.text
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Onboarding with its view model (ADR-0097 §5): it collects the state with the lifecycle, and each time the screen
 * starts again after a stop it tells the view model, which reads today again.
 */
@Composable
fun OnboardingRoute(
    viewModel: OnboardingViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Only a start that follows a stop, as the root's: never the first start or a recreation.
    val stopped = remember { AtomicBoolean(false) }
    LifecycleStartEffect(viewModel) {
        if (stopped.getAndSet(false)) viewModel.onForeground()
        onStopOrDispose { stopped.set(true) }
    }
    val importer by viewModel.importer.collectAsStateWithLifecycle()
    OnboardingScreen(state, viewModel, modifier, onImport = viewModel::openImport.takeIf { viewModel.canImport })
    importer?.let { ImportSheet(it, onClose = viewModel::closeImport) }
}

/**
 * The ground while the catalog loads, the failure with "Try again", or the two steps (ADR-0097 §7–§9). The steps slide
 * forward and back, and each keeps its saved state, its scroll for instance, while the other shows. Back from the hero
 * returns to the children; from the children it leaves the app, as from the root's Adventure.
 */
@Composable
fun OnboardingScreen(
    state: OnboardingViewState,
    actions: OnboardingActions,
    modifier: Modifier = Modifier,
    onImport: (() -> Unit)? = null,
) {
    when (state) {
        OnboardingViewState.Loading -> {
            Box(modifier.fillMaxSize().background(DSColor.background))
        }

        is OnboardingViewState.Failed -> {
            ContentUnavailable(painterResource(R.drawable.symbol_warning), state.message.text(), modifier) {
                FilledTonalButton(onClick = actions::retry) { Text(state.retry.text()) }
            }
        }

        is OnboardingViewState.Loaded -> {
            Steps(state, actions, modifier, onImport)
        }
    }
}

@Composable
private fun Steps(
    state: OnboardingViewState.Loaded,
    actions: OnboardingActions,
    modifier: Modifier,
    onImport: (() -> Unit)?,
) {
    val holder = rememberSaveableStateHolder()
    BackHandler(enabled = state.step == OnboardingStep.HERO, onBack = actions::backToChildren)
    AnimatedContent(
        targetState = state.step,
        modifier = modifier.fillMaxSize().background(DSColor.background),
        transitionSpec = {
            val forward = targetState > initialState
            (slideInHorizontally { if (forward) it else -it } + fadeIn()) togetherWith
                (slideOutHorizontally { if (forward) -it / SLIDE_OUT_SHARE else it / SLIDE_OUT_SHARE } + fadeOut())
        },
        label = "onboarding step",
    ) { step ->
        holder.SaveableStateProvider(step) {
            when (step) {
                OnboardingStep.CHILDREN -> ChildrenStep(state, actions, onImport = onImport)
                OnboardingStep.HERO -> HeroStep(state, actions)
            }
        }
    }
}

/** The step leaving moves a third of the width, as a pushed screen's does. */
private const val SLIDE_OUT_SHARE = 3
