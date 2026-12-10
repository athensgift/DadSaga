package app.dadsaga.domain

/**
 * How long each scene of a saga film lasts, in seconds, and how long a film may be (ADR-0036): the Swift core's
 * `SagaPacing.standard`, the only pacing a film is cut with.
 */
object SagaPacing {
    const val OPENING = 3.5
    const val CHAPTER = 2.5
    const val FIRST_WITH_PHOTO = 4.5
    const val FIRST_WITHOUT_PHOTO = 3.0
    const val BOSS = 3.5

    /** A photo alone: a quest's cover, or one of an entry's further photos (ADR-0042 §6). */
    const val PHOTO = 2.5

    /** How many of an entry's further photos, after its cover, follow its scene. */
    const val MORE_PHOTOS_PER_ENTRY = 3
    const val CREDITS = 6.0

    /** The film's target length. Only firsts that no longer fit at [FIRST_FLOOR] can take it past this. */
    const val MAX_SECONDS = 90.0

    /** The shortest a first's scene gets when the film is too long. */
    const val FIRST_FLOOR = 3.0
}
