package app.dadsaga.presentation.film.view

/**
 * Where the made film sits on the sheet (iOS's `SagaFilmPlayer.filmSize`, without the fold: Android's fold postures
 * come after 1.0). Pure, in dp, so the JVM tests it.
 */
internal object SagaFilmPlayerLayout {
    /** The most of the sheet's height the film takes, so sharing stays on screen under a vertical film. */
    const val FILM_HEIGHT_SHARE = 0.58f

    /**
     * The film in its own shape, as wide as the sheet allows less [margin] each side, never wider than [readableWidth]
     * nor taller than its share of [height]. Zero before the sheet is measured, never negative.
     *
     * @return the width and the height, in dp.
     */
    fun filmSize(
        aspectRatio: Float,
        width: Float,
        height: Float,
        margin: Float,
        readableWidth: Float,
    ): Pair<Float, Float> {
        val widest = width - 2 * margin
        val filmWidth = maxOf(0f, minOf(widest, readableWidth, height * FILM_HEIGHT_SHARE * aspectRatio))
        return filmWidth to filmWidth / aspectRatio
    }
}
