package app.dadsaga.application

import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.PhotoFace
import app.dadsaga.domain.PhotoRating
import app.dadsaga.domain.PhotoRegion
import java.util.UUID

/**
 * Port for the dad's answers to home's film offers (ADR-0036 §7, ADR-0037 §5). An answer is for one occasion and is
 * never taken back, so "Not now" means that occasion is not offered again. None of its members throws (ADR-0087 §1):
 * answers that can't be read are none, and a write that fails is dropped, so at worst a film is offered once more.
 */
interface SagaOfferRepository {
    /** The ids of the occasions the dad has answered, either way. */
    suspend fun answeredOccasionIDs(): Set<String>

    suspend fun markAnswered(occasionID: String)

    /** A child deleted for good: every answer about them goes, so nothing kept or copied names them (ADR-0078). */
    suspend fun forget(childID: UUID)

    /**
     * An import: the answers of its copy in place of the phone's, in one write. Swift deletes all, then marks each;
     * here each mark would write the whole file again, and a kill between them would lose answers (ADR-0091 §7).
     */
    suspend fun replaceAll(occasionIDs: Set<String>)

    /** Starting over. */
    suspend fun deleteAll()
}

/**
 * What the film sheet remembers until the dad changes it (ADR-0041 §5, ADR-0046 §4). Kept when he starts over: it is
 * about how he makes films on this phone, not about the saga. None of its members throws (ADR-0087 §1): what can't be
 * read is as if nothing were stored, and a save that fails is dropped.
 */
interface SagaFilmChoicesRepository {
    /** On when nothing is stored. */
    suspend fun showsDates(): Boolean

    suspend fun setShowsDates(showsDates: Boolean)

    /** The track last chosen; `null` until the dad chooses one. */
    suspend fun soundtrackID(): String?

    suspend fun setSoundtrackID(id: String)
}

/** A piece of music bundled with the app for saga films, with its credit (ADR-0036). */
data class Soundtrack(
    val id: String,
    val title: LocalizedText,
    /** How it sounds, shown under its title on the film sheet (ADR-0046 §1). */
    val mood: LocalizedText,
    val artist: String,
    val licence: SoundtrackLicence,
    /** The bundled file's name, where Swift has its URL: an Android asset is opened by name. */
    val audio: String,
)

/** The only licences a bundled track may have (ADR-0036 §8). */
enum class SoundtrackLicence {
    /** Made for the app, without Apple Loops. */
    ORIGINAL,

    /** Public domain dedication; the licence page is archived in the repository. */
    CC0,
}

/** Port for the bundled film music. */
fun interface SoundtrackRepository {
    /** In the order they are bundled. */
    suspend fun fetchSoundtracks(): List<Soundtrack>
}

/**
 * Port for looking at a photo on the device (ADR-0047): nothing it finds is stored, shown or sent. Each answer is
 * empty, or `null`, when the device can't tell; it never throws (ADR-0087 §1).
 */
interface PhotoAnalyzer {
    /** How memorable the photo looks. */
    suspend fun rating(imageData: ByteArray): PhotoRating?

    /**
     * The faces in the photo, and whether each looks like a child's. A face in the background
     * (`PhotoSubject.isInForeground`) is found but not looked at: its `isChild` is `null`.
     */
    suspend fun faces(imageData: ByteArray): List<PhotoFace>

    /** What draws the eye in a photo. */
    suspend fun salientObjects(imageData: ByteArray): List<PhotoRegion>
}
