package app.dadsaga.domain

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

/**
 * The Swift tests' `SagaFixtures`: a child born on 15 January 2024 (UTC), and content with the app's five worlds at
 * their ages in `worlds.json` (ADR-0078): the second and the sixth birthday fall on the day a world ends.
 */
internal class SagaFixtures(
    birthDay: CalendarDay = day(2024, 1, 15),
    worlds: List<World> = appWorlds,
) {
    val zone: ZoneId = ZoneOffset.UTC
    val child = Child(name = "Άννα", birthDay = birthDay)
    val sibling = Child(name = "Νίκος", birthDay = birthDay)
    val catalog =
        ContentCatalog(
            worlds = worlds,
            quests = listOf(quest("q1", world = "w1")),
            bosses = (1..40).map { boss("b$it") },
            firsts = (1..30).map { first("f$it", order = it) },
        )

    /** The world a child leaves, as an occasion names it. */
    fun leaving(worldID: String): SagaOccasion.Kind = SagaOccasion.Kind.NewWorld(checkNotNull(catalog.world(worldID)))

    /** [months] and [days] after the start of the child's birth day, plus [hours]. */
    fun date(
        months: Int,
        days: Int = 0,
        hours: Long = 0,
    ): Instant =
        checkNotNull(child.day(atMonths = months))
            .addingDays(days)
            .start(zone)
            .plusSeconds(hours * 3_600)

    fun event(
        kind: ProgressEvent.Kind,
        months: Int,
        days: Int = 0,
        child: Child = this.child,
        author: UUID = testDad,
        photos: List<String> = emptyList(),
    ): ProgressEvent =
        ProgressEvent(
            authorID = author,
            kind = kind,
            childID = child.id,
            date = date(months, days),
            photoIDs = photos,
        )

    fun quest(
        months: Int,
        days: Int = 0,
        child: Child = this.child,
        author: UUID = testDad,
        photos: List<String> = emptyList(),
    ): ProgressEvent = event(ProgressEvent.Kind.Quest("q1"), months, days, child, author, photos)

    fun boss(
        number: Int,
        months: Int,
        days: Int = 0,
        photos: List<String> = emptyList(),
    ): ProgressEvent = event(ProgressEvent.Kind.Boss("b$number"), months, days, photos = photos)

    fun first(
        number: Int,
        months: Int,
        days: Int = 0,
        photos: List<String> = emptyList(),
    ): ProgressEvent = event(ProgressEvent.Kind.First("f$number"), months, days, photos = photos)

    /** The test dad's film, 80 months after the birth unless [now] says otherwise; a film there is none of fails. */
    fun storyboard(
        events: List<ProgressEvent>,
        period: SagaPeriod = SagaPeriod.Everything,
        now: Instant = date(80),
        child: Child = this.child,
    ): SagaStoryboard =
        checkNotNull(SagaStoryboard.make(events, SagaCast(testDadProfile, child), period, catalog, now, zone))

    fun interval(
        period: SagaPeriod,
        now: Instant = date(80),
        child: Child = this.child,
    ): DateInterval? = period.interval(child, catalog, now, zone)

    fun available(
        events: List<ProgressEvent>,
        now: Instant,
        child: Child = this.child,
    ): List<SagaPeriod> = SagaPeriod.available(child, events, catalog, now, zone)

    fun occasion(
        events: List<ProgressEvent>,
        months: Int,
        days: Int = 0,
        hours: Long = 0,
        answered: Set<String> = emptySet(),
    ): SagaOccasion? = SagaOccasions.latest(child, events, catalog, date(months, days, hours), zone, answered)

    companion object {
        val appWorlds =
            listOf(
                world("w0", 0, WorldSpan.BeforeBirth),
                world("w1", 1, WorldSpan.Months(0, 8)),
                world("w2", 2, WorldSpan.Months(9, 23)),
                world("w3", 3, WorldSpan.Months(24, 41)),
                world("w4", 4, WorldSpan.Months(42, 71)),
            )

        fun world(
            id: String,
            order: Int,
            span: WorldSpan,
        ): World = World(id, order, text, text, span)
    }
}

/** The ids of the entries with a scene of their own, in the film's order. */
internal val SagaStoryboard.entryIDs: List<UUID>
    get() = scenes.mapNotNull { (it.kind as? SagaScene.Kind.Entry)?.entry?.id }

/** The further photos shown alone, in the film's order. */
internal val SagaStoryboard.furtherPhotoIDs: List<String>
    get() = scenes.mapNotNull { (it.kind as? SagaScene.Kind.Photo)?.id }

/** Each chapter card's world and number, in the film's order. */
internal val SagaStoryboard.chapters: List<Pair<String, Int>>
    get() = scenes.mapNotNull { scene -> (scene.kind as? SagaScene.Kind.Chapter)?.let { it.world.id to it.number } }

internal val SagaStoryboard.credits: SagaCredits?
    get() = (scenes.last().kind as? SagaScene.Kind.Credits)?.credits
