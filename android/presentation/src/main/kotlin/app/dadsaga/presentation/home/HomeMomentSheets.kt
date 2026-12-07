package app.dadsaga.presentation.home

import app.dadsaga.application.CaptureMomentRequest
import app.dadsaga.application.EntryPhoto
import app.dadsaga.application.HomeOverview
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.shared.JournalDraft
import app.dadsaga.presentation.shared.MomentEntry
import app.dadsaga.presentation.shared.MomentPageMaker
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** The first's page the sheet shows, if it shows one. */
internal val HomeSheet.momentPage: MomentStep.Details?
    get() = (card as? MomentCapture)?.step as? MomentStep.Details

/** Whether the sheet shows a new first's page, whose way back is the grid, not a close (ADR-0104 §5, §8). */
internal val HomeSheet.isNewMomentPage: Boolean
    get() = momentPage?.page?.entry is MomentEntry.New

/** What a first's Save writes (ADR-0104 §3). */
internal sealed interface MomentSave {
    /** A new first, with its note and photos in one write; [title] is celebrated. */
    data class Capture(
        val request: CaptureMomentRequest,
        val title: LocalizedText,
    ) : MomentSave

    /** A recorded first's date, note and photos. Not a data class: nothing compares it, and photos hold arrays. */
    class Update(
        val momentID: UUID,
        val date: Instant,
        val note: String,
        val photos: List<EntryPhoto>,
    ) : MomentSave
}

/**
 * A first's sheet as the dad moves through it (ADR-0104 §8), the view model's pure part: each returns the sheet after
 * the step, or `null` when the step doesn't apply.
 */
internal object HomeMomentSheets {
    /** A recorded first of the child shown, opened at its page with its own note and photos, nothing unsaved. */
    fun edited(
        overview: HomeOverview,
        momentID: UUID,
        now: Instant,
        zone: ZoneId,
    ): HomeSheet? {
        val capture = HomeMomentMaker.edit(overview, momentID, now, zone)
        val page = (capture?.step as? MomentStep.Details)?.page ?: return null
        return HomeSheet(capture, journal = JournalDraft.saved(page.openedNote, page.photoIDs))
    }

    /**
     * A first listed on the grid, its page dated now with a fresh journal. Not from a page: a second tap before the
     * page covers the grid would date it anew, and an untouched page would look changed.
     */
    fun picked(
        sheet: HomeSheet,
        firstID: String,
        overview: HomeOverview,
        now: Instant,
        zone: ZoneId,
    ): HomeSheet? {
        val capture =
            (sheet.card as? MomentCapture)
                ?.takeIf { (it.step as? MomentStep.Choice)?.firsts?.any { first -> first.id == firstID } == true }
        val child = overview.profile.children.firstOrNull { it.id == capture?.childID }
        val first = overview.catalog.first(firstID)
        return if (capture != null && child != null && first != null) {
            HomeSheet(capture.copy(step = MomentStep.Details(MomentPageMaker.newPage(first, child, now, zone))))
        } else {
            null
        }
    }

    /** The page with [day] chosen by hand, in the zone its days are shown in. */
    fun withDay(
        sheet: HomeSheet,
        day: LocalDate,
    ): HomeSheet? {
        val capture = sheet.card as? MomentCapture
        val details = sheet.momentPage
        if (capture == null || details == null) return null
        val date = details.date.withHandSet(day, details.page.zone)
        return sheet.copy(card = capture.copy(step = details.copy(date = date)))
    }

    /** What the page's Save writes: its date as the photos and the dad set it, its note and photos. */
    fun save(sheet: HomeSheet): MomentSave? {
        val capture = sheet.card as? MomentCapture
        val details = sheet.momentPage
        if (capture == null || details == null) return null
        val journal = sheet.journal
        val date = details.date.date(journal.photos)
        return when (val entry = details.page.entry) {
            is MomentEntry.New -> {
                val request = CaptureMomentRequest(entry.firstID, capture.childID, date, journal.input())
                MomentSave.Capture(request, details.page.title)
            }

            is MomentEntry.Recorded -> {
                MomentSave.Update(entry.momentID, date, journal.note, journal.photos.entryPhotos())
            }
        }
    }
}
