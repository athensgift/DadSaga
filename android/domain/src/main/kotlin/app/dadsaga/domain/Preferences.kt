package app.dadsaga.domain

/** Whether the app follows the phone's light or dark look, or always uses one of them (ADR-0030). */
enum class Appearance { SYSTEM, LIGHT, DARK }

/** How the dad likes the app to look and feel on this phone. Not part of the saga: starting over keeps it. */
data class Preferences(
    val appearance: Appearance = Appearance.SYSTEM,
    /** Taps for cheers and celebrations. */
    val hapticsEnabled: Boolean = true,
) {
    companion object {
        val DEFAULT = Preferences()
    }
}
