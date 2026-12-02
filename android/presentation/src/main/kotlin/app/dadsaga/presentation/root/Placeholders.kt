package app.dadsaga.presentation.root

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.text

/**
 * A tab whose screen hasn't come yet: its title, as a heading, at the top start of the safe area (ADR-0096 §5).
 * Adventure keeps it until 2.6a, Timeline until 2.7, Map until 2.8 and Settings until 2.9a. It promises nothing.
 */
@Composable
fun TabPlaceholder(
    title: LocalizedText,
    modifier: Modifier = Modifier,
) {
    LargeTitle(title, modifier)
}

/** Onboarding, until 2.5b: the app's name. */
@Composable
internal fun OnboardingPlaceholder(modifier: Modifier = Modifier) {
    LargeTitle(Strings.appName, modifier)
}

@Composable
private fun LargeTitle(
    title: LocalizedText,
    modifier: Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(DSColor.background)
            .safeDrawingPadding()
            .padding(DSSpacing.l.dp),
    ) {
        Text(
            title.text(),
            Modifier.semantics { heading() },
            style = DSFont.largeTitle.style,
            color = DSColor.textPrimary,
        )
    }
}
