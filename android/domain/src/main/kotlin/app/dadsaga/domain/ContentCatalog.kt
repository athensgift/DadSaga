package app.dadsaga.domain

/**
 * All game content: worlds, quests, boss fights, legendary moments, hero classes, hero gear, the dad's titles, how
 * fast each skill's mark grows and the names of the look options, the dad's and a child's.
 *
 * [worlds], [firsts], [heroClasses] and [titles] are held sorted by `order`, whatever order they were given in; the
 * rest keep the order given.
 *
 * The nine collections are the Swift core's, one per content file: a parameter object would only wrap the same nine,
 * hence the suppression.
 */
@Suppress("LongParameterList")
class ContentCatalog(
    worlds: List<World>,
    val quests: List<Quest>,
    val bosses: List<BossFight>,
    firsts: List<FirstMoment>,
    heroClasses: List<HeroClass> = emptyList(),
    val gear: List<GearItem> = emptyList(),
    titles: List<DadTitle> = emptyList(),
    /** One per skill, in the content's order (ADR-0059 §2). */
    val skillCurves: List<SkillCurve> = emptyList(),
    /** Each part's in the order its menu shows them. */
    val lookOptions: List<LookOption> = emptyList(),
) {
    val worlds: List<World> = worlds.sortedBy { it.order }
    val firsts: List<FirstMoment> = firsts.sortedBy { it.order }
    val heroClasses: List<HeroClass> = heroClasses.sortedBy { it.order }

    /** Lowest first. */
    val titles: List<DadTitle> = titles.sortedBy { it.order }

    // Every current and former id of each kind, so an id stored before a rename still finds its item (ADR-0048 §5).
    // Indexed in the order given, not the sorted one, as the Swift core does.
    private val questsByID = index(quests)
    private val bossesByID = index(bosses)
    private val firstsByID = index(firsts)
    private val worldsByID = index(worlds)
    private val gearByID = index(gear)
    private val heroesByID = index(heroClasses)
    private val titlesByID = index(titles)
    private val titlesByGearID: Map<String, DadTitle> =
        buildMap {
            for (title in this@ContentCatalog.titles) {
                for (gearID in title.gearIDs) {
                    val item = gear.firstOrNull { it.has(gearID) }
                    val ids = item?.let { listOf(it.id) + it.formerIDs } ?: listOf(gearID)
                    ids.forEach { putIfAbsent(it, title) }
                }
            }
        }

    fun quest(id: String): Quest? = questsByID[id]

    fun boss(id: String): BossFight? = bossesByID[id]

    fun first(id: String): FirstMoment? = firstsByID[id]

    fun world(id: String): World? = worldsByID[id]

    fun gearItem(id: String): GearItem? = gearByID[id]

    fun heroClass(id: String): HeroClass? = heroesByID[id]

    fun title(id: String): DadTitle? = titlesByID[id]

    /** The skill's curve, the first if the content lists it twice (the validator rejects that). */
    fun curve(skill: Skill): SkillCurve? = skillCurves.firstOrNull { it.skill == skill }

    /** The title that brings the item, by its id or a former one. */
    fun titleBringing(gearID: String): DadTitle? = titlesByGearID[gearID]

    override fun equals(other: Any?): Boolean = other is ContentCatalog && collections == other.collections

    override fun hashCode(): Int = collections.hashCode()

    private val collections: List<List<Any>>
        get() = listOf(worlds, quests, bosses, firsts, heroClasses, gear, titles, skillCurves, lookOptions)

    private companion object {
        /** The first item wins an id: the validator rejects content where two share one. */
        fun <Item : ContentItem> index(items: List<Item>): Map<String, Item> =
            buildMap {
                for (item in items) {
                    (listOf(item.id) + item.formerIDs).forEach { putIfAbsent(it, item) }
                }
            }
    }
}

/**
 * The kind with the content's current id, or `null` when the catalog has no such content: an entry asked for by a
 * former id (an old link) is stored under the current one (ADR-0048 §5). An extension, as the Swift core's is a member,
 * because the class is at detekt's limit of functions.
 */
fun ContentCatalog.canonical(kind: ProgressEvent.Kind): ProgressEvent.Kind? =
    when (kind) {
        is ProgressEvent.Kind.Quest -> quest(kind.id)?.let { ProgressEvent.Kind.Quest(it.id) }
        is ProgressEvent.Kind.Boss -> boss(kind.id)?.let { ProgressEvent.Kind.Boss(it.id) }
        is ProgressEvent.Kind.First -> first(kind.id)?.let { ProgressEvent.Kind.First(it.id) }
    }

/**
 * The dad's hero. A stored id the content no longer knows shows as the first hero: no error and nothing to choose
 * again (ADR-0006). The stored id changes only when the dad picks another hero. An extension, as [canonical] is.
 */
fun ContentCatalog.hero(profile: PlayerProfile): HeroClass? =
    heroClass(profile.heroClassID) ?: heroClasses.firstOrNull()
