package app.dadsaga.domain

/**
 * How long each of a saga film's scenes lasts in frames, and how many frames it takes to fade in from the one before
 * (ADR-0036 §5, ADR-0118 §5). The Swift core's `SagaFilmTiming`, replayed against
 * `contract/rules/saga-film-timing.json`.
 */
object SagaFilmTiming {
    /** How many frames a scene takes to fade in from the one before. */
    const val FADE_FRAMES = 12

    /** The same between two photos alone, where the montage moves faster. */
    const val MONTAGE_FADE_FRAMES = 9

    /** How long the music fades out at the film's end (ADR-0119 §5). */
    const val MUSIC_FADE_OUT_SECONDS = 3.0

    /** Which way a photo glides: towards its close-up, or away from it (ADR-0037 §3). */
    enum class Glide { INWARD, OUTWARD }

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

    /**
     * How each scene's photo glides: in, then out, then in, so neighbouring photos rarely glide the same way; `null`
     * for a scene with no photo, and for every scene with Reduce Motion, where photos stay still. A photo that shows a
     * child always glides in (ADR-0047 §3): the renderer decides that once the photo is looked at.
     */
    fun glides(
        hasPhoto: List<Boolean>,
        reduceMotion: Boolean,
    ): List<Glide?> {
        var photos = 0
        return hasPhoto.map { has ->
            when {
                !has -> null
                reduceMotion -> null.also { photos++ }
                else -> (if (photos % 2 == 0) Glide.INWARD else Glide.OUTWARD).also { photos++ }
            }
        }
    }

    /** The film's clips, one per scene. */
    fun clips(
        scenes: List<SagaScene>,
        framesPerSecond: Int,
    ): List<Clip> {
        var previous: Boolean? = null
        return scenes.map { scene ->
            val alone = scene.showsPhotoAlone
            Clip(
                frames(scene.seconds, framesPerSecond),
                previous?.let { transitionFrames(it, alone) },
            ).also { previous = alone }
        }
    }
}

/**
 * A photo with no words over it: one of an entry's further photos, or a quest's cover (the storyboard keeps only
 * quests with one).
 */
val SagaScene.showsPhotoAlone: Boolean
    get() =
        when (kind) {
            is SagaScene.Kind.Photo -> true
            is SagaScene.Kind.Entry -> kind.entry.kind is TimelineEntry.Kind.Quest
            SagaScene.Kind.Opening, is SagaScene.Kind.Chapter, is SagaScene.Kind.Credits -> false
        }

/** The photo the scene is drawn over: one of an entry's further photos, or its cover; `null` for a scene of words. */
val SagaScene.photoID: String?
    get() =
        when (kind) {
            is SagaScene.Kind.Photo -> kind.id
            is SagaScene.Kind.Entry -> kind.entry.coverPhotoID
            SagaScene.Kind.Opening, is SagaScene.Kind.Chapter, is SagaScene.Kind.Credits -> null
        }
