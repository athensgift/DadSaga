package app.dadsaga.data.persistence

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

// The saga's rows, version 2 (ADR-0088 §5, ADR-0131 §4): the twin of the Swift store's `SchemaV2`, without what only
// sync keeps.
// Ids are stored as Swift's `uuidString` (uppercase), so SQLite's byte order is Swift's order, never
// `UUID.compareTo`'s.

/** The dad: his hero, look and partner answer, and what he keeps for titles (ADR-0055 §3). The store keeps one. */
@Entity(tableName = "profile")
internal data class ProfileRecord(
    /** `PlayerProfile.id`: made at onboarding, never changed (ADR-0065 §5). */
    @PrimaryKey val id: String,
    @ColumnInfo(name = "hero_class_id") val heroClassID: String,
    @ColumnInfo(name = "skin_tone") val skinTone: String,
    /** The look's raw values (ADR-0044 §6). An unknown one reads as the standard part for the skin tone. */
    val hair: String,
    @ColumnInfo(name = "hair_color") val hairColor: String,
    val beard: String,
    val glasses: String,
    @ColumnInfo(name = "has_partner") val hasPartner: Boolean,
    /** The highest title held at the last deletion; `null` before any. */
    @ColumnInfo(name = "held_title_id") val heldTitleID: String?,
    /** The title whose card was closed last, or the one an Undo left; `null` until one is. */
    @ColumnInfo(name = "seen_title_id") val seenTitleID: String?,
)

/** One child, in the family or removed from it (ADR-0065 §4). */
@Entity(tableName = "child")
internal data class ChildRecord(
    @PrimaryKey val id: String,
    val name: String,
    /** `yyyy-MM-dd` on the Gregorian calendar; `null` while not born yet (ADR-0053 §1). */
    @ColumnInfo(name = "birth_day") val birthDay: String?,
    val gender: String,
    @ColumnInfo(name = "skin_tone") val skinTone: String,
    /** Place in the family, as the dad entered them; ties go by `id` (ADR-0065 §4). */
    val position: Int,
    @ColumnInfo(name = "is_removed") val isRemoved: Boolean,
    /** The look's raw values (ADR-0131 §2); `null`: not chosen. An unknown one reads as not chosen, and stays. */
    val hair: String?,
    @ColumnInfo(name = "hair_color") val hairColor: String?,
    val accessory: String?,
    val glasses: String?,
)

/** One entry; its photos are [EventPhotoRecord]s. No foreign key to `child`: a removed child's entries stay. */
@Entity(tableName = "event")
internal data class ProgressEventRecord(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "author_id") val authorID: String,
    /** `quest`, `boss` or `first`; another kind is kept, and left out of what the store reads as entries. */
    val kind: String,
    @ColumnInfo(name = "content_id") val contentID: String,
    @ColumnInfo(name = "child_id") val childID: String,
    /** The `Instant`, whole: its epoch second and its nanosecond, so it reads back as written and sorts as the date. */
    @ColumnInfo(name = "date_second") val dateSecond: Long,
    @ColumnInfo(name = "date_nano") val dateNano: Int,
    val note: String?,
)

/**
 * One photo of an entry, in the dad's order: `position` 0 is the cover (ADR-0042). A photo belongs to one entry, and
 * goes with it (ADR-0087 §8).
 */
@Entity(
    tableName = "event_photo",
    primaryKeys = ["event_id", "position"],
    foreignKeys = [
        ForeignKey(
            entity = ProgressEventRecord::class,
            parentColumns = ["id"],
            childColumns = ["event_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["photo_id"], unique = true)],
)
internal data class EventPhotoRecord(
    @ColumnInfo(name = "event_id") val eventID: String,
    val position: Int,
    @ColumnInfo(name = "photo_id") val photoID: String,
)

/** One wardrobe slot: `hidden` or `item:<gear id>`. An automatic slot has no row. */
@Entity(tableName = "outfit")
internal data class OutfitRecord(
    @PrimaryKey val skill: String,
    val choice: String,
)
