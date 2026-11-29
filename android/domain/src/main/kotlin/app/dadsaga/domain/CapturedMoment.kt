package app.dadsaga.domain

import java.time.Instant
import java.util.UUID

/** A first the family captured with a child: a legendary moment. Swift keeps it beside `DadProgress`. */
data class CapturedMoment(
    /** The event that recorded it. */
    val eventID: UUID,
    /** The parent who captured it. */
    val authorID: UUID,
    val first: FirstMoment,
    val date: Instant,
    val note: String?,
    /** In the dad's order; the first is the cover. */
    val photoIDs: List<String>,
) {
    val id: UUID get() = eventID

    val coverPhotoID: String? get() = photoIDs.firstOrNull()
}
