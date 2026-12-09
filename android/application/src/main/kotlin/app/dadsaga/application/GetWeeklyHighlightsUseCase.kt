package app.dadsaga.application

import app.dadsaga.domain.CapturedMoment
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DateInterval
import app.dadsaga.domain.FamilyFacts
import app.dadsaga.domain.FamilyMoments
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.WeeklyQuest
import java.time.Instant
import java.util.UUID

/**
 * What a glance outside the app shows for one child this week: the weekly quest and the latest legendary moment
 * (ADR-0023). Not tied to the widget, so the weekly notification can suggest the same quest.
 *
 * @property childCount children in the family; a name only matters when there is more than one.
 * @property latestMoment the child's newest, whoever captured it (ADR-0065 §3.2).
 * @property momentPhoto a small copy of the moment's cover photo, only when one was asked for and exists.
 * @property validUntil the start of the next week, when the quest changes.
 */
class WeeklyHighlights(
    val child: Child,
    val childCount: Int,
    val quest: QuestSlot,
    val latestMoment: CapturedMoment?,
    val momentPhoto: ByteArray?,
    val validUntil: Instant,
) {
    sealed interface QuestSlot {
        /**
         * The quest of the week, and whether the dad himself already did it with this child this week
         * (ADR-0065 §3.3).
         */
        data class Suggested(
            val quest: Quest,
            val isDone: Boolean,
        ) : QuestSlot

        /**
         * No quest fits this age (older than every world, or not born with no world before birth): adventures for it
         * are coming.
         */
        data object ComingSoon : QuestSlot
    }

    // By value, the photo's bytes included, as Swift's `Hashable` compares `Data`.
    override fun equals(other: Any?): Boolean =
        other is WeeklyHighlights &&
            child == other.child &&
            childCount == other.childCount &&
            quest == other.quest &&
            latestMoment == other.latestMoment &&
            momentPhoto.contentEquals(other.momentPhoto) &&
            validUntil == other.validUntil

    override fun hashCode(): Int =
        listOf(child, childCount, quest, latestMoment, momentPhoto?.contentHashCode(), validUntil).hashCode()
}

interface GetWeeklyHighlightsUseCase {
    /**
     * [childID] falls back to the first child when it is `null` or no longer in the family. `null` before onboarding.
     * Pass [photoMaxPixelSize] to get a thumbnail of the moment's photo; `null` loads no photo.
     */
    suspend fun execute(
        childID: UUID?,
        date: Instant,
        photoMaxPixelSize: Int?,
    ): WeeklyHighlights?
}

/** @param calendar read on every call: the phone's zone and first weekday change while the app runs. */
class DefaultGetWeeklyHighlightsUseCase(
    private val contentRepository: ContentRepository,
    private val profileRepository: ProfileRepository,
    private val progressRepository: ProgressRepository,
    private val photoStore: PhotoStore,
    private val calendar: () -> UserCalendar,
) : GetWeeklyHighlightsUseCase {
    override suspend fun execute(
        childID: UUID?,
        date: Instant,
        photoMaxPixelSize: Int?,
    ): WeeklyHighlights? {
        val profile = profileRepository.fetchProfile()
        val child = profile?.child(childID) ?: return null
        val catalog = contentRepository.fetchCatalog()
        val events = progressRepository.fetchEvents()
        val calendar = calendar()
        val week = WeeklyQuest.week(date, calendar)
        val moment = FamilyMoments(events, catalog).moments(child.id).firstOrNull()
        val photoID = moment?.coverPhotoID
        val photo =
            if (photoMaxPixelSize != null && photoID != null) photoStore.thumbnail(photoID, photoMaxPixelSize) else null
        return WeeklyHighlights(
            child = child,
            childCount = profile.children.size,
            quest =
                questSlot(
                    child,
                    FamilyFacts.of(profile, child),
                    week,
                    catalog,
                    events.filter { it.authorID == profile.id },
                    calendar,
                ),
            latestMoment = moment,
            momentPhoto = photo,
            validUntil = week.end,
        )
    }

    @Suppress("LongParameterList") // Swift's `questSlot(for:family:week:catalog:events:)`, with the calendar read once.
    private fun questSlot(
        child: Child,
        family: FamilyFacts,
        week: DateInterval,
        catalog: ContentCatalog,
        events: List<ProgressEvent>,
        calendar: UserCalendar,
    ): WeeklyHighlights.QuestSlot {
        val quest =
            WeeklyQuest.pick(child, family, catalog, week, calendar) ?: return WeeklyHighlights.QuestSlot.ComingSoon
        return WeeklyHighlights.QuestSlot.Suggested(quest, WeeklyQuest.isDone(quest, child.id, week, events))
    }
}
