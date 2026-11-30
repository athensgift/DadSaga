package app.dadsaga.data.persistence

import androidx.room3.withReadTransaction
import androidx.room3.withWriteTransaction
import app.dadsaga.application.ProfileEditError
import app.dadsaga.application.ProfileEditException
import app.dadsaga.application.ProfileRepository
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProfileRules
import app.dadsaga.domain.ProfileValidationError
import app.dadsaga.domain.ProfileValidationException
import app.dadsaga.domain.uuidString
import java.util.UUID

/**
 * [ProfileRepository] on the saga's database: every call one transaction, every check read inside it, against the
 * rows as stored (ADR-0068 §3, ADR-0088 §3). A row is updated only when a value in it differs. Made by [LocalStore].
 */
internal class RoomProfileRepository(
    private val connection: StoreConnection,
) : ProfileRepository {
    /** The family, and the children removed from it apart (ADR-0065 §4). */
    override suspend fun fetchProfile(): PlayerProfile? {
        val database = connection.database()
        return database.withReadTransaction { database.profileDao().readProfile()?.second }
    }

    /** Onboarding: one player per phone (ADR-0065 §5), then the family and the removed children, numbered in order. */
    override suspend fun create(profile: PlayerProfile) {
        val database = connection.database()
        val profiles = database.profileDao()
        database.withWriteTransaction {
            if (profiles.profile() != null) throw ProfileEditException(ProfileEditError.ProfileExists)
            profiles.insert(profileRecord(profile))
            profiles.insert(familyRows(profile))
        }
    }

    /**
     * Writes only what the edit names (ADR-0065 §1, §4): a row the edit doesn't name is never touched, and no child is
     * renumbered. The no-child check and the limit read the rows as this write leaves them, removed ones apart.
     */
    override suspend fun save(edit: FamilyEdit) {
        val database = connection.database()
        val profiles = database.profileDao()
        database.withWriteTransaction {
            val profile = profiles.profile() ?: throw ProfileEditException(ProfileEditError.NoProfile)
            edit.hasPartner?.let { if (it != profile.hasPartner) profiles.update(profile.copy(hasPartner = it)) }
            val stored = profiles.children().associateByTo(LinkedHashMap()) { it.id }
            profiles.markRemoved(edit, stored)
            // After the marks: a child removed before or by this edit is never changed.
            profiles.applyChanges(edit, stored)
            val added = profiles.addChildren(edit, stored)
            val family = stored.values.count { !it.isRemoved }
            if (family == 0) throw ProfileValidationException(ProfileValidationError.NoChildren)
            ProfileRules.checkSize(family, added)
        }
    }

    /** Sets only the hero fields the edit names. Never a child row, the partner answer or the kept titles. */
    override suspend fun save(edit: HeroEdit) {
        val database = connection.database()
        val profiles = database.profileDao()
        database.withWriteTransaction {
            val row = profiles.profile() ?: throw ProfileEditException(ProfileEditError.NoProfile)
            val changed = row.applying(edit)
            if (changed != row) profiles.update(changed)
        }
    }

    /**
     * Clears the mark only: the position stays, so the child comes back in their place. Bringing back is adding
     * (ADR-0065 §4): the limit is checked against the rows as stored (ADR-0068 §3).
     */
    override suspend fun bringBack(childID: UUID) {
        val database = connection.database()
        val profiles = database.profileDao()
        database.withWriteTransaction {
            val children = profiles.children()
            val row =
                children.firstOrNull { it.id == childID.uuidString }?.takeIf { it.isRemoved }
                    ?: throw ProfileEditException(ProfileEditError.NotRemoved)
            ProfileRules.checkSize(children.count { !it.isRemoved } + 1, 1)
            profiles.update(row.copy(isRemoved = false))
        }
    }

    /**
     * The child's row and every entry with them, whoever recorded it and whatever its kind, in one write; their photo
     * rows go by the cascade. Returns those entries' photo ids, for the caller to delete the files.
     */
    override suspend fun deleteForGood(childID: UUID): List<String> {
        val database = connection.database()
        val profiles = database.profileDao()
        val progress = database.progressDao()
        val photos = database.eventPhotoDao()
        val id = childID.uuidString
        return database.withWriteTransaction {
            profiles.child(id)?.takeIf { it.isRemoved } ?: throw ProfileEditException(ProfileEditError.NotRemoved)
            val photoIDs = photos.photoIDsOfChild(id)
            progress.deleteEventsOf(id)
            profiles.deleteChild(id)
            photoIDs
        }
    }

    private suspend fun ProfileDao.markRemoved(
        edit: FamilyEdit,
        stored: MutableMap<String, ChildRecord>,
    ) {
        for (id in edit.removedIDs) {
            val row = stored[id.uuidString]
            if (row != null && !row.isRemoved) {
                val marked = row.copy(isRemoved = true)
                update(marked)
                stored[row.id] = marked
            }
        }
    }

    /** Of two changes to one child, the last; a removed child is never changed. */
    private suspend fun ProfileDao.applyChanges(
        edit: FamilyEdit,
        stored: MutableMap<String, ChildRecord>,
    ) {
        for (change in edit.changed) {
            val row = stored[change.child.id.uuidString]?.takeUnless { it.isRemoved } ?: continue
            val changed = row.applying(change)
            if (changed != row) {
                update(changed)
                stored[row.id] = changed
            }
        }
    }

    /**
     * Each added child not stored and not removed by the edit, after every stored row, removed ones too. Returns how
     * many were added.
     */
    private suspend fun ProfileDao.addChildren(
        edit: FamilyEdit,
        stored: MutableMap<String, ChildRecord>,
    ): Int {
        var next = (stored.values.maxOfOrNull { it.position } ?: -1) + 1
        var added = 0
        for (child in edit.added) {
            if (child.id.uuidString in stored || child.id in edit.removedIDs) continue
            val row = childRecord(child, next++, isRemoved = false)
            insert(row)
            stored[row.id] = row
            added++
        }
        return added
    }
}
