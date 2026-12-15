package app.dadsaga.data.persistence

import app.dadsaga.application.day
import app.dadsaga.application.testDad
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.Gender
import app.dadsaga.domain.HeroEdit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProfileValidationError
import app.dadsaga.domain.ProfileValidationException
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Instant

/**
 * The Swift core's `ChangedColumnsTests` at row level (ADR-0065 §1, §4; ADR-0088 §3): a write touches only the rows
 * whose values move, and a write of equal values runs no statement. Room writes whole rows, so Swift's name and
 * birth-day column lists have no twin here; its beard test is one at row level.
 */
class ChangedColumnsTests {
    @TempDir
    lateinit var directory: File

    private val file: File get() = storeFile(directory)

    private val now = Instant.ofEpochSecond(1_750_000_000)
    private val lena = Child(name = "Λένα", birthDay = day(2025, 6, 2), gender = Gender.GIRL, skinTone = SkinTone.LIGHT)
    private val nikos = Child(name = "Νίκος", birthDay = null)
    private val look =
        DadAppearance(
            hair = DadAppearance.Hair.CURLY,
            hairColor = DadAppearance.HairColor.BLACK,
            beard = DadAppearance.Beard.FULL,
            glasses = DadAppearance.Glasses.HEROS,
        )

    private val childUpdate = listOf(RowWrite("child", "update"))

    /** A store on disk with the dad, Λένα and Νίκος, and one entry of his with Λένα, with a photo. */
    private suspend fun onboarded(): Pair<TestStore, ProgressEvent> {
        val test = TestStore(file)
        test.store.profiles.create(
            PlayerProfile(
                id = testDad,
                children = listOf(lena, nikos),
                heroClassID = "h-cool",
                dadSkinTone = SkinTone.MEDIUM,
                dadAppearance = look,
            ),
        )
        val entry =
            ProgressEvent(
                authorID = testDad,
                kind = ProgressEvent.Kind.Quest("q1"),
                childID = lena.id,
                date = now,
                note = "πρώτο",
                photoIDs = listOf("a"),
            )
        test.store.progress.add(entry)
        return test to entry
    }

    /** A store seeded with [children] in the family and [removed] after them, as a copy would leave it. */
    private suspend fun seeded(
        children: List<Child>,
        removed: List<Child>,
    ): TestStore =
        TestStore(file).also {
            it.store.profiles.create(
                PlayerProfile(id = testDad, children = children, heroClassID = "h-cool", removedChildren = removed),
            )
        }

    @Test
    fun `given two children, when one is added or one removed, then only that row is written and none renumbered`() =
        runTest {
            val (test, _) = onboarded()
            val positions = raw(file) { it.childPositions() }

            val added =
                test.writes {
                    test.store.profiles.save(
                        FamilyEdit(added = listOf(Child(name = "Ίρις", birthDay = null))),
                    )
                }
            val removed = test.writes { test.store.profiles.save(FamilyEdit(removedIDs = setOf(lena.id))) }

            assertEquals(listOf(RowWrite("child", "insert")), added)
            assertEquals(childUpdate, removed)
            assertEquals(
                listOf("Νίκος", "Ίρις"),
                test.store.profiles
                    .fetchProfile()
                    ?.children
                    ?.map { it.name },
            )
            assertEquals(positions, raw(file) { it.childPositions() }.filterKeys { it in positions })
        }

    @Test
    fun `given a child renamed and removed in one edit, when saved, then the row is only marked and keeps its name`() =
        runTest {
            val (test, _) = onboarded()
            val renamed = lena.copy(name = "Ελένη")

            val written =
                test.writes {
                    test.store.profiles.save(
                        FamilyEdit(
                            removedIDs = setOf(lena.id),
                            changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME))),
                        ),
                    )
                }

            assertEquals(childUpdate, written)
            assertEquals(
                listOf(lena.name),
                test.store.profiles
                    .fetchProfile()
                    ?.removedChildren
                    ?.map { it.name },
            )
            // Removed again: the mark is already set, so nothing is written.
            assertEquals(
                emptyList<RowWrite>(),
                test.writes { test.store.profiles.save(FamilyEdit(removedIDs = setOf(lena.id))) },
            )
        }

    @Test
    fun `given a removed child, when brought back, then one update writes only the mark`() =
        runTest {
            val (test, _) = onboarded()
            test.store.profiles.save(FamilyEdit(removedIDs = setOf(lena.id)))

            val written = test.writes { test.store.profiles.bringBack(lena.id) }

            assertEquals(childUpdate, written)
            assertEquals(
                listOf(lena.id, nikos.id),
                test.store.profiles
                    .fetchProfile()
                    ?.children
                    ?.map { it.id },
            )
        }

    @Test
    fun `given a removed child with an entry, when deleted for good, then one write deletes the child and the entry`() =
        runTest {
            val (test, entry) = onboarded()
            test.store.progress.add(
                ProgressEvent(
                    authorID = testDad,
                    kind = ProgressEvent.Kind.Quest("q2"),
                    childID = nikos.id,
                    date = now,
                ),
            )
            test.store.profiles.save(FamilyEdit(removedIDs = setOf(lena.id)))

            var photoIDs = emptyList<String>()
            val written = test.writes { photoIDs = test.store.profiles.deleteForGood(lena.id) }

            // Swift's one child and one entry; the entry's one photo row goes with it.
            assertEquals(
                listOf(RowWrite("child", "delete"), RowWrite("event", "delete"), RowWrite("event_photo", "delete")),
                written.sortedBy { it.table },
            )
            assertEquals(entry.photoIDs, photoIDs)
            assertEquals(
                listOf(nikos.id),
                test.store.profiles
                    .fetchProfile()
                    ?.children
                    ?.map { it.id },
            )
            assertEquals(
                listOf(nikos.id),
                test.store.progress
                    .fetchEvents()
                    .map { it.childID },
            )
        }

    /** Swift's `beardListsOnlyTheBeard` at row level: one profile row, the partner answer and the titles kept. */
    @Test
    fun `given the dad's look, when only the beard changes, then one update of the profile row and nothing else`() =
        runTest {
            val (test, _) = onboarded()
            test.store.profiles.save(FamilyEdit(hasPartner = false))
            test.store.standing.keep("t1", threeTitles)

            val written = test.writes { test.store.profiles.save(HeroEdit(beard = DadAppearance.Beard.SHORT)) }

            assertEquals(listOf(RowWrite("profile", "update")), written)
            val profile = test.store.profiles.fetchProfile()
            assertEquals(look.copy(beard = DadAppearance.Beard.SHORT), profile?.dadAppearance)
            assertEquals(false, profile?.hasPartner)
            assertEquals(
                "t1",
                test.store.standing
                    .fetchKept()
                    .titleID,
            )
        }

    /** Swift's column list of each part, at row level: the part named is written, set or cleared, and no other. */
    @Test
    fun `given a child's look, when one part is set or cleared, then one update writes it and the others stay`() =
        runTest {
            val (test, _) = onboarded()
            val chosen =
                ChildLook(
                    ChildLook.Hair.LONG,
                    ChildLook.HairColor.RED,
                    ChildLook.Accessory.OFF,
                    ChildLook.Glasses.ROUND,
                )

            suspend fun save(
                look: ChildLook,
                field: ChildField,
            ) = test.writes {
                test.store.profiles.save(
                    FamilyEdit(changed = listOf(ChildEdit(lena.copy(look = look), setOf(field)))),
                )
            }

            suspend fun stored() =
                test.store.profiles
                    .fetchProfile()
                    ?.children
                    ?.map { it.look }

            var expected = ChildLook()
            val parts =
                listOf<Pair<ChildField, (ChildLook, ChildLook) -> ChildLook>>(
                    ChildField.HAIR to { look, from -> look.copy(hair = from.hair) },
                    ChildField.HAIR_COLOR to { look, from -> look.copy(hairColor = from.hairColor) },
                    ChildField.ACCESSORY to { look, from -> look.copy(accessory = from.accessory) },
                    ChildField.GLASSES to { look, from -> look.copy(glasses = from.glasses) },
                )
            for (target in listOf(chosen, ChildLook())) {
                for ((field, taking) in parts) {
                    assertEquals(childUpdate, save(target, field), "$field")
                    expected = taking(expected, target)
                    assertEquals(listOf(expected, ChildLook()), stored(), "$field")
                }
            }
        }

    @Test
    fun `given an entry, when its photos change, then only its photo rows are written`() =
        runTest {
            val (test, entry) = onboarded()
            val changed = entry.copy(photoIDs = listOf("a", "b"))

            val written = test.writes { test.store.progress.update(changed) }

            assertTrue(written.isNotEmpty())
            assertTrue(written.all { it.table == "event_photo" }) { "$written" }
            assertEquals(
                listOf("a", "b"),
                test.store.progress
                    .fetchEvents()
                    .single()
                    .photoIDs,
            )
        }

    @Test
    fun `given stored values, when a family, hero, entry, outfit or title write sets them again, nothing is written`() =
        runTest {
            val (test, entry) = onboarded()
            val store = test.store
            store.outfit.setChoice(OutfitChoice.Hidden, Skill.CARE)
            store.standing.keep("t1", threeTitles)
            store.standing.markSeen("t1")

            val written =
                test.writes {
                    store.profiles.save(
                        FamilyEdit(
                            changed = listOf(ChildEdit(lena, ChildField.entries.toSet())),
                            hasPartner = true,
                        ),
                    )
                    store.profiles.save(FamilyEdit(added = listOf(nikos)))
                    store.profiles.save(
                        HeroEdit(
                            heroClassID = "h-cool",
                            dadSkinTone = SkinTone.MEDIUM,
                            hair = look.hair,
                            hairColor = look.hairColor,
                            beard = look.beard,
                            glasses = look.glasses,
                        ),
                    )
                    store.progress.update(entry)
                    store.outfit.setChoice(OutfitChoice.Hidden, Skill.CARE)
                    store.standing.keep("t1", threeTitles)
                    store.standing.markSeen("t1")
                }

            assertEquals(emptyList<RowWrite>(), written)
        }

    @Test
    fun `given a rename saved meanwhile, when a stale edit changes the tone, then the rename stays, the tone is new`() =
        runTest {
            val (test, _) = onboarded()
            test.store.profiles.save(
                FamilyEdit(changed = listOf(ChildEdit(lena.copy(name = "Ελένη"), setOf(ChildField.NAME)))),
            )
            // Opened before the rename: still shows the old name.
            val stale = lena.copy(skinTone = SkinTone.DARK)

            val written =
                test.writes {
                    test.store.profiles.save(
                        FamilyEdit(changed = listOf(ChildEdit(stale, setOf(ChildField.SKIN_TONE)))),
                    )
                }

            assertEquals(childUpdate, written)
            val child =
                test.store.profiles
                    .fetchProfile()
                    ?.children
                    ?.first()
            assertEquals("Ελένη", child?.name)
            assertEquals(SkinTone.DARK, child?.skinTone)
        }

    @Test
    fun `given a removed child after the family, when a child is added, then it goes after the removed row`() =
        runTest {
            val test = seeded(listOf(lena, nikos), listOf(Child(name = "Ίρις", birthDay = null)))
            val positions = raw(file) { it.childPositions() }

            test.store.profiles.save(FamilyEdit(added = listOf(Child(name = "Άρης", birthDay = null))))

            val after = raw(file) { it.childPositions() }
            assertEquals(positions.values.max() + 1, after["Άρης"])
            assertEquals(after.size, after.values.toSet().size)
        }

    @Test
    fun `given an entry with Λένα, when it is updated naming another child, then it stays Λένα's`() =
        runTest {
            val (test, entry) = onboarded()

            test.store.progress.update(entry.copy(childID = nikos.id, note = "άλλο"))

            val stored =
                test.store.progress
                    .fetchEvents()
                    .first { it.id == entry.id }
            assertEquals(lena.id, stored.childID)
            assertEquals("άλλο", stored.note)
        }

    @Test
    fun `given a removed child, when an edit re-adds them and removes the last, then noChildren, nothing written`() =
        runTest {
            val iris = Child(name = "Ίρις", birthDay = null)
            val test = seeded(listOf(lena), listOf(iris))

            val written =
                test.writes {
                    val thrown =
                        assertThrows<ProfileValidationException> {
                            test.store.profiles.save(FamilyEdit(added = listOf(iris), removedIDs = setOf(lena.id)))
                        }
                    assertEquals(ProfileValidationError.NoChildren, thrown.error)
                }

            assertEquals(emptyList<RowWrite>(), written)
            assertEquals(
                listOf(lena),
                test.store.profiles
                    .fetchProfile()
                    ?.children,
            )
        }

    @Test
    fun `given four in the family and one removed, when bringing them back or adding a fifth, then both are refused`() =
        runTest {
            val (test, _) = onboarded()
            val profiles = test.store.profiles
            val iris = Child(name = "Ίρις", birthDay = null)
            profiles.save(FamilyEdit(added = listOf(iris)))
            profiles.save(FamilyEdit(removedIDs = setOf(iris.id)))
            profiles.save(FamilyEdit(added = listOf("Άρης", "Μαρία").map { Child(name = it, birthDay = null) }))

            val written =
                test.writes {
                    val bringBack = assertThrows<ProfileValidationException> { profiles.bringBack(iris.id) }
                    val add =
                        assertThrows<ProfileValidationException> {
                            profiles.save(FamilyEdit(added = listOf(Child(name = "Γιάννης", birthDay = null))))
                        }
                    assertEquals(ProfileValidationError.TooManyChildren, bringBack.error)
                    assertEquals(ProfileValidationError.TooManyChildren, add.error)
                }

            assertEquals(emptyList<RowWrite>(), written)
            val profile = checkNotNull(profiles.fetchProfile())
            assertEquals(4, profile.children.size)
            assertEquals(listOf(iris), profile.removedChildren)
        }

    @Test
    fun `given five in the family, when one is renamed or removed, then it saves, but adding or bringing back not`() =
        runTest {
            val five = (1..5).map { Child(name = "Παιδί $it", birthDay = null) }
            val iris = Child(name = "Ίρις", birthDay = null)
            val profiles = seeded(five, listOf(iris)).store.profiles

            profiles.save(
                FamilyEdit(
                    removedIDs = setOf(five[4].id),
                    changed = listOf(ChildEdit(five[0].copy(name = "Ελένη"), setOf(ChildField.NAME))),
                ),
            )
            val refused = assertThrows<ProfileValidationException> { profiles.bringBack(iris.id) }
            profiles.save(FamilyEdit(removedIDs = setOf(five[3].id)))
            profiles.bringBack(iris.id)

            assertEquals(ProfileValidationError.TooManyChildren, refused.error)
            assertEquals(
                listOf("Ελένη", "Παιδί 2", "Παιδί 3", "Ίρις"),
                profiles.fetchProfile()?.children?.map { it.name },
            )
        }

    @Test
    fun `given two children, when an edit adds and removes the same new id, then nothing is added`() =
        runTest {
            val (test, _) = onboarded()
            val other = Child(name = "Άρης", birthDay = null)

            test.store.profiles.save(FamilyEdit(added = listOf(other), removedIDs = setOf(other.id)))

            assertEquals(
                listOf(lena, nikos),
                test.store.profiles
                    .fetchProfile()
                    ?.children,
            )
        }

    /**
     * Kotlin only: the no-child check reads the rows in the edit's own transaction (ADR-0068 §3), so two edits at once
     * can't each leave the other's child as the last one and both remove it.
     */
    @Test
    fun `given two children, when two edits each remove one at once, then one is refused and a child stays`() =
        runTest {
            repeat(RACES) { race ->
                val test = TestStore(directory.resolve("race$race/${LocalStore.FILE_NAME}"))
                val profiles = test.store.profiles
                profiles.create(PlayerProfile(id = testDad, children = listOf(lena, nikos), heroClassID = "h-cool"))

                val first =
                    async(
                        Dispatchers.Default,
                    ) { runCatching { profiles.save(FamilyEdit(removedIDs = setOf(lena.id))) } }
                val second =
                    async(
                        Dispatchers.Default,
                    ) { runCatching { profiles.save(FamilyEdit(removedIDs = setOf(nikos.id))) } }
                val results = listOf(first.await(), second.await())

                assertEquals(1, results.count { it.isSuccess })
                val refused = results.single { it.isFailure }.exceptionOrNull()
                assertEquals(ProfileValidationError.NoChildren, (refused as ProfileValidationException).error)
                assertEquals(1, profiles.fetchProfile()?.children?.size)
                test.connection.database().close()
            }
        }

    private companion object {
        /**
         * Enough runs that a check read before the write, with a `yield` between them, fails at least once (checked,
         * ADR-0088's verification).
         */
        const val RACES = 50
    }
}
