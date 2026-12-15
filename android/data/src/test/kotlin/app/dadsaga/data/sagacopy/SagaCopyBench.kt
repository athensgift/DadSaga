package app.dadsaga.data.sagacopy

import app.dadsaga.application.DefaultMakeSagaCopyUseCase
import app.dadsaga.application.DefaultRestoreSagaUseCase
import app.dadsaga.application.FakeSagaOffers
import app.dadsaga.application.NoReminders
import app.dadsaga.application.PhotoStore
import app.dadsaga.application.PickedFile
import app.dadsaga.application.SagaCopyError
import app.dadsaga.application.SagaCopyException
import app.dadsaga.data.files.PickedFileOpener
import app.dadsaga.data.files.PickedFileSink
import app.dadsaga.data.persistence.FakePhotoCodec
import app.dadsaga.data.persistence.FilePhotoStore
import app.dadsaga.data.persistence.ImageHeader
import app.dadsaga.data.persistence.LocalStore
import app.dadsaga.data.persistence.PhotoCodec
import app.dadsaga.data.persistence.TestStore
import app.dadsaga.data.persistence.storeFile
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.Gender
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkinTone
import app.dadsaga.domain.StoredSaga
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.assertThrows
import java.io.File
import java.io.OutputStream
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

/** A picked file that is a file on this computer, as `file://`, the scheme `ContentResolver` also opens. */
internal fun Path.picked(): PickedFile = PickedFile(toUri().toString())

internal fun File.picked(): PickedFile = toPath().picked()

/** Opens a `file://` [PickedFile] straight from the disk: `ContentResolverOpener`'s twin on the JVM. */
internal val fileOpener = PickedFileOpener { Files.newInputStream(Path.of(URI(it.uri))) }

/** A document the dad created, as a file: written from its start, deleted quietly (ADR-0109 §8). */
internal val fileSink =
    object : PickedFileSink {
        override fun open(file: PickedFile): OutputStream = Files.newOutputStream(Path.of(URI(file.uri)))

        override fun delete(file: PickedFile) {
            Files.deleteIfExists(Path.of(URI(file.uri)))
        }
    }

/** The people of [CopyBench.fill]'s saga, the same across a suite's phones. */
internal object SagaCopyPeople {
    val dadID: UUID = UUID.randomUUID()
    val partnerID: UUID = UUID.randomUUID()
    val lena =
        Child(
            id = UUID.randomUUID(),
            name = "Λένα 🌟",
            birthDay = CalendarDay.of(2023, 11, 14),
            gender = Gender.GIRL,
            skinTone = SkinTone.MEDIUM,
        )
    val unborn =
        Child(id = UUID.randomUUID(), name = "Μπέμπης", birthDay = null, gender = Gender.BOY, skinTone = SkinTone.DARK)

    /** A child removed from the family, kept to bring back or delete for good (ADR-0065 §4). */
    val removed = Child(id = UUID.randomUUID(), name = "Ίρις", birthDay = CalendarDay.of(2022, 3, 1))
}

/** A phone: its store, its photos in their folder and the folder its copies go to. */
internal class Phone(
    val test: TestStore,
    val photoFolder: Path,
    val photos: PhotoStore,
    val copies: Path,
    val files: ZipSagaCopyFiles,
    val offers: FakeSagaOffers = FakeSagaOffers(),
) {
    val store: LocalStore get() = test.store

    /** Every name in the photo folder, `.part` files included; none when there is no folder. */
    fun photoFiles(): List<String> =
        if (photoFolder.exists()) photoFolder.listDirectoryEntries().map { it.name }.sorted() else emptyList()

    /** Every path under the copies' folder, the folder itself left out; none when there is no folder. */
    fun copyFiles(): List<Path> =
        if (copies.exists()) Files.walk(copies).use { paths -> paths.filter { it != copies }.toList() } else emptyList()
}

/**
 * The Swift core's `SagaCopyBench`: phones in a temporary folder and the copies between them (ADR-0057, ADR-0091). Each
 * phone is a store on a real file, a [FilePhotoStore] with a codec that has no graphics and [ZipSagaCopyFiles] that
 * opens files on the disk. A photo is what that codec takes for a JPEG of 100 px.
 */
internal class CopyBench(
    private val root: Path,
) {
    /** Swift's `Date(timeIntervalSinceReferenceDate: 815_000_000.123_456)`. */
    val madeAt: Instant = Instant.ofEpochSecond(REFERENCE_DATE + 815_000_000L, 123_456_000L)

    val lena = SagaCopyPeople.lena
    val unborn = SagaCopyPeople.unborn
    val removed = SagaCopyPeople.removed

    fun phone(
        name: String,
        codec: PhotoCodec = FakePhotoCodec(),
        opener: PickedFileOpener = fileOpener,
        sink: PickedFileSink = fileSink,
        zone: ZoneId = ZoneOffset.UTC,
        photos: (FilePhotoStore) -> PhotoStore = { it },
    ): Phone {
        val folder = root.resolve(name)
        val photoFolder = folder.resolve("files/${FilePhotoStore.FOLDER_NAME}")
        val copies = folder.resolve("cache/${SagaCopyFormat.FOLDER_NAME}")
        return Phone(
            test = TestStore(storeFile(folder.toFile())),
            photoFolder = photoFolder,
            photos = photos(FilePhotoStore(photoFolder, codec)),
            copies = copies,
            files = ZipSagaCopyFiles(copies, "test", { zone }, opener, sink),
        )
    }

    fun make(phone: Phone) = DefaultMakeSagaCopyUseCase(phone.store.wholeSaga, phone.offers, phone.photos, phone.files)

    fun restore(phone: Phone) =
        DefaultRestoreSagaUseCase(
            phone.store.wholeSaga,
            phone.store.progress,
            phone.photos,
            phone.offers,
            phone.files,
            NoReminders(),
        )

    /** A copy made on [phone], as the file the dad would pick. */
    suspend fun copy(phone: Phone): PickedFile = make(phone).execute(madeAt) {}.file.picked()

    /** Opens [file] on [phone] and restores it, as the dad's yes does. */
    suspend fun restoreCopy(
        file: PickedFile,
        phone: Phone,
    ) {
        val restore = restore(phone)
        restore.restore(restore.open(file) {}, madeAt)
    }

    /** The dad of [fill]'s saga, with every field of his own set. */
    private val dad =
        PlayerProfile(
            id = SagaCopyPeople.dadID,
            children = listOf(lena, unborn),
            heroClassID = "h-chef",
            dadSkinTone = SkinTone.MEDIUM_DARK,
            dadAppearance =
                DadAppearance(
                    hair = DadAppearance.Hair.CURLY,
                    hairColor = DadAppearance.HairColor.GREY,
                    beard = DadAppearance.Beard.NONE,
                    glasses = DadAppearance.Glasses.ROUND_UNDER_HEROS,
                ),
            hasPartner = false,
        )

    /**
     * A saga with every kind of thing a copy carries: a born child and one not born yet, a quest, a boss and firsts; an
     * id from the future; notes in Greek with emoji; none to five photos; a hidden slot and a chosen item; a title
     * kept; film offers answered; a removed child, and an entry with them by the partner. Returns the photos' ids.
     */
    suspend fun fill(
        phone: Phone,
        kept: KeptStanding = KeptStanding(titleID = "t-new-to-the-journey", seenTitleID = "t-new-to-the-journey"),
    ): List<String> {
        val store = phone.store
        store.profiles.create(dad)
        phone.offers.markAnswered("lena/birthday/1")
        phone.offers.markAnswered("lena/world/w2")
        val photoIDs = listOf(40, 60, 80, 100, 120, 140).map { phone.photos.save(FakePhotoCodec.image("photo $it")) }
        val events =
            listOf(
                dads(ProgressEvent.Kind.Quest("q-w2-car-seat"), lena.id, madeAt.minusMillis(9_000_500)),
                dads(
                    ProgressEvent.Kind.Boss("b-w1-first-fever"),
                    lena.id,
                    madeAt.minusSeconds(8_000),
                    note = "Δύσκολη νύχτα 😅\nαλλά τα καταφέραμε",
                    photoIDs = listOf(photoIDs[0]),
                ),
                dads(ProgressEvent.Kind.Quest("q-w1-tummy-time"), lena.id, madeAt.minusSeconds(7_000)),
                dads(
                    ProgressEvent.Kind.First("f-steps"),
                    lena.id,
                    madeAt.minusSeconds(6_000),
                    note = "",
                    photoIDs = photoIDs.subList(1, 6),
                ),
                dads(ProgressEvent.Kind.Quest("q-from-the-future"), unborn.id, madeAt.minusSeconds(5_000)),
            )
        for (event in events) store.progress.add(event)
        store.outfit.setChoice(OutfitChoice.Hidden, Skill.PLAY)
        store.outfit.setChoice(OutfitChoice.Item("g-mug"), Skill.CARE)
        val partners =
            ProgressEvent(
                authorID = SagaCopyPeople.partnerID,
                kind = ProgressEvent.Kind.First("f-smile"),
                childID = removed.id,
                date = madeAt.minusSeconds(4_000),
                note = "Χαμόγελο",
            )
        val profile = checkNotNull(store.profiles.fetchProfile()).copy(removedChildren = listOf(removed))
        store.wholeSaga.replaceAll(
            StoredSaga(
                profile = profile,
                events = store.progress.fetchEvents() + partners,
                outfit = store.outfit.fetchOutfit(),
                kept = kept,
            ),
        )
        return photoIDs
    }

    /** A real copy, then a phone with a saga of its own that is about to import it. */
    suspend fun copyAndTarget(
        codec: PhotoCodec = FakePhotoCodec(),
        opener: PickedFileOpener = fileOpener,
        photos: (FilePhotoStore) -> PhotoStore = { it },
    ): Pair<PickedFile, Phone> {
        val old = phone("old")
        fill(old)
        val file = copy(old)
        val target = phone("target", codec = codec, opener = opener, photos = photos)
        target.store.profiles.create(
            PlayerProfile(
                id = UUID.randomUUID(),
                children = listOf(Child(name = "Άρης", birthDay = null)),
                heroClassID = "h-coach",
            ),
        )
        return file to target
    }

    /** Opening [file] on [target] throws one of [errors], and its saga and photo files are as they were. */
    suspend fun expectRefused(
        file: PickedFile,
        target: Phone,
        vararg errors: SagaCopyError,
    ): SagaCopyException {
        val before = target.store.wholeSaga.readAll()
        val filesBefore = target.photoFiles()
        val thrown = assertThrows<SagaCopyException> { restore(target).open(file) {} }
        assertTrue(thrown.error in errors, "${thrown.error} is not one of ${errors.toList()}")
        assertEquals(before, target.store.wholeSaga.readAll())
        assertEquals(filesBefore, target.photoFiles())
        return thrown
    }

    /** An entry by the dad of [fill]'s saga. */
    fun dads(
        kind: ProgressEvent.Kind,
        childID: UUID,
        date: Instant,
        note: String? = null,
        photoIDs: List<String> = emptyList(),
    ) = ProgressEvent(
        authorID = SagaCopyPeople.dadID,
        kind = kind,
        childID = childID,
        date = date,
        note = note,
        photoIDs = photoIDs,
    )

    private companion object {
        /** 2001-01-01, Foundation's reference date, in seconds since 1970. */
        const val REFERENCE_DATE = 978_307_200L
    }
}

/** The fake codec, but a photo that starts `jpeg:big` is a JPEG of [bigSide]. */
internal class BigPhotoCodec(
    private val bigSide: Int,
    private val base: FakePhotoCodec = FakePhotoCodec(),
) : PhotoCodec by base {
    override fun header(data: ByteArray): ImageHeader? =
        if (data.decodeToString().startsWith(
                BIG,
            )
        ) {
            ImageHeader(isJpeg = true, longestSide = bigSide)
        } else {
            base.header(data)
        }

    override fun header(file: Path): ImageHeader? = header(Files.readAllBytes(file))

    companion object {
        const val BIG = "jpeg:big"
    }
}
