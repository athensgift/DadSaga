package app.dadsaga.data.persistence

import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.uuidString
import java.time.Instant

// The Swift store's `ProgressEventRecord` mapping (ADR-0088 §5): an entry's row and its photo rows.

private const val QUEST = "quest"
private const val BOSS = "boss"
private const val FIRST = "first"

/** The kind as the store writes it. */
internal val ProgressEvent.Kind.storedKind: String
    get() =
        when (this) {
            is ProgressEvent.Kind.Quest -> QUEST
            is ProgressEvent.Kind.Boss -> BOSS
            is ProgressEvent.Kind.First -> FIRST
        }

/** The entry's row, without its photos: [photoRows] are those. */
internal fun eventRecord(event: ProgressEvent): ProgressEventRecord =
    ProgressEventRecord(
        id = event.id.uuidString,
        authorID = event.authorID.uuidString,
        kind = event.kind.storedKind,
        contentID = event.kind.id,
        childID = event.childID.uuidString,
        dateSecond = event.date.epochSecond,
        dateNano = event.date.nano,
        note = event.note,
    )

/** One row per photo, in the dad's order from 0: the cover first (ADR-0042). */
internal fun photoRows(
    eventID: String,
    photoIDs: List<String>,
): List<EventPhotoRecord> = photoIDs.mapIndexed { position, photoID -> EventPhotoRecord(eventID, position, photoID) }

/** `null` for a kind this version doesn't know, so newer data never crashes an older build. */
internal fun ProgressEventRecord.toDomain(photoIDs: List<String>): ProgressEvent? {
    val eventKind =
        when (kind) {
            QUEST -> ProgressEvent.Kind.Quest(contentID)
            BOSS -> ProgressEvent.Kind.Boss(contentID)
            FIRST -> ProgressEvent.Kind.First(contentID)
            else -> return null
        }
    return ProgressEvent(
        id = storedID(id),
        authorID = storedID(authorID),
        kind = eventKind,
        childID = storedID(childID),
        date = Instant.ofEpochSecond(dateSecond, dateNano.toLong()),
        note = note,
        photoIDs = photoIDs,
    )
}

/** Every entry this version knows, oldest first, with its photos. Two statements: call it in a transaction. */
internal suspend fun DadSagaDatabase.readEvents(): List<ProgressEvent> {
    val photos = eventPhotoDao().all().groupBy({ it.eventID }, { it.photoID })
    return progressDao().events().mapNotNull { it.toDomain(photos[it.id].orEmpty()) }
}

/** The entry's row, then its photo rows; inside the caller's write transaction. */
internal suspend fun DadSagaDatabase.insertEvent(event: ProgressEvent) {
    val row = eventRecord(event)
    progressDao().insert(row)
    eventPhotoDao().insert(photoRows(row.id, event.photoIDs))
}
