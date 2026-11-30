package app.dadsaga.data.persistence

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update

/** The profile row and the child rows. Called inside a repository's transaction, on its connection (ADR-0088 §3). */
@Dao
internal interface ProfileDao {
    @Query("SELECT * FROM profile LIMIT 1")
    suspend fun profile(): ProfileRecord?

    /** Every child row, the removed ones too, by position, then by id: Swift's order (ADR-0065 §4). */
    @Query("SELECT * FROM child ORDER BY position, id")
    suspend fun children(): List<ChildRecord>

    @Query("SELECT * FROM child WHERE id = :id")
    suspend fun child(id: String): ChildRecord?

    @Insert
    suspend fun insert(profile: ProfileRecord)

    @Insert
    suspend fun insert(children: List<ChildRecord>)

    @Insert
    suspend fun insert(child: ChildRecord)

    @Update
    suspend fun update(profile: ProfileRecord)

    @Update
    suspend fun update(child: ChildRecord)

    @Query("DELETE FROM child WHERE id = :id")
    suspend fun deleteChild(id: String)

    @Query("DELETE FROM child")
    suspend fun deleteAllChildren()

    @Query("DELETE FROM profile")
    suspend fun deleteProfile()
}
