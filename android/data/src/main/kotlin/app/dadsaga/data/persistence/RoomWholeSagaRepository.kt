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

    /** Every row, the profile last, with the kept standing on it. */
    override suspend fun eraseAll() {
        val database = connection.database()
        val profiles = database.profileDao()
        val progress = database.progressDao()
        val photos = database.eventPhotoDao()
        val outfit = database.outfitDao()
        database.withWriteTransaction {
            photos.deleteAll()
            progress.deleteAllEvents()
            profiles.deleteAllChildren()
            outfit.deleteAll()
            profiles.deleteProfile()
        }
    }
}
