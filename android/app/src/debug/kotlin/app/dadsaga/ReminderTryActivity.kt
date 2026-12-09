package app.dadsaga

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import app.dadsaga.domain.Weekday
import app.dadsaga.domain.WeeklyReminder
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime

/**
 * The debug build's way to the weekly reminder before its screens (3.1b, ADR-0111 §1): turns it on through the use
 * case the page will call, by default for two minutes from now, today, then closes. No screen of its own. Grant the
 * permission first, or the system shows nothing:
 * ```
 * adb shell pm grant app.dadsaga android.permission.POST_NOTIFICATIONS
 * adb shell am start -n app.dadsaga/.ReminderTryActivity                       # today, two minutes from now
 * adb shell am start -n app.dadsaga/.ReminderTryActivity --ei weekday 7 --ei hour 10 --ei minute 0
 * adb shell am start -n app.dadsaga/.ReminderTryActivity --ez off true
 * adb shell dumpsys alarm | grep -A3 app.dadsaga                               # the notes waiting
 * ```
 * Weekday 1 = Sunday. Its texts are logs and never ship.
 */
class ReminderTryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as DadSagaApplication).container
        val soon = LocalDateTime.now().plusMinutes(2)
        val reminder =
            WeeklyReminder.DEFAULT.changed(
                isEnabled = !intent.getBooleanExtra("off", false),
                weekday = intent.getIntExtra("weekday", Weekday.number(soon.dayOfWeek)),
                hour = intent.getIntExtra("hour", soon.hour),
                minute = intent.getIntExtra("minute", soon.minute),
            )
        lifecycleScope.launch {
            val status = container.updateWeeklyReminder.execute(reminder, Instant.now())
            Log.i("DadSaga", "Weekly reminder: $reminder, ${status.authorization}")
            finish()
        }
    }
}
