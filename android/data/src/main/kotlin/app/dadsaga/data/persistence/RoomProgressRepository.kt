package app.dadsaga.data.persistence

import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import app.dadsaga.application.ProgressError
import app.dadsaga.application.ProgressException
import app.dadsaga.application.ProgressRepository
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.uuidString
import java.time.Instant
import java.util.UUID

/** [ProgressRepository] on the saga's database: every call one transaction (ADR-0088 §3). Made by [LocalStore]. */
internal class RoomProgressRepository(
    private val connection: StoreConnection,
) : ProgressRepository {
    override suspend fun fetchEvents(): List<ProgressEvent> {
        val database = connection.database()
        return database.withReadTransaction { database.readEvents() }
    }

    /** Read from the photo rows, never through [fetchEvents], whose mapping leaves out rows it can't show. */
    override suspend fun referencedPhotoIDs(): Set<String> =
        connection
            .database()
            .eventPhotoDao()
            .allPhotoIDs()
            .toSet()

    /** The entry's row, then its photo rows; an id already stored throws, never replaces. */
    override suspend fun add(event: ProgressEvent) {
        val database = connection.database()
        database.withWriteTransaction { database.insert(event) }
    }

    /**
     * A boss is what a parent does: once per child for each of them. A first is what a child does: once per child,
     * whoever captured it (ADR-0065 §3.3). Checked and written in one transaction.
     */
    override suspend fun addUnlessRecorded(event: ProgressEvent): Boolean {
        val database = connection.database()
        val author = event.authorID.uuidString.takeIf { event.kind is ProgressEvent.Kind.Boss }
        return database.withWriteTransaction {
            val recorded =
                database.progressDao().isRecorded(
                    event.kind.storedKind,
                    event.kind.id,
                    event.childID.uuidString,
                    author,
                )
            if (!recorded) database.insert(event)
            !recorded
        }
    }

    /** The date, note and photos, where they differ; never the author, kind, content or child (ADR-0065 §1). */
    override suspend fun update(event: ProgressEvent) {
        val database = connection.database()
        val progress = database.progressDao()
        val photos = database.eventPhotoDao()
        val id = event.id.uuidString
        database.withWriteTransaction {
            val row = progress.event(id) ?: throw ProgressException(ProgressError.UnknownEvent)
            val changed = row.dated(event.date).copy(note = event.note)
            if (changed != row) progress.update(changed)
            if (photos.photoIDs(id) != event.photoIDs) {
                photos.deleteOf(id)
                photos.insert(photoRows(id, event.photoIDs))
            }
        }
    }

    /** Its photo rows go by the cascade; an id that isn't stored deletes nothing. */
    override suspend fun delete(id: UUID) {
        val database = connection.database()
        val progress = database.progressDao()
        database.withWriteTransaction { progress.delete(id.uuidString) }
    }

    /** The entry's row, then its photo rows. */
    private suspend fun DadSagaDatabase.insert(event: ProgressEvent) {
        val row = eventRecord(event)
        progressDao().insert(row)
        eventPhotoDao().insert(photoRows(row.id, event.photoIDs))
    }

    private fun ProgressEventRecord.dated(date: Instant) = copy(dateSecond = date.epochSecond, dateNano = date.nano)
}
