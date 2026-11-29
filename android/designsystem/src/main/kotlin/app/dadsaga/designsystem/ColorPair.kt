package app.dadsaga.designsystem

/** A colour's light- and dark-mode values as 0xRRGGBB, opaque, kept as numbers so tests can measure contrast. */
data class ColorPair(
    val light: Int,
    val dark: Int,
) {
    init {
        require(light in 0..MAX_RGB && dark in 0..MAX_RGB) { "Not 0xRRGGBB: $light, $dark" }
    }

    companion object {
        const val MAX_RGB = 0xFFFFFF
    }
}
