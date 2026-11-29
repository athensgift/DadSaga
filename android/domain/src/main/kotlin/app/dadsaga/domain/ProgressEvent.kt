package app.dadsaga.domain

import java.time.Instant
import java.util.UUID

/** Something the dad completed or captured. The game never takes XP away; only the dad can remove his own entry. */
data class ProgressEvent(
    val id: UUID = UUID.randomUUID(),
    /**
     * Who recorded it: a player's id (`PlayerProfile.id`). Any id, since a copy may hold a partner's entries
     * (ADR-0065 §5). An edit never changes it.
     */
    val authorID: UUID,
    val kind: Kind,
    /** The child it happened with. Every event has one (ADR-0026). */
    val childID: UUID,
    /** When it happened. For a first, the day the dad says it happened, which may be in the past. */
    val date: Instant,
    /** The dad's own words, on any entry. */
    val note: String? = null,
    /** Photos kept on the device, in the dad's order; the first is the cover (ADR-0042). At most [PHOTO_LIMIT]. */
    val photoIDs: List<String> = emptyList(),
) {
    sealed interface Kind {
        /** The content's id as it was recorded, which may be one from before a rename. */
        val id: String

        /**
         * A boss or a first counts once per child (a boss for each parent, a first for the family, ADR-0065 §3.3); a
         * quest can be done again and again.
         */
        val countsOncePerChild: Boolean

        data class Quest(
            override val id: String,
        ) : Kind {
            override val countsOncePerChild: Boolean get() = false
        }

        data class Boss(
            override val id: String,
        ) : Kind {
            override val countsOncePerChild: Boolean get() = true
        }

        data class First(
            override val id: String,
        ) : Kind {
            override val countsOncePerChild: Boolean get() = true
        }
    }

    /** The photo shown wherever the entry has one picture: thumbnails, the widget, the film's cards. */
    val coverPhotoID: String? get() = photoIDs.firstOrNull()

    companion object {
        /** The most photos an entry keeps (ADR-0042). */
        const val PHOTO_LIMIT = 5
    }
}
