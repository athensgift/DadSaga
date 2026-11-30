package app.dadsaga.data.persistence

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update

/** The wardrobe's rows, one per slot with a choice. Called inside a repository's transaction (ADR-0088 §3). */
@Dao
internal interface OutfitDao {
    @Query("SELECT * FROM outfit")
    suspend fun all(): List<OutfitRecord>

    @Query("SELECT * FROM outfit WHERE skill = :skill")
    suspend fun row(skill: String): OutfitRecord?

    @Insert
    suspend fun insert(row: OutfitRecord)

    @Update
    suspend fun update(row: OutfitRecord)

    @Query("DELETE FROM outfit WHERE skill = :skill")
    suspend fun delete(skill: String)

    @Query("DELETE FROM outfit")
    suspend fun deleteAll()
}
