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

/** The Swift tests' `Fixtures.catalog`. */
internal val fixtureCatalog =
    ContentCatalog(
        worlds =
            listOf(
                World("w2", order = 2, title = text, tagline = text, span = WorldSpan.Months(9, 23)),
                World("w1", order = 1, title = text, tagline = text, span = WorldSpan.Months(0, 8)),
            ),
        quests =
            listOf(
                quest("q1", world = "w1").copy(xp = 20),
                quest("q2", world = "w1", minAge = 4).copy(skill = Skill.PLAY, xp = 20),
                quest("q3", world = "w2", minAge = 9).copy(skill = Skill.PATIENCE, xp = 30),
                quest("q4", world = "w2", minAge = 15).copy(skill = Skill.PLAY, xp = 30),
            ),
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

/** The Swift tests' `PlayerProfile.testDad`: the player whose progress a test reads. */
internal val testDadProfile = profile(emptyList())

/** The Swift tests' `DadProgress(events:catalog:)`: the test dad's own entries in [events]. */
internal fun progress(
    events: List<ProgressEvent>,
    catalog: ContentCatalog = fixtureCatalog,
): DadProgress = DadProgress.of(testDadProfile, events, catalog)

/** The Swift `TitleTests.catalog`: the owner's thresholds, with one quest of 20 care XP and two bosses of 100. */
internal val titleCatalog: ContentCatalog =
    ContentCatalog(
        worlds = listOf(World("w1", order = 1, title = text, tagline = text, span = WorldSpan.Months(0, 24))),
        quests = listOf(quest("q", world = "w1").copy(xp = 20)),
        bosses = listOf(boss("b").copy(guide = emptyList()), boss("b2").copy(guide = emptyList())),
        firsts = emptyList(),
        gear =
            listOf(
                GearItem("g-burp-cloth", Skill.CARE, "burpCloth", text),
                GearItem("g-burp-cloth-gold", Skill.CARE, "burpClothGold", text),
                GearItem("g-mug", Skill.PATIENCE, "mug", text),
                GearItem("g-thermos", Skill.PATIENCE, "thermos", text),
                GearItem("g-duck", Skill.PLAY, "duck", text),
                GearItem("g-blocks", Skill.PLAY, "blocks", text),
                GearItem("g-diaper-bag", Skill.RESILIENCE, "diaperBag", text),
                GearItem("g-mega-bag", Skill.RESILIENCE, "megaBag", text),
            ),
        titles =
            listOf(
                Triple(0, 0, emptyList()),
                Triple(1, 20, listOf("g-mug")),
                Triple(2, 60, listOf("g-burp-cloth")),
                Triple(4, 140, listOf("g-duck")),
                Triple(7, 260, listOf("g-diaper-bag")),
                Triple(11, 420, listOf("g-blocks")),
                Triple(16, 620, listOf("g-thermos")),
                Triple(22, 860, listOf("g-mega-bag")),
                Triple(29, 1140, listOf("g-burp-cloth-gold")),
                Triple(37, 1460, emptyList<String>()),
            ).mapIndexed { order, (cards, xp, gear) ->
                DadTitle("t$order", order, minCards = cards, minXP = xp, gearIDs = gear, name = text)
            },
    )

/** The child the Swift `TitleTests` record with. */
internal val titleChild: java.util.UUID = java.util.UUID.randomUUID()

/** The Swift `TitleTests.progress(quests:bosses:)`: the test dad's quests of 20 XP and the bosses named. */
internal fun titleProgress(
    quests: Int = 0,
    bosses: List<String> = emptyList(),
): DadProgress {
    val events =
        List(quests) { event(ProgressEvent.Kind.Quest("q"), titleChild) } +
            bosses.map { event(ProgressEvent.Kind.Boss(it), titleChild) }
    return progress(events, titleCatalog)
}
