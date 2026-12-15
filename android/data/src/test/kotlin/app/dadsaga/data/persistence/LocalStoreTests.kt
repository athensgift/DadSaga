package app.dadsaga.data.persistence

import app.dadsaga.application.ProfileEditError
import app.dadsaga.application.ProfileEditException
import app.dadsaga.application.ProgressError
import app.dadsaga.application.ProgressException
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
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone
import app.dadsaga.domain.uuidString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Instant
import java.util.UUID

/** The Swift core's `LocalStoreTests`, over the saga's database on a real file (ADR-0088). */
class LocalStoreTests {
    @TempDir
    lateinit var directory: File

    private val file: File get() = storeFile(directory)

    private fun store() = LocalStore.at(file)

    private val birth = Instant.ofEpochSecond(1_000_000)
    private val birthDay = day(2025, 3, 15)

    private fun entry(
        kind: ProgressEvent.Kind,
        childID: UUID = UUID.randomUUID(),
        date: Instant = birth,
        authorID: UUID = testDad,
        note: String? = null,
        photoIDs: List<String> = emptyList(),
    ) = ProgressEvent(
        authorID = authorID,
        kind = kind,
        childID = childID,
        date = date,
        note = note,
        photoIDs = photoIDs,
    )

    @Test
    fun `given an empty store, when fetching, then there is no profile`() =
        runTest {
            assertNull(store().profiles.fetchProfile())
        }

    @Test
    fun `given a saved profile, when fetching, then the same profile is returned`() =
        runTest {
            val sut = store().profiles
            val profile =
                PlayerProfile(
                    id = testDad,
                    children =
                        listOf(
                            Child(name = "Νίκος", birthDay = birthDay, gender = Gender.BOY, skinTone = SkinTone.MEDIUM),
                            Child(
                                name = "Άννα",
                                birthDay = day(2025, 3, 14),
                                gender = Gender.GIRL,
                                skinTone = SkinTone.DARK,
                            ),
                        ),
                    heroClassID = "h-cool",
                    dadSkinTone = SkinTone.MEDIUM_DARK,
                    dadAppearance =
                        DadAppearance(
                            hair = DadAppearance.Hair.LONG,
                            hairColor = DadAppearance.HairColor.RED,
                            beard = DadAppearance.Beard.SHORT,
                            glasses = DadAppearance.Glasses.ROUND_UNDER_HEROS,
                        ),
                )

            sut.create(profile)

            assertEquals(profile, sut.fetchProfile())
        }

    @Test
    fun `given a stored profile, when onboarding creates another, then it throws profileExists and the first stays`() =
        runTest {
            val sut = store().profiles
            val first =
                PlayerProfile(
                    id = testDad,
                    children =
                        listOf(
                            Child(name = "Νίκος", birthDay = birthDay),
                            Child(name = "Μαρία", birthDay = birthDay),
                        ),
                    heroClassID = "h-cool",
                )
            sut.create(first)

            val thrown =
                assertThrows<ProfileEditException> {
                    sut.create(
                        PlayerProfile(
                            id = UUID.randomUUID(),
                            children = listOf(Child(name = "Άννα", birthDay = birthDay)),
                            heroClassID = "h-smart",
                        ),
                    )
                }

            assertEquals(ProfileEditError.ProfileExists, thrown.error)
            assertEquals(first, sut.fetchProfile())
        }

    @Test
    fun `given no profile, when a family or hero edit saves, then it throws noProfile and nothing is stored`() =
        runTest {
            val sut = store().profiles

            val family =
                assertThrows<ProfileEditException> {
                    sut.save(FamilyEdit(added = listOf(Child(name = "Άννα", birthDay = null))))
                }
            val hero = assertThrows<ProfileEditException> { sut.save(HeroEdit(beard = DadAppearance.Beard.FULL)) }

            assertEquals(ProfileEditError.NoProfile, family.error)
            assertEquals(ProfileEditError.NoProfile, hero.error)
            assertNull(sut.fetchProfile())
        }

    @Test
    fun `given an editor opened before another edit added and renamed a child, when it saves, then all of it stays`() =
        runTest {
            val sut = store().profiles
            val anna = Child(name = "Άννα", birthDay = birthDay)
            sut.create(PlayerProfile(id = testDad, children = listOf(anna), heroClassID = "h-cool"))
            // Opened now: shows [Άννα].
            val shown = listOf(anna)
            val renamed = anna.copy(name = "Αννούλα")
            val giorgos = Child(name = "Γιώργος", birthDay = null)
            sut.save(
                FamilyEdit(added = listOf(giorgos), changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME)))),
            )

            val vasilis = Child(name = "Βασίλης", birthDay = null)
            sut.save(FamilyEdit.of(shown, true, listOf(anna, vasilis), true))

            assertEquals(listOf("Αννούλα", "Γιώργος", "Βασίλης"), sut.fetchProfile()?.children?.map { it.name })
        }

    @Test
    fun `given a profile, events and wardrobe choices, when erasing the saga, then all of them read back empty`() =
        runTest {
            val store = store()
            store.profiles.create(
                PlayerProfile(
                    id = testDad,
                    children = listOf(Child(name = "Νίκος", birthDay = birthDay)),
                    heroClassID = "h-cool",
                ),
            )
            store.progress.add(entry(ProgressEvent.Kind.First("f1"), photoIDs = listOf("p1")))
            store.outfit.setChoice(OutfitChoice.Hidden, Skill.CARE)

            store.wholeSaga.eraseAll()

            assertNull(store.profiles.fetchProfile())
            assertTrue(store.progress.fetchEvents().isEmpty())
            assertTrue(store.progress.referencedPhotoIDs().isEmpty())
            assertEquals(Outfit(), store.outfit.fetchOutfit())
        }

    @Test
    fun `given a dad who chose a look, when starting over and onboarding again, then the new dad has the standard`() =
        runTest {
            val store = store()
            store.profiles.create(
                PlayerProfile(
                    id = testDad,
                    children = listOf(Child(name = "Νίκος", birthDay = birthDay)),
                    heroClassID = "h-cool",
                    dadAppearance = DadAppearance(hair = DadAppearance.Hair.SHAVED, beard = DadAppearance.Beard.NONE),
                ),
            )

            store.wholeSaga.eraseAll()
            store.profiles.create(
                PlayerProfile(
                    id = testDad,
                    children = listOf(Child(name = "Άννα", birthDay = birthDay)),
                    heroClassID = "h-cool",
                ),
            )

            assertEquals(DadAppearance.standard(SkinTone.MEDIUM_LIGHT), store.profiles.fetchProfile()?.dadAppearance)
        }

    @Test
    fun `given a stored look part this version doesn't know, when reading, then that part is the standard one`() {
        val record =
            ProfileRecord(
                id = testDad.uuidString,
                heroClassID = "h-cool",
                skinTone = "dark",
                hair = "mohawk",
                hairColor = "grey",
                beard = "braided",
                glasses = "round",
                hasPartner = true,
                heldTitleID = null,
                seenTitleID = null,
            )

        val look = record.toDomain(emptyList(), emptyList()).dadAppearance

        assertEquals(
            DadAppearance(
                hair = DadAppearance.Hair.SHORT,
                hairColor = DadAppearance.HairColor.GREY,
                beard = DadAppearance.Beard.FULL,
                glasses = DadAppearance.Glasses.ROUND_UNDER_HEROS,
            ),
            look,
        )
    }

    /** A part this version can't name is not chosen, and a save of another field leaves it as stored (ADR-0131 §4). */
    @Test
    fun `given a child's look this version doesn't know, when renamed, then it reads as not chosen and stays stored`() =
        runTest {
            val look =
                ChildLook(
                    ChildLook.Hair.BRAIDS,
                    ChildLook.HairColor.DARK_BLOND,
                    ChildLook.Accessory.OFF,
                    ChildLook.Glasses.SQUARE,
                )
            val anna = Child(name = "Άννα", birthDay = birthDay, look = look)
            store().profiles.create(PlayerProfile(id = testDad, children = listOf(anna), heroClassID = "h-cool"))
            assertEquals(listOf(anna), store().profiles.fetchProfile()?.children)
            val file = storeFile(directory)
            raw(file) { it.run("UPDATE child SET hair = 'mohawk', accessory = 'crown'") }

            val renamed = anna.copy(name = "Αννούλα")
            store().profiles.save(FamilyEdit(changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME)))))

            val read = store().profiles.fetchProfile()?.children
            assertEquals(listOf(renamed.copy(look = look.copy(hair = null, accessory = null))), read)
            val kept = "SELECT COUNT(*) FROM child WHERE hair = 'mohawk' AND accessory = 'crown'"
            assertEquals(1L, raw(file) { it.long(kept) })
        }

    @Test
    fun `given stored events, when fetching, then they come back oldest first with their ids and kinds`() =
        runTest {
            val sut = store().progress
            val later =
                entry(
                    ProgressEvent.Kind.First("f1"),
                    authorID = UUID.randomUUID(),
                    date = birth.plusSeconds(60),
                    note = "Γέλασε",
                )
            val earlier = entry(ProgressEvent.Kind.Quest("q1"))

            sut.add(later)
            sut.add(earlier)

            assertEquals(listOf(earlier, later), sut.fetchEvents())
        }

    @Test
    fun `given a stored entry, when it is updated with another author, then the stored author stays`() =
        runTest {
            val sut = store().progress
            val stored = entry(ProgressEvent.Kind.First("f1"))
            sut.add(stored)

            sut.update(stored.copy(authorID = UUID.randomUUID(), note = "μετά"))

            val read = sut.fetchEvents().single()
            assertEquals(testDad, read.authorID)
            assertEquals("μετά", read.note)
        }

    @Test
    fun `given a stored moment, when updating then deleting it, then the changes are stored and other events stay`() =
        runTest {
            val sut = store().progress
            val quest = entry(ProgressEvent.Kind.Quest("q1"))
            val moment = entry(ProgressEvent.Kind.First("f1"), note = "πριν", photoIDs = listOf("p1"))
            sut.add(quest)
            sut.add(moment)

            val changed = moment.copy(date = birth.plusSeconds(60), note = "μετά", photoIDs = listOf("p2", "p1"))
            sut.update(changed)
            assertEquals(listOf(quest, changed), sut.fetchEvents())

            sut.delete(moment.id)
            assertEquals(listOf(quest), sut.fetchEvents())
            assertTrue(sut.referencedPhotoIDs().isEmpty())
        }

    @Test
    fun `given wardrobe choices, when setting slots one by one, then each keeps the others`() =
        runTest {
            val sut = store().outfit

            sut.setChoice(OutfitChoice.Item("g-burp-cloth"), Skill.CARE)
            val outfit = sut.setChoice(OutfitChoice.Hidden, Skill.PLAY)
            assertEquals(
                Outfit(mapOf(Skill.CARE to OutfitChoice.Item("g-burp-cloth"), Skill.PLAY to OutfitChoice.Hidden)),
                outfit,
            )
            assertEquals(outfit, sut.fetchOutfit())

            assertEquals(
                Outfit(mapOf(Skill.PLAY to OutfitChoice.Hidden)),
                sut.setChoice(OutfitChoice.Automatic, Skill.CARE),
            )
        }

    @Test
    fun `given a stored choice, when it changes and then goes automatic, then the store holds one row, then none`() =
        runTest {
            val sut = store().outfit

            fun rows() = raw(file) { it.long("SELECT COUNT(*) FROM outfit") }

            sut.setChoice(OutfitChoice.Hidden, Skill.CARE)
            val changed = sut.setChoice(OutfitChoice.Item("g-burp-cloth"), Skill.CARE)
            assertEquals(Outfit(mapOf(Skill.CARE to OutfitChoice.Item("g-burp-cloth"))), changed)
            assertEquals(1L, rows())

            assertEquals(Outfit(), sut.setChoice(OutfitChoice.Automatic, Skill.CARE))
            assertEquals(0L, rows())
            assertEquals(Outfit(), store().outfit.fetchOutfit())
        }

    @Test
    fun `given two slots changed at the same moment, when both run, then both choices are kept`() =
        runTest {
            val sut = store().outfit

            val care = async(Dispatchers.Default) { sut.setChoice(OutfitChoice.Hidden, Skill.CARE) }
            val play = async(Dispatchers.Default) { sut.setChoice(OutfitChoice.Item("g-duck"), Skill.PLAY) }
            care.await()
            play.await()

            assertEquals(
                Outfit(mapOf(Skill.CARE to OutfitChoice.Hidden, Skill.PLAY to OutfitChoice.Item("g-duck"))),
                sut.fetchOutfit(),
            )
        }

    @Test
    fun `given stored choice text, when decoding, then known values map and unknown ones are ignored`() {
        assertEquals(OutfitChoice.Hidden, OutfitCoding.decode("hidden"))
        assertEquals(OutfitChoice.Item("g-mug"), OutfitCoding.decode("item:g-mug"))
        assertNull(OutfitCoding.decode("sparkly"))
        assertNull(OutfitCoding.encode(OutfitChoice.Automatic))
        assertEquals("item:g-mug", OutfitCoding.encode(OutfitChoice.Item("g-mug")))
    }

    @Test
    fun `given two saves of one boss for one child at once, when both run, then exactly one is stored`() =
        runTest {
            val sut = store().progress
            val child = UUID.randomUUID()
            val first = entry(ProgressEvent.Kind.Boss("b1"), childID = child)
            val second = entry(ProgressEvent.Kind.Boss("b1"), childID = child)

            val addedFirst = async(Dispatchers.Default) { sut.addUnlessRecorded(first) }
            val addedSecond = async(Dispatchers.Default) { sut.addUnlessRecorded(second) }
            val added = listOf(addedFirst.await(), addedSecond.await())

            assertEquals(1, added.count { it })
            assertEquals(1, sut.fetchEvents().size)
        }

    @Test
    fun `given a boss stored for one child, when adding it for another child or as another kind, then both are kept`() =
        runTest {
            val sut = store().progress
            val child = UUID.randomUUID()
            sut.add(entry(ProgressEvent.Kind.Boss("x"), childID = child))

            assertTrue(sut.addUnlessRecorded(entry(ProgressEvent.Kind.Boss("x"))))
            assertTrue(sut.addUnlessRecorded(entry(ProgressEvent.Kind.First("x"), childID = child)))
            assertFalse(sut.addUnlessRecorded(entry(ProgressEvent.Kind.Boss("x"), childID = child)))
            assertEquals(3, sut.fetchEvents().size)
        }

    @Test
    fun `given a boss and a first the partner recorded, when the dad adds both, then only his boss is added`() =
        runTest {
            val sut = store().progress
            val child = UUID.randomUUID()
            val partner = UUID.randomUUID()
            sut.add(entry(ProgressEvent.Kind.Boss("b"), childID = child, authorID = partner))
            sut.add(entry(ProgressEvent.Kind.First("f"), childID = child, authorID = partner))

            assertTrue(sut.addUnlessRecorded(entry(ProgressEvent.Kind.Boss("b"), childID = child)))
            assertFalse(sut.addUnlessRecorded(entry(ProgressEvent.Kind.Boss("b"), childID = child)))
            assertFalse(sut.addUnlessRecorded(entry(ProgressEvent.Kind.First("f"), childID = child)))
            assertEquals(
                listOf(partner, partner, testDad).map { it.uuidString }.sorted(),
                sut.fetchEvents().map { it.authorID.uuidString }.sorted(),
            )
        }

    @Test
    fun `given the most photos an entry keeps, when read back from disk, then they come back in the same order`() =
        runTest {
            val ids = (1..ProgressEvent.PHOTO_LIMIT).map { "photo-${ProgressEvent.PHOTO_LIMIT + 1 - it}" }
            val stored = entry(ProgressEvent.Kind.First("f1"), photoIDs = ids)

            store().progress.add(stored)

            assertEquals(
                ids,
                store()
                    .progress
                    .fetchEvents()
                    .first()
                    .photoIDs,
            )
        }

    @Test
    fun `given an event deleted meanwhile, when updating it, then it throws unknownEvent and nothing is added`() =
        runTest {
            val sut = store().progress

            val thrown = assertThrows<ProgressException> { sut.update(entry(ProgressEvent.Kind.Quest("q1"))) }

            assertEquals(ProgressError.UnknownEvent, thrown.error)
            assertTrue(sut.fetchEvents().isEmpty())
        }

    @Test
    fun `given a record of a kind this version does not know, when mapping, then it is skipped`() {
        val record = eventRecord(entry(ProgressEvent.Kind.Quest("q1"))).copy(kind = "future-kind")

        assertNull(record.toDomain(emptyList()))
    }

    /** Kotlin only: a primary key gives each id one row, so adding an id again throws and replaces nothing. */
    @Test
    fun `given a stored entry, when an entry with its id is added again, then it throws and the first stays`() =
        runTest {
            val sut = store().progress
            val stored = entry(ProgressEvent.Kind.Quest("q1"), note = "πρώτο")
            sut.add(stored)

            assertThrows<Exception> { sut.add(stored.copy(note = "δεύτερο")) }

            assertEquals(listOf(stored), sut.fetchEvents())
        }

    /** Kotlin only: the date is stored whole, as its second and its nanosecond. */
    @Test
    fun `given an entry dated to the nanosecond, when read back, then its date is the one written`() =
        runTest {
            val stored = entry(ProgressEvent.Kind.Quest("q1"), date = Instant.ofEpochSecond(1_750_000_000, 123_456_789))

            store().progress.add(stored)

            assertEquals(
                stored.date,
                store()
                    .progress
                    .fetchEvents()
                    .single()
                    .date,
            )
        }
}
