package app.dadsaga.data.persistence

import androidx.room3.withWriteTransaction
import app.dadsaga.application.StandingRepository
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.KeptStanding

/**
 * [StandingRepository] on the profile row (ADR-0055 §5), so starting over erases it with the saga. Every write reads
 * the row in its own transaction (ADR-0068 §3). Made by [LocalStore].
 */
internal class RoomStandingRepository(
    private val connection: StoreConnection,
) : StandingRepository {
    override suspend fun fetchKept(): KeptStanding =
        connection
            .database()
            .profileDao()
            .profile()
            ?.kept ?: KeptStanding()

    /** The higher of the title kept and [titleID], against the row as stored. */
    override suspend fun keep(
        titleID: String,
        catalog: ContentCatalog,
    ) {
        val database = connection.database()
        val profiles = database.profileDao()
        database.withWriteTransaction {
            val row = profiles.profile() ?: return@withWriteTransaction
            val held = row.kept.keeping(titleID, catalog).titleID
            if (held != row.heldTitleID) profiles.update(row.copy(heldTitleID = held))
        }
    }

    override suspend fun markSeen(titleID: String) {
        val database = connection.database()
        val profiles = database.profileDao()
        database.withWriteTransaction {
            val row = profiles.profile() ?: return@withWriteTransaction
            if (titleID != row.seenTitleID) profiles.update(row.copy(seenTitleID = titleID))
        }
    }
}
