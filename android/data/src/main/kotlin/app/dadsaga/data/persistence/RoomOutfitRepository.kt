package app.dadsaga.data.persistence

import androidx.room3.withWriteTransaction
import app.dadsaga.application.OutfitRepository
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.Skill

/** [OutfitRepository] on the saga's database: one row per slot with a choice (ADR-0088 §5). Made by [LocalStore]. */
internal class RoomOutfitRepository(
    private val connection: StoreConnection,
) : OutfitRepository {
    override suspend fun fetchOutfit(): Outfit = readOutfit(connection.database().outfitDao().all())

    /**
     * Updates or deletes the slot's one row, or inserts it, then reads the whole outfit, in one transaction, so two
     * slots changed at once never undo each other.
     */
    override suspend fun setChoice(
        choice: OutfitChoice,
        skill: Skill,
    ): Outfit {
        val database = connection.database()
        val outfit = database.outfitDao()
        return database.withWriteTransaction {
            val row = outfit.row(skill.rawValue)
            val encoded = OutfitCoding.encode(choice)
            when {
                encoded == null -> if (row != null) outfit.delete(skill.rawValue)
                row == null -> outfit.insert(OutfitRecord(skill.rawValue, encoded))
                row.choice != encoded -> outfit.update(row.copy(choice = encoded))
            }
            readOutfit(outfit.all())
        }
    }
}
