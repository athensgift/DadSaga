package app.dadsaga.presentation.reminder

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * The system's "Allow DadSaga to send you notifications?" (ADR-0111 §7), only after the dad turned the reminder on:
 * while [asks] is raised it is shown once, [onAsked] first, so a recreated screen doesn't show it again. Its answer,
 * a dismissal included, is [onAnswered]: what the system allows is read again there, never from the answer.
 */
@Composable
fun NotificationPermissionRequest(
    asks: Boolean,
    onAsked: () -> Unit,
    onAnswered: () -> Unit,
) {
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onAnswered() }
    LaunchedEffect(asks) {
        if (asks) {
            onAsked()
            request.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
