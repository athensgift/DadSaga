package app.dadsaga.application

import app.dadsaga.domain.PhotoFace
import app.dadsaga.domain.PhotoRating
import app.dadsaga.domain.PhotoRegion
import app.dadsaga.domain.SagaOccasion
import kotlinx.coroutines.yield
import java.util.UUID

// The Swift core's film doubles (ReminderTestDoubles, SagaFilmUseCaseTests, SagaFilmPhotosUseCaseTests) and its
// `MemoryOffers` (SagaCopyTestSupport).

/**
 * The answers to the film offers, in memory. Each write yields first, as a store on disk suspends, so a write left out
 * of `NonCancellable` sees a cancel.
 */
class FakeSagaOffers(
    answered: Set<String> = emptySet(),
) : SagaOfferRepository {
    var answered: Set<String> = answered
        private set

    override suspend fun answeredOccasionIDs(): Set<String> = answered

    override suspend fun markAnswered(occasionID: String) {
        yield()
        answered = answered + occasionID
    }

    override suspend fun forget(childID: UUID) {
        yield()
        answered = answered.filterNot { SagaOccasion.isID(it, childID) }.toSet()
    }

    override suspend fun replaceAll(occasionIDs: Set<String>) {
        yield()
        answered = occasionIDs
    }

    override suspend fun deleteAll() {
        yield()
        answered = emptySet()
    }
}

/** What the film sheet remembers, in memory: dates on and no track until set. Writes yield, as [FakeSagaOffers]'. */
class InMemorySagaFilmChoices : SagaFilmChoicesRepository {
    private var showsDates: Boolean? = null
    private var soundtrackID: String? = null

    override suspend fun showsDates(): Boolean = showsDates ?: true

    override suspend fun setShowsDates(showsDates: Boolean) {
        yield()
        this.showsDates = showsDates
    }

    override suspend fun soundtrackID(): String? = soundtrackID

    override suspend fun setSoundtrackID(id: String) {
        yield()
        soundtrackID = id
    }
}

/** Answers by the photo's id, which [NamedPhotoStore] hands out as its data. */
class FakePhotoAnalyzer(
    private val ratings: Map<String, Double> = emptyMap(),
    private val faces: List<PhotoFace> = emptyList(),
    private val salient: List<PhotoRegion> = emptyList(),
) : PhotoAnalyzer {
    override suspend fun rating(imageData: ByteArray): PhotoRating? =
        ratings[imageData.decodeToString()]?.let { PhotoRating(score = it, isUtility = false) }

    override suspend fun faces(imageData: ByteArray): List<PhotoFace> = faces

    override suspend fun salientObjects(imageData: ByteArray): List<PhotoRegion> = salient
}

/** Every id is a photo whose data is its id; it remembers which were read. */
class NamedPhotoStore(
    private val unreadable: Set<String> = emptySet(),
    private val failsToCheck: Boolean = false,
) : PhotoStore by SpyPhotoStore() {
    class Failure : Exception()

    val read = mutableListOf<String>()

    override suspend fun thumbnail(
        id: String,
        maxPixelSize: Int,
    ): ByteArray {
        read += id
        return id.encodeToByteArray()
    }

    override suspend fun readablePhotos(among: Set<String>): Set<String> {
        if (failsToCheck) throw Failure()
        return among - unreadable
    }
}
