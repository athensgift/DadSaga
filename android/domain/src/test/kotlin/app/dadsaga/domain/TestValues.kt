package app.dadsaga.domain

/** A day the test knows exists. */
internal fun day(
    year: Int,
    month: Int,
    day: Int,
): CalendarDay = checkNotNull(CalendarDay.of(year, month, day)) { "$year-$month-$day is no day" }

/** A family every card is for. */
internal val everyone = FamilyFacts(hasPartner = true, hasOlderSibling = true, hasYoungerSibling = true)

internal val text = LocalizedText(el = "x", en = "x")

internal fun quest(
    id: String,
    world: String,
    minAge: Int = 0,
    evergreen: Boolean = false,
    onlyFor: Set<Audience> = emptySet(),
    retired: Boolean = false,
): Quest =
    Quest(
        id = id,
        worldID = world,
        title = text,
        description = text,
        skill = Skill.CARE,
        xp = 25,
        minAgeMonths = minAge,
        isEvergreen = evergreen,
        onlyFor = onlyFor,
        isRetired = retired,
    )

internal fun boss(
    id: String,
    world: String = "w1",
    minAge: Int = 0,
    onlyFor: Set<Audience> = emptySet(),
    evergreen: Boolean = false,
): BossFight =
    BossFight(
        id = id,
        worldID = world,
        title = text,
        intro = text,
        guide = listOf(text),
        badge = text,
        skill = Skill.CARE,
        xp = 100,
        minAgeMonths = minAge,
        onlyFor = onlyFor,
        isEvergreen = evergreen,
    )

internal fun first(
    id: String,
    order: Int,
    beforeBirth: Boolean = false,
    retired: Boolean = false,
): FirstMoment =
    FirstMoment(
        id = id,
        order = order,
        emoji = "✨",
        title = text,
        xp = 30,
        companionTrait = null,
        isBeforeBirth = beforeBirth,
        isRetired = retired,
    )

/** A profile with a fixed id, as the Swift tests' test dad. */
internal fun profile(
    children: List<Child>,
    hasPartner: Boolean = true,
): PlayerProfile = PlayerProfile(id = testDad, children = children, heroClassID = "h", hasPartner = hasPartner)

/**
 * The Swift tests' `.testDad` and `.partner`, the same ids: their string order and Java's signed order disagree, so a
 * tie on the author would show the trap.
 */
internal val testDad: java.util.UUID = java.util.UUID.fromString("D0D0D0D0-0000-4000-8000-000000000001")
internal val partner: java.util.UUID = java.util.UUID.fromString("0A0A0A0A-0000-4000-8000-000000000002")

/** The Swift tests' `Fixtures.catalog`, as much of it as the rules ported so far read. */
internal val fixtureCatalog =
    ContentCatalog(
        worlds =
            listOf(
                World("w2", order = 2, title = text, tagline = text, span = WorldSpan.Months(9, 24)),
                World("w1", order = 1, title = text, tagline = text, span = WorldSpan.Months(0, 8)),
            ),
        quests = listOf(quest("q1", world = "w1").copy(xp = 20)),
        bosses = listOf(boss("b1")),
        firsts = listOf(first("f1", order = 1)),
    )

/** An event the test dad recorded, [seconds] after 1970. */
internal fun event(
    kind: ProgressEvent.Kind,
    child: java.util.UUID,
    seconds: Long = 0,
    author: java.util.UUID = testDad,
    note: String? = null,
    photos: List<String> = emptyList(),
): ProgressEvent =
    ProgressEvent(
        authorID = author,
        kind = kind,
        childID = child,
        date = java.time.Instant.ofEpochSecond(seconds),
        note = note,
        photoIDs = photos,
    )
