package app.dadsaga.presentation.shared

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import java.util.Locale

/** The widest a column of text grows on a wide window (iOS's `readableWidth`). */
val ReadableWidth: Dp = 560.dp

/**
 * The text in the language the app speaks, where it is drawn (ADR-0096 §2): through `resourcesInAppLanguage()`, so a
 * plural's form follows the language shown, not the phone's first. Made again when the configuration changes.
 */
@Composable
fun LocalizedText.text(): String = resolve(appResources())

/**
 * The locale the app speaks, where it is drawn (ADR-0097 §10): the first of `resourcesInAppLanguage()`'s. A date the
 * screen formats, and the date dialog's month names, follow it rather than the phone's first language.
 */
@Composable
fun appLocale(): Locale = appResources().configuration.locales[0]

@Composable
private fun appResources(): Resources {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) { context.resourcesInAppLanguage() }
}
