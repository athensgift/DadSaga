package app.dadsaga.data.persistence

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query

/**
 * The entries' photo rows, one per photo, in the dad's order. An entry's go with it by the foreign key's cascade.
 * Called inside a repository's transaction, on its connection (ADR-0088 §3).
 */
@Dao
internal interface EventPhotoDao {
    @Query("SELECT * FROM event_photo ORDER BY event_id, position")
    suspend fun all(): List<EventPhotoRecord>

    /** The entry's photos in the dad's order: the cover first (ADR-0042). */
    @Query("SELECT photo_id FROM event_photo WHERE event_id = :eventID ORDER BY position")
    suspend fun photoIDs(eventID: String): List<String>

    /** Every photo row's id, whatever its entry: read from the rows, never through the mapping (ADR-0048 §6). */
    @Query("SELECT photo_id FROM event_photo")
    suspend fun allPhotoIDs(): List<String>

    /** The photos of every entry with the child, whoever recorded it and whatever its kind, entry by entry. */
    @Query(
        """
        SELECT p.photo_id FROM event_photo AS p JOIN event AS e ON e.id = p.event_id
        WHERE e.child_id = :childID
        ORDER BY e.date_second, e.date_nano, e.id, p.position
        """,
    )
    suspend fun photoIDsOfChild(childID: String): List<String>

    @Insert
    suspend fun insert(photos: List<EventPhotoRecord>)

    @Query("DELETE FROM event_photo WHERE event_id = :eventID")
    suspend fun deleteOf(eventID: String)

    @Query("DELETE FROM event_photo")
    suspend fun deleteAll()
}
