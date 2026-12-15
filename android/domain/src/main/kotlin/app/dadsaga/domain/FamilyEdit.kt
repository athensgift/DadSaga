package app.dadsaga.domain

import java.text.Normalizer
import java.util.UUID

/** A child's field a family edit can change (ADR-0065 §4). Not the order: "My family" never reorders. */
enum class ChildField {
    NAME,
    BIRTH_DAY,
    GENDER,
    SKIN_TONE,

    // The parts of the child's look (ADR-0131 §2).
    HAIR,
    HAIR_COLOR,
    ACCESSORY,
    GLASSES,
}

/**
 * A child the edit changes: [child] carries the id and the new values, and only [fields] are applied, so a field the
 * dad didn't touch keeps what is stored (a partner's change, or a value this version can't name, ADR-0065 §1).
 */
data class ChildEdit(
    val child: Child,
    val fields: Set<ChildField>,
) {
    /** [stored] with this edit's fields set on it. */
    fun appliedTo(stored: Child): Child =
        stored.copy(
            name = if (ChildField.NAME in fields) child.name else stored.name,
            birthDay = if (ChildField.BIRTH_DAY in fields) child.birthDay else stored.birthDay,
            gender = if (ChildField.GENDER in fields) child.gender else stored.gender,
            skinTone = if (ChildField.SKIN_TONE in fields) child.skinTone else stored.skinTone,
            look =
                ChildLook(
                    hair = if (ChildField.HAIR in fields) child.look.hair else stored.look.hair,
                    hairColor = if (ChildField.HAIR_COLOR in fields) child.look.hairColor else stored.look.hairColor,
                    accessory = if (ChildField.ACCESSORY in fields) child.look.accessory else stored.look.accessory,
                    glasses = if (ChildField.GLASSES in fields) child.look.glasses else stored.look.glasses,
                ),
        )
}

/** What "My family" changed since it opened, not the family as it stands (ADR-0065 §4). */
data class FamilyEdit(
    /** The children added, in the order added. */
    val added: List<Child> = emptyList(),
    val removedIDs: Set<UUID> = emptySet(),
    /** The children changed, in the editor's order. */
    val changed: List<ChildEdit> = emptyList(),
    /** The partner answer; `null` when unchanged. */
    val hasPartner: Boolean? = null,
) {
    val isEmpty: Boolean get() = added.isEmpty() && removedIDs.isEmpty() && changed.isEmpty() && hasPartner == null

    /**
     * [family] with this edit on it: removed ids gone, each change's fields set on a child still there (a change to a
     * child no longer there is ignored; of two changes to one child, the last), added children not already there
     * appended, the first of an id added twice. A child the edit doesn't name stays as it is.
     */
    fun appliedTo(family: List<Child>): List<Child> {
        // The last change of an id wins, as `associateBy` keeps the last.
        val changes = changed.associateBy { it.child.id }
        val result =
            family
                .filter { it.id !in removedIDs }
                .map { child -> changes[child.id]?.appliedTo(child) ?: child }
                .toMutableList()
        for (child in added) {
            if (result.none { it.id == child.id } && child.id !in removedIDs) result.add(child)
        }
        return result
    }

    companion object {
        /** The difference between what the editor [shown] and what it saves, [edited]. */
        fun of(
            shown: List<Child>,
            shownHasPartner: Boolean,
            edited: List<Child>,
            editedHasPartner: Boolean,
        ): FamilyEdit {
            // The first of a duplicated id, as Swift's `uniquingKeysWith: { first, _ in first }`; never `associateBy`,
            // which keeps the last.
            val shownByID = LinkedHashMap<UUID, Child>()
            shown.forEach { shownByID.putIfAbsent(it.id, it) }
            val editedIDs = edited.map { it.id }.toSet()
            return FamilyEdit(
                added = edited.filter { it.id !in shownByID },
                removedIDs = shown.map { it.id }.toSet() - editedIDs,
                changed =
                    edited.mapNotNull { child ->
                        shownByID[child.id]?.let { before -> changedFields(before, child) }
                    },
                hasPartner = editedHasPartner.takeUnless { it == shownHasPartner },
            )
        }

        /**
         * Swift's `==` on `String`: canonical equivalence, so a name as NFC and as NFD is one name and not a change
         * (contract/README.md, "Names"). Kotlin's `==` compares UTF-16 units. The JVM's Unicode tables may be older
         * than Swift's for scalars added lately; Greek and Latin names aren't among them.
         */
        private fun sameText(
            lhs: String,
            rhs: String,
        ): Boolean =
            lhs == rhs ||
                Normalizer.normalize(lhs, Normalizer.Form.NFD) == Normalizer.normalize(rhs, Normalizer.Form.NFD)

        private fun changedFields(
            before: Child,
            child: Child,
        ): ChildEdit? {
            val fields =
                buildSet {
                    if (!sameText(child.name, before.name)) add(ChildField.NAME)
                    if (child.birthDay != before.birthDay) add(ChildField.BIRTH_DAY)
                    if (child.gender != before.gender) add(ChildField.GENDER)
                    if (child.skinTone != before.skinTone) add(ChildField.SKIN_TONE)
                    if (child.look.hair != before.look.hair) add(ChildField.HAIR)
                    if (child.look.hairColor != before.look.hairColor) add(ChildField.HAIR_COLOR)
                    if (child.look.accessory != before.look.accessory) add(ChildField.ACCESSORY)
                    if (child.look.glasses != before.look.glasses) add(ChildField.GLASSES)
                }
            return if (fields.isEmpty()) null else ChildEdit(child, fields)
        }
    }
}
