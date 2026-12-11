@file:OptIn(ExperimentalMaterial3Api::class)

package app.dadsaga.presentation.film.view

import android.content.ActivityNotFoundException
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.film.SagaFilmFormat
import app.dadsaga.presentation.film.SagaFilmMade
import app.dadsaga.presentation.film.SagaFilmSheetHost
import app.dadsaga.presentation.film.SagaFilmViewModel
import app.dadsaga.presentation.film.SagaFilmViewState
import app.dadsaga.presentation.film.platform.SagaFilmShare
import app.dadsaga.presentation.shared.HidingSheet
import app.dadsaga.presentation.shared.SheetTopRow
import app.dadsaga.presentation.shared.rememberGuardedSheetState
import app.dadsaga.presentation.shared.text
import java.util.UUID

/**
 * The film sheet over the tabs while [host] has one open (ADR-0037 §4, ADR-0123 §1): a Material modal bottom sheet,
 * full height. While a film is made nothing but its own Close takes it away, not a swipe, Back or the scrim, and the
 * screen stays on: a locked phone stops the film like leaving the app. Closing it stops the film and deletes it.
 */
@Composable
fun SagaFilmSheetRoute(host: SagaFilmSheetHost) {
    val shown by host.sheet.collectAsStateWithLifecycle()
    HidingSheet(shown, { it.id }) { drawn, isOpen, onGone ->
        FilmSheet(drawn.viewModel, host, isOpen, onGone)
    }
}

@Composable
private fun FilmSheet(
    viewModel: SagaFilmViewModel,
    host: SagaFilmSheetHost,
    isOpen: Boolean,
    onGone: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.onAppear() }
    val isMaking = isOpen && state is SagaFilmViewState.Making
    val sheetState = rememberGuardedSheetState(saving = isMaking, unsaved = false, onDismiss = {})
    LaunchedEffect(isOpen) {
        if (!isOpen) {
            sheetState.hide()
            onGone()
        }
    }
    // Animations off (ADR-0095 §1): the effect's context holds the scale, which the system changes in place; it is read
    // at the tap, as iOS reads Reduce Motion.
    var motion by remember { mutableStateOf<MotionDurationScale?>(null) }
    LaunchedEffect(Unit) { motion = coroutineContext[MotionDurationScale] }
    val context = LocalContext.current
    val actions = remember(viewModel, host, context) { ViewModelFilmActions(viewModel, host, context) }
    ModalBottomSheet(
        onDismissRequest = { if (isOpen) host.close() else onGone() },
        sheetState = sheetState,
        sheetGesturesEnabled = !isMaking,
        containerColor = DSColor.background,
        properties =
            ModalBottomSheetProperties(
                shouldDismissOnBackPress = !isMaking,
                shouldDismissOnClickOutside = !isMaking,
            ),
        // The drag handle already sits below the status bar at full height: the content takes no top inset again.
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(
                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
            )
        },
    ) {
        // While a film is made Back does nothing: only Close stops it.
        BackHandler(enabled = isMaking) {}
        KeepScreenOn(isMaking)
        SheetTopRow(
            icon = R.drawable.symbol_close,
            label = Strings.close.text(),
            title = viewModel.title.text(),
            enabled = isOpen,
            onClick = host::close,
        )
        SagaFilmSheet(state, actions, reduceMotion = { motion?.scaleFactor == 0f }, Modifier.weight(1f))
    }
}

/** The screen stays on while [isOn]; off again once it isn't, or the sheet leaves. */
@Composable
private fun KeepScreenOn(isOn: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, isOn) {
        view.keepScreenOn = isOn
        onDispose { view.keepScreenOn = false }
    }
}

/** The sheet's actions on its view model; sharing opens the system's share sheet over it. */
@Suppress("TooManyFunctions") // SagaFilmActions', one each.
private class ViewModelFilmActions(
    private val viewModel: SagaFilmViewModel,
    private val host: SagaFilmSheetHost,
    private val context: Context,
) : SagaFilmActions {
    override fun close() {
        host.close()
    }

    override fun reload() {
        viewModel.reload()
    }

    override fun selectChild(id: UUID) {
        viewModel.selectChild(id)
    }

    override fun selectPeriod(id: String) {
        viewModel.selectPeriod(id)
    }

    override fun selectFormat(format: SagaFilmFormat) = viewModel.selectFormat(format)

    override fun selectMusic(id: String) {
        viewModel.selectMusic(id)
    }

    override fun listenToMusic() = viewModel.listenToMusic()

    override fun stopMusic() = viewModel.stopMusic()

    override fun setShowsDates(showsDates: Boolean) {
        viewModel.setShowsDates(showsDates)
    }

    override fun makeFilm(reduceMotion: Boolean) {
        viewModel.makeFilm(reduceMotion)
    }

    override fun cancel() = viewModel.cancel()

    override fun makeAnother() {
        viewModel.makeAnother()
    }

    override fun saveToGallery() {
        viewModel.saveToGallery()
    }

    override fun share(made: SagaFilmMade) {
        try {
            context.startActivity(SagaFilmShare.intent(host.filmUri(made.file), made.title))
        } catch (
            @Suppress("SwallowedException") error: ActivityNotFoundException,
        ) {
            // The system's chooser is always there; a phone without it has nothing to share with.
        }
    }
}
