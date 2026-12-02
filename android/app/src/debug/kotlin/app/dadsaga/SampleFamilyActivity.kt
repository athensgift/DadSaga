package app.dadsaga

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import app.dadsaga.application.ProfileEditError
import app.dadsaga.application.ProfileEditException
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * The debug build's sample family, for `ui-check-android` until onboarding (ADR-0096 §11): a dad of the first hero
 * class and one child about four months old, saved through the use case onboarding will call, unless a family is
 * stored. Then it opens the app. No screen of its own; reached by
 * `adb shell am start -n app.dadsaga/.SampleFamilyActivity`. Its texts are literals and never ship. With a store
 * that doesn't open, the save throws and the debug process stops: a tool's crash, not the app's.
 */
class SampleFamilyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as DadSagaApplication).container
        lifecycleScope.launch {
            val now = Instant.now()
            val child =
                Child(name = "Νίκος", birthDay = CalendarDay.of(now, ZoneId.systemDefault()).addingMonths(-FOUR_MONTHS))
            val dad =
                PlayerProfile(
                    id = UUID.randomUUID(),
                    children = listOf(child),
                    heroClassID =
                        container.content
                            .fetchCatalog()
                            .heroClasses
                            .first()
                            .id,
                )
            try {
                container.saveProfile.execute(dad, now)
            } catch (stored: ProfileEditException) {
                if (stored.error != ProfileEditError.ProfileExists) throw stored
            }
            startActivity(
                Intent(this@SampleFamilyActivity, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            )
            finish()
        }
    }

    private companion object {
        const val FOUR_MONTHS = 4
    }
}
