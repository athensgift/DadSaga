package app.dadsaga.presentation.root

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import app.dadsaga.designsystem.PrimaryButton
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.ContentUnavailable
import app.dadsaga.presentation.shared.text

/**
 * The calm screen (ADR-0026, ADR-0096 §4), iOS's `StoreUnavailableView`: the saga couldn't be opened, everything is
 * still on the phone, and "Try again" reads it again. It blames no one and offers no reset (ADR-0006). Drawn through
 * [ContentUnavailable] (ADR-0097 §9).
 */
@Composable
fun StoreUnavailableScreen(
    state: RootViewState.Unavailable,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ContentUnavailable(
        icon = painterResource(R.drawable.symbol_book),
        title = state.title.text(),
        modifier = modifier,
        message = state.message.text(),
    ) {
        PrimaryButton(state.retry.text(), onClick = onRetry)
    }
}
