package app.dadsaga

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity

/**
 * The launcher's own "add this widget" dialog, so `ui-check-android` can place one without dragging from the picker
 * (ADR-0114 §11). No screen of its own; reached by `adb shell am start -n app.dadsaga/.PinWidgetActivity`.
 */
class PinWidgetActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        AppWidgetManager
            .getInstance(this)
            .requestPinAppWidget(ComponentName(this, HomeWidgetReceiver::class.java), Bundle(), null)
        finish()
    }
}
