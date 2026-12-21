package app.dadsaga

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import app.dadsaga.application.CaptureMomentRequest
import app.dadsaga.application.JournalInput
import app.dadsaga.application.ProfileEditError
import app.dadsaga.application.ProfileEditException
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.Gender
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.UnlockRules
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/**
 * The debug build's sample family, for `ui-check-android` (ADR-0096 §11, ADR-0098 §11), saved through the use cases
 * the app calls, unless a family is stored. Then it opens the app. No screen of its own; reached by
 * `adb shell am start -n app.dadsaga/.SampleFamilyActivity`: a dad of the first hero class and Νίκος about four months
 * old. With `--es family busy`: a dad with his own look, Νίκος, Μαρία about two and a half, a child not born yet and
 * Ελένη past six; and for Νίκος his first offered quest done twice, a boss of his world got through and a first
 * captured with a note, and a quest of Μαρία's a month back, so the timeline has months and a filter; then Ελένη is
 * removed from the family, so "My family" shows a removed child and room to bring her back (ADR-0108 §8). With
 * `--es family long`: the busy family, and about 200 more quests of Μαρία's over the last year, each with a photo or
 * two drawn here, for a scroll through the timeline on the A32 (ADR-0105, Risks). With `--es family demo` (and
 * `--es lang el` for Greek): `docs/demo/`'s saga, for the Play listing's screenshots ([DemoFamily]). Its texts are
 * literals and never ship. With a store that doesn't open, the save throws and the debug process stops: a tool's
 * crash, not the app's.
 */
class SampleFamilyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as DadSagaApplication).container
        val family = intent.getStringExtra(FAMILY)
        if (family == DEMO) return saveDemo(container, greek = intent.getStringExtra(LANGUAGE) == "el")
        val long = family == LONG
        val busy = family == BUSY || long
        lifecycleScope.launch {
            val now = Instant.now()
            val today = CalendarDay.of(now, ZoneId.systemDefault())
            val nikos = Child(name = "Νίκος", birthDay = today.addingMonths(-FOUR_MONTHS))
            val children =
                if (busy) {
                    listOf(
                        nikos,
                        Child(name = "Μαρία", birthDay = today.addingMonths(-THIRTY_MONTHS), gender = Gender.GIRL),
                        Child(name = "Άννα", birthDay = null, gender = Gender.GIRL),
                        Child(
                            name = "Ελένη",
                            birthDay = today.addingMonths(-SEVENTY_FIVE_MONTHS),
                            gender = Gender.GIRL,
                        ),
                    )
                } else {
                    listOf(nikos)
                }
            val dad =
                PlayerProfile(
                    id = UUID.randomUUID(),
                    children = children,
                    heroClassID =
                        container.content
                            .fetchCatalog()
                            .heroClasses
                            .first()
                            .id,
                ).let { if (busy) it.copy(dadAppearance = BUSY_LOOK) else it }
            try {
                container.saveProfile.execute(dad, now)
                if (busy) {
                    recordAdventure(container, nikos, children[1], now)
                    container.updateFamily.execute(FamilyEdit(removedIDs = setOf(children.last().id)), now)
                }
                if (long) recordYear(container, children[1], now)
            } catch (stored: ProfileEditException) {
                if (stored.error != ProfileEditError.ProfileExists) throw stored
            }
            openApp()
        }
    }

    /** The demo saga for the Play listing's screenshots ([DemoFamily]), unless a family is stored, then the app. */
    private fun saveDemo(
        container: AppContainer,
        greek: Boolean,
    ) {
        lifecycleScope.launch {
            try {
                DemoFamily.save(container, assets, greek, Instant.now())
            } catch (stored: ProfileEditException) {
                if (stored.error != ProfileEditError.ProfileExists) throw stored
            }
            openApp()
        }
    }

    private fun openApp() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        finish()
    }

    /** Νίκος's first offered quest twice, a boss of his world, a first with a note, and a quest of Μαρία's. */
    private suspend fun recordAdventure(
        container: AppContainer,
        nikos: Child,
        maria: Child,
        now: Instant,
    ) {
        checkNotNull(container.getHomeOverview.execute(maria.id, null, now)).quests.firstOrNull()?.let { quest ->
            val day = now.minus(Duration.ofDays(MARIA_DAYS_AGO))
            container.completeQuest.execute(quest.id, maria.id, day, JournalInput("Πρώτη φορά στην παιδική χαρά."), now)
        }
        val overview = checkNotNull(container.getHomeOverview.execute(nikos.id, null, now))
        overview.quests.firstOrNull()?.let { quest ->
            repeat(2) { time ->
                val day = now.minus(Duration.ofDays(time + 1L))
                container.completeQuest.execute(quest.id, nikos.id, day, JournalInput.EMPTY, now)
            }
        }
        overview.bosses.firstOrNull()?.let { boss ->
            container.defeatBoss.execute(boss.id, nikos.id, now.minus(Duration.ofDays(2)), JournalInput.EMPTY, now)
        }
        val catalog = overview.catalog
        // A first that gives him a trait, so the stage draws it.
        val first = UnlockRules.firsts(catalog, overview.adventure.age).first { it.companionTrait != null }
        val day = now.minus(Duration.ofDays(MOMENT_DAYS_AGO))
        val journal = JournalInput("Στο μπάνιο, κοιτώντας τη μαμά.")
        container.captureMoment.execute(CaptureMomentRequest(first.id, nikos.id, day, journal), now)
    }

    /** About 200 quests of Μαρία's, one every two days back over a year, each with a photo, every third with two. */
    private suspend fun recordYear(
        container: AppContainer,
        maria: Child,
        now: Instant,
    ) {
        val quests = checkNotNull(container.getHomeOverview.execute(maria.id, null, now)).quests
        if (quests.isEmpty()) return
        repeat(YEAR_ENTRIES) { index ->
            val quest = quests[index % quests.size]
            val day = now.minus(Duration.ofHours(YEAR_HOURS_APART * (index + 1L)))
            val photos = List(if (index % 3 == 0) 2 else 1) { photo(index + it) }
            container.completeQuest.execute(quest.id, maria.id, day, JournalInput("Μέρα ${index + 1}", photos), now)
        }
    }

    /** A plain JPEG in one of a few colours, as a camera's would arrive. */
    private fun photo(seed: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(PHOTO_WIDTH, PHOTO_HEIGHT, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(PHOTO_COLORS[seed % PHOTO_COLORS.size])
        return ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            bitmap.recycle()
            out.toByteArray()
        }
    }

    private companion object {
        const val FAMILY = "family"
        const val BUSY = "busy"
        const val LONG = "long"
        const val DEMO = "demo"
        const val LANGUAGE = "lang"
        const val MARIA_DAYS_AGO = 35L
        const val YEAR_ENTRIES = 200
        const val YEAR_HOURS_APART = 43L
        const val PHOTO_WIDTH = 1200
        const val PHOTO_HEIGHT = 900
        const val JPEG_QUALITY = 85
        val PHOTO_COLORS = intArrayOf(0xFF3755CD.toInt(), 0xFFAD3709.toInt(), 0xFF875700.toInt(), 0xFF2E7D32.toInt())
        const val FOUR_MONTHS = 4
        const val THIRTY_MONTHS = 30
        const val SEVENTY_FIVE_MONTHS = 75
        const val MOMENT_DAYS_AGO = 10L

        /** Curly red hair, a short beard and round glasses: every part the dad can choose, away from the standard. */
        val BUSY_LOOK =
            DadAppearance(
                hair = DadAppearance.Hair.CURLY,
                hairColor = DadAppearance.HairColor.RED,
                beard = DadAppearance.Beard.SHORT,
                glasses = DadAppearance.Glasses.ROUND_UNDER_HEROS,
            )
    }
}
