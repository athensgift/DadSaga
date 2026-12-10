package app.dadsaga

import android.app.PendingIntent
import android.content.Intent
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant

/**
 * The widget's two alarms (ADR-0114 §8, §11). Run by hand on the emulator (`./gradlew :app:connectedDebugAndroidTest`);
 * `check` compiles it.
 */
@RunWith(AndroidJUnit4::class)
class WidgetAlarmsDeviceTests {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val sut = WidgetAlarms(context)
    private val weekEnd = Instant.now().plus(Duration.ofDays(3))
    private val retryAt = Instant.now().plus(Duration.ofHours(1))

    @After
    fun tidy() = sut.cancel()

    private fun waiting(code: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            code,
            Intent(WidgetAlarms.ACTION_REFRESH_DUE).setClass(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        )

    /** How many of the widget's alarms the system has waiting. */
    private fun alarmsSet(): Int {
        val dump =
            ParcelFileDescriptor
                .AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand("dumpsys alarm"))
                .bufferedReader()
                .use { it.readText() }
        // Each waiting alarm has one "tag=" line; the history's lines start otherwise.
        return dump.lines().count { it.trim().startsWith("tag=") && WidgetAlarms.ACTION_REFRESH_DUE in it }
    }

    @Test
    fun givenAGoodLoad_whenSetTwice_thenOnlyTheWeeksAlarmWaitsOnce() {
        sut.cancel()
        sut.set(weekEnd, retryAt = null)
        sut.set(weekEnd, retryAt = null)

        assertNotNull(waiting(WidgetAlarms.WEEK))
        assertNull(waiting(WidgetAlarms.RETRY))
        assertEquals(1, alarmsSet())
    }

    @Test
    fun givenAFailedLoad_whenAnotherWidgetLoadsWell_thenTheRetryStillWaits() {
        sut.set(weekEnd, retryAt)
        sut.set(weekEnd, retryAt = null)

        assertNotNull(waiting(WidgetAlarms.RETRY))
        assertEquals(2, alarmsSet())
    }

    @Test
    fun givenBothAlarms_whenCancelled_thenNoneWaits() {
        sut.set(weekEnd, retryAt)

        sut.cancel()

        assertNull(waiting(WidgetAlarms.WEEK))
        assertNull(waiting(WidgetAlarms.RETRY))
        assertEquals(0, alarmsSet())
    }
}
