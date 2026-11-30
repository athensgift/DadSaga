package app.dadsaga.data.persistence

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update

/**
 * The entry rows; their photos are [EventPhotoDao]'s. Called inside a repository's transaction, on its connection
 * (ADR-0088 §3).
 */
@Dao
internal interface ProgressDao {
    /** Every entry row, unknown kinds included, oldest first; ties by id, so every read gives one order. */
    @Query("SELECT * FROM event ORDER BY date_second, date_nano, id")
    suspend fun events(): List<ProgressEventRecord>

    @Query("SELECT * FROM event WHERE id = :id")
    suspend fun event(id: String): ProgressEventRecord?

    /** Whether such an entry is stored with the child; by [authorID] too when it isn't `null` (ADR-0065 §3.3). */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM event
            WHERE kind = :kind AND content_id = :contentID AND child_id = :childID
                AND (:authorID IS NULL OR author_id = :authorID)
        )
        """,
    )
    suspend fun isRecorded(
        kind: String,
        contentID: String,
        childID: String,
        authorID: String?,
    ): Boolean

    @Insert
    suspend fun insert(event: ProgressEventRecord)

    @Update
    suspend fun update(event: ProgressEventRecord)

    /** Its photo rows go with it, by the foreign key's cascade. */
    @Query("DELETE FROM event WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM event WHERE child_id = :childID")
    suspend fun deleteEventsOf(childID: String)

    @Query("DELETE FROM event")
    suspend fun deleteAllEvents()
}
