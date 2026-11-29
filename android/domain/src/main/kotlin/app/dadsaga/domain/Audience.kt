package app.dadsaga.domain

/**
 * Who a card is for, when it isn't for every family (ADR-0053 §4). Facts about the family the dad gives, never about
 * the child's development (ADR-0006 rule 3).
 */
enum class Audience(
    /** The word the content and the contract use. Exact: `Partner` is not an audience. */
    val rawValue: String,
) {
    /** The dad is raising the children with a partner. */
    PARTNER("partner"),

    /** The child has a sibling born before them. */
    OLDER_SIBLING("olderSibling"),

    /** The child has a sibling born after them, or one on the way. */
    YOUNGER_SIBLING("youngerSibling"),
    ;

    companion object {
        fun of(rawValue: String): Audience? = entries.firstOrNull { it.rawValue == rawValue }
    }
}
