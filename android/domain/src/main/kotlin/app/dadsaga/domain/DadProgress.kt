package app.dadsaga.domain

import java.time.Instant
import java.util.UUID

/**
 * One parent's progress, from their own entries only. Pure and deterministic.
 *
 * XP, skills, cards done, bosses and quests are a parent's own (ADR-0065 §3.1, §3.3): a partner's entry never adds to
 * them or takes from them. Built only for this phone's player, never for another author (§3.5), so [of] takes a
 * [PlayerProfile] and nothing takes a bare author id. What happened with a child is kept per child: each child has
 * their own first fever and their own bosses. The firsts the family captured, whoever captured them, are
 * [FamilyMoments]. A removed child's entries still count for their author (ADR-0065 §4): the profile's children are
 * never read.
 *
 * Sums are `Math.addExact`, as Swift's `+` on its 64-bit `Int` traps: past `Int.MAX_VALUE` it throws, never wrapping
 * to a lower total.
 */
@ConsistentCopyVisibility
data class DadProgress private constructor(
    val totalXP: Int,
    /** Every counted entry of his: a quest every time, a boss or a first once per child (ADR-0055 §1). */
    val cardsDone: Int,
    /** A key only for a skill a counted quest or boss gave XP: never a 0. */
    val skillXP: Map<Skill, Int>,
    private val bossesByChild: Map<UUID, Set<String>>,
    private val questsByChild: Map<UUID, Map<String, Int>>,
    private val journalByChild: Map<UUID, Map<ProgressEvent.Kind, JournalEntry>>,
) {
    /** Every boss he defeated, with any child. */
    val allDefeatedBossIDs: Set<String> get() = bossesByChild.values.flatMapTo(HashSet()) { it }

    /** The newest note or photo he left on this card with this child, if any ("last time you wrote…"). */
    fun lastJournal(
        kind: ProgressEvent.Kind,
        childID: UUID,
    ): JournalEntry? = journalByChild[childID]?.get(kind)

    fun defeatedBossIDs(childID: UUID): Set<String> = bossesByChild[childID] ?: emptySet()

    /** How many times he has completed each quest with this child. */
    fun questCompletions(childID: UUID): Map<String, Int> = questsByChild[childID] ?: emptyMap()

    /**
     * How far he got in one world with this child. An evergreen quest or boss counts only in its home world. Every
     * boss beaten counts, whoever it is for now, and so does a retired quest he did (ADR-0053 §4, §6).
     */
    fun progress(
        world: World,
        catalog: ContentCatalog,
        childID: UUID,
    ): WorldProgress {
        val completions = questCompletions(childID)
        val defeated = defeatedBossIDs(childID)
        return WorldProgress(
            questsDone = catalog.quests.count { it.worldID == world.id && (completions[it.id] ?: 0) > 0 },
            bossesDone = catalog.bosses.count { it.worldID == world.id && it.id in defeated },
        )
    }

    companion object {
        /** No progress: before there is a player. */
        val NONE: DadProgress = counted(emptyList())

        /**
         * Counts [player]'s entries in [events] as the timeline counts them (see [Timeline]): unknown content is
         * ignored, bosses and firsts count once per child, quests are repeatable. Every other author's entry is left
         * out.
         */
        fun of(
            player: PlayerProfile,
            events: List<ProgressEvent>,
            catalog: ContentCatalog,
        ): DadProgress = counted(Timeline.countedEntries(events.filter { it.authorID == player.id }, catalog))

        private fun counted(entries: List<TimelineEntry>): DadProgress {
            var total = 0
            val skills = LinkedHashMap<Skill, Int>()
            val bossesByChild = HashMap<UUID, MutableSet<String>>()
            val questsByChild = HashMap<UUID, MutableMap<String, Int>>()
            val journalByChild = HashMap<UUID, MutableMap<ProgressEvent.Kind, JournalEntry>>()

            for (entry in entries) {
                total = Math.addExact(total, entry.xp)
                val eventKind: ProgressEvent.Kind =
                    when (val kind = entry.kind) {
                        is TimelineEntry.Kind.Quest -> {
                            skills[kind.quest.skill] = Math.addExact(skills[kind.quest.skill] ?: 0, kind.quest.xp)
                            val quests = questsByChild.getOrPut(entry.childID) { HashMap() }
                            quests[kind.quest.id] = Math.addExact(quests[kind.quest.id] ?: 0, 1)
                            ProgressEvent.Kind.Quest(kind.quest.id)
                        }

                        is TimelineEntry.Kind.Boss -> {
                            skills[kind.boss.skill] = Math.addExact(skills[kind.boss.skill] ?: 0, kind.boss.xp)
                            bossesByChild.getOrPut(entry.childID) { HashSet() }.add(kind.boss.id)
                            ProgressEvent.Kind.Boss(kind.boss.id)
                        }

                        is TimelineEntry.Kind.First -> {
                            ProgressEvent.Kind.First(kind.first.id)
                        }
                    }
                // The last counted entry with something wins: a note of "" or of a space is something.
                if (entry.note != null || entry.photoIDs.isNotEmpty()) {
                    journalByChild.getOrPut(entry.childID) { HashMap() }[eventKind] =
                        JournalEntry(entry.id, entry.date, entry.note, entry.photoIDs)
                }
            }

            return DadProgress(
                totalXP = total,
                cardsDone = entries.size,
                skillXP = skills.toMap(),
                bossesByChild = bossesByChild.mapValues { it.value.toSet() },
                questsByChild = questsByChild.mapValues { it.value.toMap() },
                journalByChild = journalByChild.mapValues { it.value.toMap() },
            )
        }
    }
}

/** Quests done at least once and bosses beaten in one world, with one child. */
data class WorldProgress(
    val questsDone: Int,
    val bossesDone: Int,
)

/** What the dad wrote or photographed when he completed something: a note, photos, or both. */
data class JournalEntry(
    val eventID: UUID,
    val date: Instant,
    val note: String?,
    /** In the dad's order; the first is the cover. */
    val photoIDs: List<String>,
) {
    val coverPhotoID: String? get() = photoIDs.firstOrNull()
}
