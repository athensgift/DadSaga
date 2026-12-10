package app.dadsaga

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import app.dadsaga.widget.HomeGlanceWidget

/** The home-screen widget's receiver (ADR-0114 §5): Glance draws, updates and forgets each widget through it. */
class HomeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = homeWidget()

    /** The last widget was removed: nothing is left to draw again. */
    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        context.container.widgetAlarms.cancel()
    }
}

/** The widget over the process's container, which is built only when one is drawn. */
internal fun homeWidget() = HomeGlanceWidget { context -> context.container.widgetDependencies }

private val Context.container: AppContainer get() = (applicationContext as DadSagaApplication).container
