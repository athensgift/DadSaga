package app.dadsaga.data

import app.dadsaga.application.Soundtrack
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.ContentItem
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.DadAppearanceOption
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkillCurve
import app.dadsaga.domain.WorldSpan

/**
 * Catches content mistakes at load time instead of as silent bugs at runtime. The checks and their order are the
 * Swift core's `ContentValidator`: the first one that fails names the error. Each check answers with its first error
 * or `null`, and [validate] throws once.
 */
internal object ContentValidator {
    /** The most steps a card's tip may have (ADR-0073). */
    const val MAX_TIP_STEPS = 6

    private val checks: List<(ContentCatalog) -> ContentDataError?> =
        listOf(
            ::duplicateID,
            ::unknownWorld,
            ::tipsAndGuides,
            ::xp,
            ::worldAges,
            ::beforeBirth,
            ::weekly,
            { appearance(it.appearanceOptions) },
            ::titles,
            { skillCurves(it.skillCurves) },
            // The Swift core added these three last (ADR-0084 §3), so content refused before them keeps its error.
            ::worldContent,
            ::itemAges,
            ::text,
        )

    fun validate(catalog: ContentCatalog) {
        checks.firstNotNullOfOrNull { it(catalog) }?.let { throw it }
    }

    /**
     * The film's music, as the Swift core's `validate(_ soundtracks:)`: track by track, an id twice, then a title, a
     * mood (in either language) or an artist that is blank.
     */
    fun validate(soundtracks: List<Soundtrack>) {
        val seen = mutableSetOf<String>()
        for (track in soundtracks) {
            if (!seen.add(track.id)) throw ContentDataError.DuplicateID(track.id)
            val texts = listOf(track.title.el, track.title.en, track.mood.el, track.mood.en, track.artist)
            if (texts.any { it.isBlank() }) throw ContentDataError.EmptyText(track.id)
        }
    }

    /** A former id is reserved like a current one (ADR-0048 §5): it may not name anything else, nor be listed twice. */
    private fun duplicateID(catalog: ContentCatalog): ContentDataError? {
        val items: List<ContentItem> =
            catalog.worlds + catalog.quests + catalog.bosses + catalog.firsts + catalog.heroClasses + catalog.gear +
                catalog.titles
        val seen = mutableSetOf<String>()
        return items
            .flatMap { listOf(it.id) + it.formerIDs }
            .firstOrNull { !seen.add(it) }
            ?.let { ContentDataError.DuplicateID(it) }
    }

    /** Quests, then bosses. A world is named by its current id only. */
    private fun unknownWorld(catalog: ContentCatalog): ContentDataError? {
        val worldIDs = catalog.worlds.map { it.id }.toSet()
        val cards = catalog.quests.map { it.id to it.worldID } + catalog.bosses.map { it.id to it.worldID }
        return cards
            .firstOrNull { (_, worldID) -> worldID !in worldIDs }
            ?.let { (id, worldID) -> ContentDataError.UnknownWorld(itemID = id, worldID = worldID) }
    }

    private fun tipsAndGuides(catalog: ContentCatalog): ContentDataError? {
        val emptyTip = catalog.quests.firstOrNull { it.tip?.steps?.isEmpty() == true }
        val longTip = catalog.quests.firstOrNull { (it.tip?.steps?.size ?: 0) > MAX_TIP_STEPS }
        val emptyGuide = catalog.bosses.firstOrNull { it.guide.isEmpty() }
        return emptyTip?.let { ContentDataError.EmptyTip(it.id) }
            ?: longTip?.let { ContentDataError.LongTip(it.id) }
            ?: emptyGuide?.let { ContentDataError.EmptyGuide(it.id) }
    }

    private fun xp(catalog: ContentCatalog): ContentDataError? {
        val rewards =
            catalog.quests.map { it.id to it.xp } + catalog.bosses.map { it.id to it.xp } +
                catalog.firsts.map { it.id to it.xp }
        return rewards.firstOrNull { (_, xp) -> xp <= 0 }?.let { (id, _) -> ContentDataError.InvalidXP(id) }
    }

    /**
     * After the birth each world takes up where the one before it ends: from 0 months, by order, with no gap, no
     * overlap and no world that ends before it starts. Only the last one may be open-ended.
     */
    private fun worldAges(catalog: ContentCatalog): ContentDataError? {
        var expected: Int? = 0
        val outOfRow =
            catalog.worlds.sortedBy { it.order }.firstOrNull { world ->
                val span = world.span as? WorldSpan.Months ?: return@firstOrNull false
                val max = span.max
                val inARow = span.min == expected && (max == null || max >= span.min)
                expected = max?.let { it + 1 }
                !inARow
            }
        return outOfRow?.let { ContentDataError.WorldAgesNotInARow(it.id) }
    }

    /**
     * At most one world is before birth, and it comes first by order; every card in it is for 0 months, so it is
     * reached before the birth and after it (ADR-0053 §2, §7).
     */
    private fun beforeBirth(catalog: ContentCatalog): ContentDataError? {
        val beforeBirth = catalog.worlds.filter { it.isBeforeBirth }
        val world = beforeBirth.firstOrNull()
        val misplaced =
            beforeBirth.getOrNull(1)
                ?: world?.takeIf { catalog.worlds.any { other -> !other.isBeforeBirth && other.order <= it.order } }
        val aged =
            catalog.quests.filter { it.worldID == world?.id && it.minAgeMonths > 0 }.map { it.id } +
                catalog.bosses.filter { it.worldID == world?.id && it.minAgeMonths > 0 }.map { it.id }
        return misplaced?.let { ContentDataError.MisplacedBeforeBirthWorld(it.id) }
            ?: aged.firstOrNull()?.let { ContentDataError.AgedBeforeBirth(it) }
    }

    /**
     * A world's own quests are never all left out of the weekly pick: `"weekly": false` is for a few cards. The check
     * is per world, not per dad: it doesn't weigh `onlyFor` or ages (ADR-0082 §3).
     */
    private fun weekly(catalog: ContentCatalog): ContentDataError? =
        catalog.worlds
            .firstOrNull { world ->
                val own = catalog.quests.filter { it.worldID == world.id && !it.isRetired }
                own.isNotEmpty() && own.none { it.isWeekly }
            }?.let { ContentDataError.NoWeeklyQuest(it.id) }

    /**
     * Each part names every option the app can draw, once, and nothing else (ADR-0044 §3). Ids are unique within
     * their part only, so they stay out of the catalog-wide check of ids.
     */
    private fun appearance(options: List<DadAppearanceOption>): ContentDataError? =
        DadAppearance.Part.entries.firstNotNullOfOrNull { part ->
            val known = DadAppearance.optionIDs(part)
            val seen = mutableSetOf<String>()
            val listed =
                options.filter { it.part == part }.firstNotNullOfOrNull { option ->
                    when {
                        option.id !in known -> ContentDataError.UnknownAppearanceOption(part.rawValue, option.id)
                        !seen.add(option.id) -> ContentDataError.DuplicateID("${part.rawValue}.${option.id}")
                        else -> null
                    }
                }
            listed
                ?: known.firstOrNull { it !in seen }?.let {
                    ContentDataError.MissingAppearanceOption(
                        part.rawValue,
                        it,
                    )
                }
        }

    /**
     * Orders run 0, 1, 2… (ADR-0059 §1), the first title needs nothing, each later one more cards and more XP, every
     * item comes with exactly one title, and every name says something (ADR-0055 §2).
     */
    private fun titles(catalog: ContentCatalog): ContentDataError? {
        val titles = catalog.titles
        val outOfOrder = titles.withIndex().firstOrNull { (index, title) -> title.order != index }?.value
        val first = titles.firstOrNull()?.takeIf { it.minCards != 0 || it.minXP != 0 }
        val notAbove =
            titles
                .zipWithNext()
                .firstOrNull { (lower, higher) -> higher.minCards <= lower.minCards || higher.minXP <= lower.minXP }
                ?.second
        val unnamed = titles.firstOrNull { it.name.isEmptyInALanguage() }
        return outOfOrder?.let { ContentDataError.InvalidTitleOrder(it.id) }
            ?: (first ?: notAbove)?.let { ContentDataError.InvalidTitleThresholds(it.id) }
            ?: unnamed?.let { ContentDataError.EmptyText(it.id) }
            ?: titleGear(catalog)
    }

    /** An item is found by its current id or a former one, and named by its current one. */
    private fun titleGear(catalog: ContentCatalog): ContentDataError? {
        val bringing = mutableMapOf<String, String>()
        val brought =
            catalog.titles.firstNotNullOfOrNull { title ->
                title.gearIDs.firstNotNullOfOrNull { gearID ->
                    val item = catalog.gearItem(gearID)
                    when {
                        item == null -> ContentDataError.UnknownGear(titleID = title.id, gearID = gearID)
                        bringing.put(item.id, title.id) != null -> ContentDataError.GearInTwoTitles(item.id)
                        else -> null
                    }
                }
            }
        val withoutTitle = catalog.gear.firstOrNull { catalog.titles.isNotEmpty() && it.id !in bringing }
        return brought ?: withoutTitle?.let { ContentDataError.GearWithoutTitle(it.id) }
    }

    /** Each skill has exactly one curve, and each half-grown XP is above 0 (ADR-0059 §2). */
    private fun skillCurves(curves: List<SkillCurve>): ContentDataError? {
        val seen = mutableSetOf<Skill>()
        val listed =
            curves.firstNotNullOfOrNull { curve ->
                when {
                    !seen.add(curve.skill) -> ContentDataError.DuplicateID(curve.skill.rawValue)
                    curve.halfGrownXP <= 0 -> ContentDataError.InvalidSkillCurve(curve.skill.rawValue)
                    else -> null
                }
            }
        return listed
            ?: Skill.entries.firstOrNull { it !in seen }?.let { ContentDataError.MissingSkillCurve(it.rawValue) }
    }

    /** Every world has a quest and a boss of its own. A retired quest is still the world's. */
    private fun worldContent(catalog: ContentCatalog): ContentDataError? =
        catalog.worlds.firstNotNullOfOrNull { world ->
            when {
                catalog.quests.none { it.worldID == world.id } -> ContentDataError.WorldWithoutQuest(world.id)
                catalog.bosses.none { it.worldID == world.id } -> ContentDataError.WorldWithoutBoss(world.id)
                else -> null
            }
        }

    /** No quest or boss unlocks before its world's first month. The world before birth counts as month 0. */
    private fun itemAges(catalog: ContentCatalog): ContentDataError? {
        fun firstMonth(worldID: String): Int = (catalog.world(worldID)?.span as? WorldSpan.Months)?.min ?: 0
        val ages =
            catalog.quests.map { Triple(it.id, it.worldID, it.minAgeMonths) } +
                catalog.bosses.map { Triple(it.id, it.worldID, it.minAgeMonths) }
        return ages
            .firstOrNull { (_, worldID, minAgeMonths) -> minAgeMonths < firstMonth(worldID) }
            ?.let { (id, _, _) -> ContentDataError.BelowWorldAge(id) }
    }

    /**
     * No text of a world, a card, a tip, a guide, a first or a look option is empty in either language. A space is
     * text: this refuses a forgotten translation, not a careless one. A title's name is checked with the titles;
     * heroes and gear aren't checked.
     */
    private fun text(catalog: ContentCatalog): ContentDataError? {
        val texts: List<Pair<String, List<LocalizedText>>> =
            catalog.worlds.map { it.id to listOf(it.title, it.tagline) } +
                catalog.quests.map { it.id to listOf(it.title, it.description) } +
                catalog.bosses.map { it.id to listOf(it.title, it.intro, it.badge) + it.guide } +
                catalog.firsts.map { it.id to listOf(it.title) } +
                catalog.quests.map { quest -> quest.id to quest.tip?.let { listOf(it.title) + it.steps }.orEmpty() } +
                catalog.appearanceOptions.map { "${it.part.rawValue}.${it.id}" to listOf(it.title) }
        return texts
            .firstOrNull { (_, texts) -> texts.any { it.isEmptyInALanguage() } }
            ?.let { (id, _) -> ContentDataError.EmptyText(id) }
    }

    private fun LocalizedText.isEmptyInALanguage(): Boolean = el.isEmpty() || en.isEmpty()
}
