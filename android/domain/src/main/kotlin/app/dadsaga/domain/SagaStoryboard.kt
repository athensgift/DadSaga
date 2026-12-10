package app.dadsaga.domain

import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

/**
 * What the parent making the film did in its period, for its credits: their own entries only, never totals for the two
 * parents (ADR-0065 §3.5), nor of XP or levels (ADR-0006).
 */
data class SagaCredits(
    val questsDone: Int,
    val bossesBeaten: Int,
)

/**
 * Who a saga film is about: the hero of the parent making it and one of the family's children. The scenes are the
 * family's; the credits are the hero's (ADR-0065 §3.5).
 */
data class SagaCast(
    val hero: PlayerProfile,
    val child: Child,
)

/** One scene of a saga film and how long it lasts. */
data class SagaScene(
    val kind: Kind,
    val seconds: Double,
) {
    sealed interface Kind {
        data object Opening : Kind

        /**
         * The child's world changed, by age. Numbered from 1 within the film; only in a film that spans two or more
         * worlds.
         */
        data class Chapter(
            val world: World,
            val number: Int,
        ) : Kind

        /** A first, a boss, or a quest with a photo: drawn over the entry's cover, if it has one. */
        data class Entry(
            val entry: TimelineEntry,
        ) : Kind

        /**
         * One of the entry's further photos, alone and without words, right after the entry's own scene (ADR-0042 §6).
         */
        data class Photo(
            val entry: TimelineEntry,
            val id: String,
        ) : Kind

        data class Credits(
            val credits: SagaCredits,
        ) : Kind
    }
}

/**
 * The scenes of a saga film, oldest first (ADR-0036). Pure and deterministic.
 *
 * Built from the family's entries, whoever recorded them, with a first once per child, the earlier capture (ADR-0065
 * §3.2, §3.3); the credits count only the entries of the parent making it. Quests without a photo are left out; every
 * first is kept. An entry's scene is followed by up to [SagaPacing.MORE_PHOTOS_PER_ENTRY] of its further photos, in the
 * dad's order. A film over [SagaPacing.MAX_SECONDS] loses, each evenly and keeping the first and the last, further
 * photos, then quests, then bosses without a photo, then bosses with one. Only then do firsts get shorter, down to
 * [SagaPacing.FIRST_FLOOR]; firsts alone can take a film past its length.
 */
@ConsistentCopyVisibility
data class SagaStoryboard internal constructor(
    val period: SagaPeriod,
    /**
     * The moment the film tells the saga as of: the end of its period, or now if the period is still going. The opening
     * draws the hero and the child as they were then.
     */
    val asOf: Instant,
    /**
     * The child's age at the last moment of the period, or now: how the film draws them. Before the birth for a film of
     * a child not born yet, or of the world before birth (ADR-0053 §2).
     */
    val childAge: ChildAge,
    /**
     * The days the film covers, for the opening's dates (ADR-0041 §2): from the start of its period to its last moment,
     * or to now while it is still going. The whole saga starts on the child's birth day, or on the first entry's day if
     * one is earlier; for a child not born yet, on the first entry's day.
     */
    val span: DateInterval,
    val scenes: List<SagaScene>,
) {
    val seconds: Double get() = scenes.totalSeconds

    companion object {
        /** `null` when the period has no interval for this child (see [SagaPeriod.interval]). */
        @Suppress("LongParameterList") // The Swift core's `make(events:cast:period:catalog:now:timeZone:)`.
        fun make(
            events: List<ProgressEvent>,
            cast: SagaCast,
            period: SagaPeriod,
            catalog: ContentCatalog,
            now: Instant,
            zone: ZoneId,
        ): SagaStoryboard? {
            val child = cast.child
            val interval = period.interval(child, catalog, now, zone) ?: return null
            val entries =
                Timeline.familyEntries(events, catalog).filter { it.childID == child.id && interval.holds(it.date) }
            val asOf = minOf(interval.end, now)
            val lastMoment = if (asOf == interval.end) asOf.minusSeconds(1) else asOf
            val firstDay = entries.minOfOrNull { it.date }?.let { CalendarDay.of(it, zone).start(zone) }
            val birth = child.birthDay?.start(zone) ?: firstDay ?: lastMoment
            val start = minOf(maxOf(interval.start, birth), firstDay ?: DateInterval.DISTANT_FUTURE)
            return SagaStoryboard(
                period = period,
                asOf = asOf,
                childAge = child.age(CalendarDay.of(lastMoment, zone)),
                span = DateInterval(start, maxOf(start, lastMoment)),
                scenes = cutter(entries, cast, catalog, zone).cut(),
            )
        }

        private fun cutter(
            entries: List<TimelineEntry>,
            cast: SagaCast,
            catalog: ContentCatalog,
            zone: ZoneId,
        ): Cutter {
            val own = entries.filter { it.authorID == cast.hero.id }
            val shown = entries.filter { it.kind !is TimelineEntry.Kind.Quest || it.photoIDs.isNotEmpty() }
            return Cutter(
                shown = shown,
                // An entry dated before the birth day is before birth: it belongs to the world before birth.
                worlds =
                    shown.associate { entry ->
                        entry.id to UnlockRules.currentWorld(catalog, cast.child.age(CalendarDay.of(entry.date, zone)))
                    },
                credits =
                    SagaCredits(
                        questsDone = own.count { it.kind is TimelineEntry.Kind.Quest },
                        bossesBeaten = own.count { it.kind is TimelineEntry.Kind.Boss },
                    ),
            )
        }
    }
}

/** Added in the film's order, as the Swift core adds them: another order can end in other bits. */
private val List<SagaScene>.totalSeconds: Double get() = fold(0.0) { total, scene -> total + scene.seconds }

/** Fits a film's entries into its length. */
private class Cutter(
    private val shown: List<TimelineEntry>,
    /** The child's world at each entry, by age. */
    private val worlds: Map<UUID, World?>,
    private val credits: SagaCredits,
) {
    /** One scene the cutter may leave out: an entry's own scene, or one of its further photos. */
    private data class Shot(
        val entryID: UUID,
        /** `null` for the entry's own scene. */
        val photoID: String?,
    )

    fun cut(): List<SagaScene> {
        val tiers =
            listOf(
                shown.flatMap { entry -> morePhotos(entry).map { Shot(entry.id, it) } },
                shots { it.kind is TimelineEntry.Kind.Quest },
                shots { it.kind is TimelineEntry.Kind.Boss && it.photoIDs.isEmpty() },
                shots { it.kind is TimelineEntry.Kind.Boss && it.photoIDs.isNotEmpty() },
            )
        val dropped = HashSet<Shot>()
        for (tier in tiers) {
            val scenes = { keep: Int -> compose(dropped + dropped(tier, keep)) }
            val keep = largest(tier.size) { scenes(it).totalSeconds <= SagaPacing.MAX_SECONDS }
            if (keep != null) return scenes(keep)
            dropped += tier
        }
        return shortenFirsts(compose(dropped))
    }

    private fun shots(include: (TimelineEntry) -> Boolean): List<Shot> = shown.filter(include).map { Shot(it.id, null) }

    /** The further photos that may follow the entry's scene. */
    private fun morePhotos(entry: TimelineEntry): List<String> =
        entry.photoIDs.drop(1).take(SagaPacing.MORE_PHOTOS_PER_ENTRY)

    /**
     * The opening, the entries with a chapter card at each change of world and their further photos, and the credits.
     * An entry left out takes its further photos with it.
     */
    private fun compose(dropped: Set<Shot>): List<SagaScene> {
        val kept = shown.filter { Shot(it.id, null) !in dropped }
        val hasChapters = kept.mapNotNullTo(HashSet()) { worlds[it.id]?.id }.size > 1
        val scenes = mutableListOf(SagaScene(SagaScene.Kind.Opening, SagaPacing.OPENING))
        var worldID: String? = null
        var chapter = 0
        for (entry in kept) {
            val world = worlds[entry.id]
            if (hasChapters && world != null && world.id != worldID) {
                worldID = world.id
                chapter += 1
                scenes += SagaScene(SagaScene.Kind.Chapter(world, chapter), SagaPacing.CHAPTER)
            }
            scenes += SagaScene(SagaScene.Kind.Entry(entry), seconds(entry))
            morePhotos(entry)
                .filter { Shot(entry.id, it) !in dropped }
                .mapTo(scenes) { SagaScene(SagaScene.Kind.Photo(entry, it), SagaPacing.PHOTO) }
        }
        scenes += SagaScene(SagaScene.Kind.Credits(credits), SagaPacing.CREDITS)
        return scenes
    }

    private fun seconds(entry: TimelineEntry): Double =
        when (entry.kind) {
            is TimelineEntry.Kind.Quest -> {
                SagaPacing.PHOTO
            }

            is TimelineEntry.Kind.Boss -> {
                SagaPacing.BOSS
            }

            is TimelineEntry.Kind.First -> {
                if (entry.photoIDs.isEmpty()) SagaPacing.FIRST_WITHOUT_PHOTO else SagaPacing.FIRST_WITH_PHOTO
            }
        }

    /**
     * Shares the time left between the firsts: none gets more than its own length, the shortest keep theirs, and the
     * rest get an equal cap, never below [SagaPacing.FIRST_FLOOR].
     */
    private fun shortenFirsts(scenes: List<SagaScene>): List<SagaScene> {
        val (firsts, others) = scenes.partition(::isFirst)
        var left = SagaPacing.MAX_SECONDS - others.totalSeconds
        var count = firsts.size
        var cap = Double.POSITIVE_INFINITY
        for (seconds in firsts.map { it.seconds }.sorted()) {
            val share = left / count
            if (seconds > share) {
                cap = share
                break
            }
            left -= seconds
            count -= 1
        }
        return scenes.map { scene ->
            if (isFirst(scene)) {
                scene.copy(seconds = max(SagaPacing.FIRST_FLOOR, min(scene.seconds, cap)))
            } else {
                scene
            }
        }
    }

    private fun isFirst(scene: SagaScene): Boolean =
        (scene.kind as? SagaScene.Kind.Entry)?.entry?.kind is TimelineEntry.Kind.First

    /** The largest number to keep in `0..count` that fits, by bisection; `null` when even none fits. */
    private fun largest(
        count: Int,
        fits: (Int) -> Boolean,
    ): Int? =
        when {
            fits(count) -> count
            fits(0) -> largestBelow(count, fits)
            else -> null
        }

    /** Keeping none fits, and [count] is too many. */
    private fun largestBelow(
        count: Int,
        fits: (Int) -> Boolean,
    ): Int {
        var fitting = 0
        var tooMany = count
        while (tooMany - fitting > 1) {
            val middle = (fitting + tooMany) / 2
            if (fits(middle)) fitting = middle else tooMany = middle
        }
        return fitting
    }

    /** The shots left out when keeping [keep] of [items], spread evenly, the first and the last kept. */
    private fun dropped(
        items: List<Shot>,
        keep: Int,
    ): Set<Shot> {
        if (keep >= items.size) return emptySet()
        val kept =
            when (keep) {
                0 -> emptyList()
                1 -> listOf(0)
                else -> List(keep) { (it.toDouble() * (items.size - 1) / (keep - 1)).roundedAwayFromZero() }
            }
        return items.toHashSet().apply { kept.forEach { remove(items[it]) } }
    }
}
