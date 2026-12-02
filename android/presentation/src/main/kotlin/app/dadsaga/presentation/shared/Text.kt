package app.dadsaga.presentation.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage

/** The widest a column of text grows on a wide window (iOS's `readableWidth`). */
val ReadableWidth: Dp = 560.dp

/**
 * The text in the language the app speaks, where it is drawn (ADR-0096 §2): through `resourcesInAppLanguage()`, so a
 * plural's form follows the language shown, not the phone's first. Made again when the configuration changes.
 */
@Composable
fun LocalizedText.text(): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val resources = remember(context, configuration) { context.resourcesInAppLanguage() }
    return resolve(resources)
}
