package app.dadsaga

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import app.dadsaga.presentation.root.AppLook
import app.dadsaga.presentation.widgetsettings.WidgetSettingsRoute
import app.dadsaga.presentation.widgetsettings.WidgetSettingsViewModel
import kotlinx.coroutines.launch

/**
 * One widget's page, which the launcher opens from the widget's own menu (ADR-0114 §6). Its own task, never the app's.
 * An intent that names no widget of ours is answered "cancelled": Glance takes any number for a widget's id, and a save
 * for an unknown one would leave a file nothing deletes.
 */
class WidgetSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        val container = (application as DadSagaApplication).container
        val widgetID = intent.widgetID()?.takeIf { it in container.placedWidgets() }
        if (widgetID == null) {
            finish()
            return
        }
        lifecycleScope.launch {
            val factory = container.widgetSettingsViewModelFactory(widgetID)
            val preferences = container.preferencesChoice()
            val viewModel =
                ViewModelProvider.create(this@WidgetSettingsActivity, factory)[WidgetSettingsViewModel::class]
            setContent {
                AppLook(preferences) {
                    WidgetSettingsRoute(
                        viewModel,
                        onBack = ::finish,
                        onSaved = {
                            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetID))
                            finish()
                        },
                    )
                }
            }
        }
    }

    /** `null` for an extra whose mere reading throws, too (ADR-0113 §3). */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun Intent.widgetID(): Int? =
        try {
            getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        } catch (unreadable: RuntimeException) {
            null
        }
}
