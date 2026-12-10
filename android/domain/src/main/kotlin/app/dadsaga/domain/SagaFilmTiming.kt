package app.dadsaga.domain

/**
 * How long each of a saga film's scenes lasts in frames, and how many frames it takes to fade in from the one before
 * (ADR-0036 §5, ADR-0118 §4). The Swift core's `SagaFilmTiming`, replayed against
 * `contract/rules/saga-film-timing.json`.
 */
object SagaFilmTiming {
    /** How many frames a scene takes to fade in from the one before. */
    const val FADE_FRAMES = 12

    /** The same between two photos alone, where the montage moves faster. */
    const val MONTAGE_FADE_FRAMES = 9

    /** One scene's clip: its length, and the fade it asks for (`null` for the film's first clip, which cuts in). */
    data class Clip(
        val frames: Int,
        val transitionFrames: Int?,
    )

    /** A scene's seconds in whole frames, a half rounded away from zero as Swift does, and never fewer than one. */
    fun frames(
        seconds: Double,
        framesPerSecond: Int,
    ): Int = maxOf(1, (seconds * framesPerSecond).roundedAwayFromZero())

    /** The fade into a scene from the one before: shorter between two photos alone. */
    fun transitionFrames(
        fromPhotoAlone: Boolean,
        toPhotoAlone: Boolean,
    ): Int = if (fromPhotoAlone && toPhotoAlone) MONTAGE_FADE_FRAMES else FADE_FRAMES

    /** The film's clips, one per scene that shows something: a quest without a cover has nothing to show. */
    fun clips(
        scenes: List<SagaScene>,
        framesPerSecond: Int,
    ): List<Clip> {
        var previous: Boolean? = null
        return scenes.filter { it.isShown }.map { scene ->
            val alone = scene.showsPhotoAlone
            Clip(
                frames(scene.seconds, framesPerSecond),
                previous?.let { transitionFrames(it, alone) },
            ).also { previous = alone }
        }
    }
}

/** A photo with no words over it: one of an entry's further photos, or a quest's cover. */
val SagaScene.showsPhotoAlone: Boolean
    get() =
        when (kind) {
            is SagaScene.Kind.Photo -> true
            is SagaScene.Kind.Entry -> kind.entry.kind is TimelineEntry.Kind.Quest
            SagaScene.Kind.Opening, is SagaScene.Kind.Chapter, is SagaScene.Kind.Credits -> false
        }

/** Whether the film draws the scene: all but a quest without a cover, which the storyboard never keeps. */
val SagaScene.isShown: Boolean
    get() =
        kind !is SagaScene.Kind.Entry || kind.entry.kind !is TimelineEntry.Kind.Quest ||
            kind.entry.coverPhotoID != null
