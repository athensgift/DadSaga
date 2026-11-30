package app.dadsaga.data.persistence

import app.dadsaga.application.OutfitRepository
import app.dadsaga.application.ProfileRepository
import app.dadsaga.application.ProgressRepository
import app.dadsaga.application.StandingRepository
import app.dadsaga.application.WholeSagaRepository
import java.io.File

/**
 * The saga's store on the device (ADR-0088): one database, opened on first use; if it can't be opened, every call
 * throws what failed and nothing takes its place (ADR-0026 §1).
 */
class LocalStore internal constructor(
    connection: StoreConnection,
) {
    val profiles: ProfileRepository = RoomProfileRepository(connection)
    val progress: ProgressRepository = RoomProgressRepository(connection)
    val outfit: OutfitRepository = RoomOutfitRepository(connection)

    /** What the profile keeps so the dad's title never goes down (ADR-0055 §3). */
    val standing: StandingRepository = RoomStandingRepository(connection)

    /** The saga as a whole: start over erases it, a copy reads it (ADR-0057). */
    val wholeSaga: WholeSagaRepository = RoomWholeSagaRepository(connection)

    companion object {
        /** In the app's databases folder: app-private, out of cloud backup (ADR-0084 §4). */
        const val FILE_NAME = "DadSaga.db"

        /** The store at [file]: `Context.getDatabasePath(FILE_NAME)` in the app. Nothing is opened until a call. */
        fun at(file: File): LocalStore = LocalStore(StoreConnection(file))
    }
}
