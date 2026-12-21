package app.dadsaga.presentation.timeline

import app.dadsaga.domain.CapturedMoment
import app.dadsaga.domain.Child
import app.dadsaga.domain.TimelineEntry
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.CardSymbol
import app.dadsaga.presentation.shared.EntryDateWindow
import app.dadsaga.presentation.shared.EntryDeletionPrompt
import app.dadsaga.presentation.shared.JournalDraft
import app.dadsaga.presentation.shared.MomentPageMaker
import app.dadsaga.presentation.shared.SagaTexts
import app.dadsaga.presentation.shared.bilingual
import app.dadsaga.presentation.shared.photoCountText
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

/** The timeline's rows, questions and editors from what it read (ADR-0105 §3), iOS's `makeContent` and `edit`. Pure. */
object TimelineMaker {
    private const val SEPARATOR = " · "

    /**
     * The entries shown under [filter], by month in [zone]. Entries come newest first, so consecutive entries of one
     * month form one section. A child's name leads a row only with several children and the filter on "All".
     */
    fun content(
        entries: List<TimelineEntry>,
        children: List<Child>,
        filter: UUID?,
        zone: ZoneId,
    ): TimelineContent {
        val hasSiblings = children.size > 1
        val shown = entries.filter { filter == null || it.childID == filter }
        val names = if (hasSiblings && filter == null) children.associate { it.id to it.name } else emptyMap()
        val sections = mutableListOf<TimelineSection>()
        for (entry in shown) {
            val month = YearMonth.from(entry.date.atZone(zone))
            val key = month.toString() // "2026-11", whatever digits the phone writes in
            val item = item(entry, names[entry.childID], zone)
            val last = sections.lastOrNull()
            if (last?.id == key) {
                sections[sections.lastIndex] = last.copy(items = last.items + item)
            } else {
                sections += TimelineSection(key, LocalizedText.MonthYear(month), listOf(item))
            }
        }
        val filters =
            if (hasSiblings) {
                listOf(TimelineFilter(null, Strings.all)) +
                    children.map { TimelineFilter(it.id, LocalizedText.Verbatim(it.name)) }
            } else {
                emptyList()
            }
        return TimelineContent(
            filters,
            filter,
            sections,
            filmTitle = if (sections.isEmpty()) null else Strings.makeAFilm,
        )
    }

    private fun item(
        entry: TimelineEntry,
        child: String?,
        zone: ZoneId,
    ): TimelineItem {
        val note = entry.note?.let(LocalizedText::Verbatim)
        val row =
            when (val recorded = entry.kind) {
                is TimelineEntry.Kind.Quest -> {
                    Row(
                        TimelineItem.Kind.QUEST,
                        recorded.quest.title.bilingual(),
                        SagaTexts.symbol(recorded.quest.skill),
                        listOfNotNull(note),
                    )
                }

                is TimelineEntry.Kind.Boss -> {
                    Row(
                        TimelineItem.Kind.BOSS,
                        recorded.boss.title.bilingual(),
                        CardSymbol.BOSS,
                        listOfNotNull(recorded.boss.badge.bilingual(), note),
                    )
                }

                is TimelineEntry.Kind.First -> {
                    Row(
                        TimelineItem.Kind.MOMENT,
                        MomentPageMaker.title(recorded.first),
                        CardSymbol.STAR,
                        listOfNotNull(note),
                    )
                }
            }
        val day = LocalizedText.DayMonth(entry.date.atZone(zone).toLocalDate())
        val subtitle = listOfNotNull(child?.let(LocalizedText::Verbatim), day) + row.detail
        return TimelineItem(
            id = entry.id,
            kind = row.kind,
            title = row.title,
            subtitle = LocalizedText.Joined(subtitle, SEPARATOR),
            symbol = row.symbol,
            photoIDs = entry.photoIDs,
            photoCount = photoCountText(entry.photoIDs.size),
        )
    }

    private data class Row(
        val kind: TimelineItem.Kind,
        val title: LocalizedText,
        val symbol: CardSymbol,
        val detail: List<LocalizedText>,
    )

    /** "Delete from the timeline?" for [entry]: what goes with it, and for a boss that its badge goes. */
    fun deletion(entry: TimelineEntry): PendingDeletion =
        PendingDeletion(
            entry.id,
            EntryDeletionPrompt.of(
                hasPhotos = entry.photoIDs.isNotEmpty(),
                hasNote = entry.note != null,
                isBoss = entry.kind is TimelineEntry.Kind.Boss,
            ),
        )

    /**
     * [entry] open to edit, nothing unsaved: a quest's or a boss's date, note and photos, or a first's own page, the
     * one
     * home opens (ADR-0104 §2). `null` for a first whose child is no longer in the profile, as iOS's guard.
     *
     * @param beforeBirthWorldIDs the worlds whose cards can be dated any day (ADR-0147).
     */
    fun editor(
        entry: TimelineEntry,
        children: List<Child>,
        beforeBirthWorldIDs: Set<String>,
        now: Instant,
        zone: ZoneId,
    ): TimelineEditor? {
        val page =
            when (val recorded = entry.kind) {
                is TimelineEntry.Kind.Quest -> {
                    journalPage(
                        entry,
                        recorded.quest.title.bilingual(),
                        recorded.quest.worldID,
                        children,
                        beforeBirthWorldIDs,
                        now,
                        zone,
                    )
                }

                is TimelineEntry.Kind.Boss -> {
                    journalPage(
                        entry,
                        recorded.boss.title.bilingual(),
                        recorded.boss.worldID,
                        children,
                        beforeBirthWorldIDs,
                        now,
                        zone,
                    )
                }

                is TimelineEntry.Kind.First -> {
                    val child = children.firstOrNull { it.id == entry.childID } ?: return null
                    val moment =
                        CapturedMoment(entry.id, entry.authorID, recorded.first, entry.date, entry.note, entry.photoIDs)
                    EditorPage.Moment(MomentPageMaker.recorded(moment, child, now, zone))
                }
            }
        return TimelineEditor(page, JournalDraft.saved(entry.note.orEmpty(), entry.photoIDs))
    }

    /** A quest's or a boss's page: it can be dated on the days it could be recorded, its own among them. */
    @Suppress("LongParameterList") // iOS's `journalEditor(for:title:worldID:)` reads the rest from the view model.
    private fun journalPage(
        entry: TimelineEntry,
        title: LocalizedText,
        worldID: String,
        children: List<Child>,
        beforeBirthWorldIDs: Set<String>,
        now: Instant,
        zone: ZoneId,
    ): EditorPage.Journal {
        val child = children.firstOrNull { it.id == entry.childID }
        val window = EntryDateWindow.of(worldID in beforeBirthWorldIDs, child, now, zone, current = entry.date)
        return EditorPage.Journal(entry.id, title, entry.date, entry.date.atZone(zone).toLocalDate(), window)
    }
}
