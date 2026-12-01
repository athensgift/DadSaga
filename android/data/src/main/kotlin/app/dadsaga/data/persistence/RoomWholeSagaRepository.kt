package app.dadsaga.data.persistence

import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import app.dadsaga.application.WholeSagaRepository
import app.dadsaga.domain.StoredSaga

/**
 * [WholeSagaRepository] on the saga's database: each call one transaction, so a read never sees half a write and an
 * erase is all or nothing (ADR-0030 §8, ADR-0057 §7). The database file is never swapped or deleted. Made by
 * [LocalStore].
 */
internal class RoomWholeSagaRepository(
    private val connection: StoreConnection,
) : WholeSagaRepository {
    override suspend fun readAll(): StoredSaga? {
        val database = connection.database()
        return database.withReadTransaction {
            val (row, profile) = database.profileDao().readProfile() ?: return@withReadTransaction null
            StoredSaga(
                profile = profile,
                events = database.readEvents(),
                outfit = readOutfit(database.outfitDao().all()),
                kept = row.kept,
            )
        }
    }

    override suspend fun eraseAll() {
        val database = connection.database()
        database.withWriteTransaction { database.deleteEveryRow() }
    }

    /**
     * Every row deleted, then [saga]'s inserted, as onboarding and recording insert them, in one transaction: a failure
     * anywhere rolls the whole of it back (ADR-0057 §7, ADR-0091 §6). The profile keeps the saga's id and kept
     * standing.
     */
    override suspend fun replaceAll(saga: StoredSaga) {
        val database = connection.database()
        val profiles = database.profileDao()
        val outfit = database.outfitDao()
        database.withWriteTransaction {
            database.deleteEveryRow()
            profiles.insert(
                profileRecord(saga.profile).copy(heldTitleID = saga.kept.titleID, seenTitleID = saga.kept.seenTitleID),
            )
            profiles.insert(familyRows(saga.profile))
            for (event in saga.events) database.insertEvent(event)
            for ((skill, choice) in saga.outfit.choices) {
                OutfitCoding.encode(choice)?.let { outfit.insert(OutfitRecord(skill.rawValue, it)) }
            }
        }
    }

    /** Every row, the profile last, with the kept standing on it; inside the caller's write transaction. */
    private suspend fun DadSagaDatabase.deleteEveryRow() {
        eventPhotoDao().deleteAll()
        progressDao().deleteAllEvents()
        profileDao().deleteAllChildren()
        outfitDao().deleteAll()
        profileDao().deleteProfile()
    }
}
