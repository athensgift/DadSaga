package app.dadsaga.domain

import java.util.UUID

/** An entry with more further photos than places in its film (ADR-0047 §2): the photos the device may choose among. */
data class SagaPhotoChoice(
    val entryID: UUID,
    /** The entry's further photos that can be read, in the dad's order. */
    val candidates: List<String>,
    /** The photos that fill its places by position, in the film's order. */
    val chosen: List<String>,
)

/**
 * The photos whose file decides what the film shows (ADR-0075): every photo shown alone, without words (a quest's
 * cover, each further photo), and every further photo that could take the place of one of those. A first's or a boss's
 * cover isn't among them: its words stay on the dark either way (ADR-0037 §2).
 */
val SagaStoryboard.photosShownAlone: Set<String>
    get() =
        scenes
            .flatMap { scene ->
                when (val kind = scene.kind) {
                    is SagaScene.Kind.Entry -> listOfNotNull(kind.questCover)
                    is SagaScene.Kind.Photo -> kind.entry.photoIDs.drop(1) + kind.id
                    is SagaScene.Kind.Opening, is SagaScene.Kind.Chapter, is SagaScene.Kind.Credits -> emptyList()
                }
            }.toSet()

/**
 * The entries whose readable further photos don't all fit in the film, oldest first. A photo in [unreadable], whose
 * file is missing or damaged, is never a candidate.
 */
fun SagaStoryboard.photoChoices(unreadable: Set<String> = emptySet()): List<SagaPhotoChoice> =
    furtherPhotos(unreadable)
        .filter { it.places.size < it.candidates.size }
        .map { SagaPhotoChoice(it.entry.id, it.candidates, it.places) }

/**
 * The same film with each entry's places filled by its best rated further photos: moments before utility photos, then
 * the higher score, played in the dad's order. An entry keeps its photos as they are when any of its candidates has no
 * rating, or all of them rate the same.
 *
 * A photo in [unreadable] never plays alone (ADR-0075). Its place goes to the entry's next readable further photo; with
 * none left, the place goes, and so does the scene of a quest whose cover can't be read, and a chapter card left with
 * nothing after it. Every scene kept keeps its length, so the film only gets shorter.
 */
fun SagaStoryboard.choosingPhotos(
    ratings: Map<String, PhotoRating>,
    unreadable: Set<String> = emptySet(),
): SagaStoryboard {
    val refill =
        furtherPhotos(unreadable)
            .associateBy({ it.entry.id }) { further -> (further.best(ratings) ?: further.places) to further.shown }
            .filterValues { (photos, shown) -> photos != shown }
            .mapValues { (_, change) -> change.first }
    val hasUnreadableCover = scenes.any { it.isQuestWithCoverIn(unreadable) }
    if (refill.isEmpty() && !hasUnreadableCover) return this
    return copy(scenes = withChapters(keptScenes(refill, unreadable)))
}

/** A scene kept, and the chapter card it came under. */
private class KeptScene(
    val scene: SagaScene,
    val chapter: SagaScene?,
) {
    val world: World? get() = (chapter?.kind as? SagaScene.Kind.Chapter)?.world
}

/** Each scene kept: entries' places as [refill] fills them, and no quest whose cover is in [unreadable]. */
private fun SagaStoryboard.keptScenes(
    refill: Map<UUID, List<String>>,
    unreadable: Set<String>,
): List<KeptScene> {
    val kept = mutableListOf<KeptScene>()
    var chapter: SagaScene? = null
    val next = HashMap<UUID, Int>()
    for (scene in scenes) {
        when (val kind = scene.kind) {
            is SagaScene.Kind.Chapter -> {
                chapter = scene
            }

            is SagaScene.Kind.Entry -> {
                if (!scene.isQuestWithCoverIn(unreadable)) kept += KeptScene(scene, chapter)
            }

            is SagaScene.Kind.Photo -> {
                val photos = refill[kind.entry.id]
                if (photos == null) {
                    kept += KeptScene(scene, chapter)
                } else {
                    val index = next[kind.entry.id] ?: 0
                    next[kind.entry.id] = index + 1
                    photos.getOrNull(index)?.let { kept += KeptScene(scene.copy(kind = kind.copy(id = it)), chapter) }
                }
            }

            is SagaScene.Kind.Opening, is SagaScene.Kind.Credits -> {
                kept += KeptScene(scene, null)
            }
        }
    }
    return kept
}

/** One entry's further photos in the film. */
private class FurtherPhotos(
    val entry: TimelineEntry,
    /** The photos its scenes show now, in the film's order. */
    val shown: List<String>,
    unreadable: Set<String>,
) {
    /** Its further photos that can be read, in the dad's order. */
    val candidates: List<String> = entry.photoIDs.drop(1).filter { it !in unreadable }

    /**
     * What fills its places by position: the readable photos it shows, then the next readable ones, in the dad's order.
     * Fewer than [shown] when too few can be read.
     */
    val places: List<String>

    init {
        val staying = shown.filter { it !in unreadable }
        val stepping = candidates.filter { it !in staying }.take(shown.size - staying.size)
        places = candidates.filter { it in staying || it in stepping }
    }

    /**
     * Its best rated candidates for its places, in the dad's order; `null` when they all fit, any has no rating, or all
     * rate the same.
     */
    fun best(ratings: Map<String, PhotoRating>): List<String>? {
        val rated = candidates.mapNotNull { ratings[it] }
        val canChoose = places.size < candidates.size && rated.size == candidates.size
        if (!canChoose || rated.all { compare(it, rated.first()) == 0 }) return null
        return candidates.indices
            .sortedWith { one, two -> compare(rated[one], rated[two]).takeIf { it != 0 } ?: one.compareTo(two) }
            .take(places.size)
            .sorted()
            .map(candidates::get)
    }

    /**
     * Below zero when [one] goes first: a moment before a utility photo, then the higher score. With `>` and `<`, never
     * `compareTo` or the ratings' `equals`, which tell `0.0` from `-0.0`: in Swift they are the same score.
     */
    private fun compare(
        one: PhotoRating,
        two: PhotoRating,
    ): Int =
        when {
            one.isUtility != two.isUtility -> if (two.isUtility) -1 else 1
            one.score > two.score -> -1
            one.score < two.score -> 1
            else -> 0
        }
}

/** The entries with further photos in the film, oldest first. */
private fun SagaStoryboard.furtherPhotos(unreadable: Set<String>): List<FurtherPhotos> =
    scenes
        .mapNotNull { it.kind as? SagaScene.Kind.Photo }
        .groupBy { it.entry.id }
        .values
        .map { photos -> FurtherPhotos(photos.first().entry, photos.map { it.id }, unreadable) }

private val SagaScene.Kind.Entry.questCover: String?
    get() = entry.coverPhotoID.takeIf { entry.kind is TimelineEntry.Kind.Quest }

private fun SagaScene.isQuestWithCoverIn(photos: Set<String>): Boolean =
    (kind as? SagaScene.Kind.Entry)?.questCover?.let(photos::contains) ?: false

/**
 * The scenes with a chapter card at each change of world, counted from 1: only for the worlds that still have a scene,
 * and none when one world is left.
 */
private fun withChapters(kept: List<KeptScene>): List<SagaScene> {
    val hasChapters = kept.mapNotNullTo(HashSet()) { it.world?.id }.size > 1
    val scenes = mutableListOf<SagaScene>()
    var worldID: String? = null
    var number = 0
    for (item in kept) {
        val world = item.world.takeIf { hasChapters }
        if (item.chapter != null && world != null && world.id != worldID) {
            worldID = world.id
            number += 1
            scenes += item.chapter.copy(kind = SagaScene.Kind.Chapter(world, number))
        }
        scenes += item.scene
    }
    return scenes
}
