package app.dadsaga.data.settings

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import app.dadsaga.application.SagaOfferRepository
import app.dadsaga.domain.SagaOccasion
import java.io.File
import java.util.UUID

/**
 * The dad's answers to the film offers (ADR-0037 §5), in a file of their own: starting over empties it and keeps the
 * film sheet's choices ([DataStoreSagaFilmChoicesRepository]). Each answered occasion has a key of its own, as in the
 * Swift core. The file's path and the keys freeze at Android's first Play production release, with ADR-0089 §8's.
 */
class DataStoreSagaOfferRepository internal constructor(
    private val file: SettingsFile,
) : SagaOfferRepository {
    override suspend fun answeredOccasionIDs(): Set<String> =
        file.read().mapNotNullTo(mutableSetOf()) { (key, value) -> occasionID(key).takeIf { value == true } }

    override suspend fun markAnswered(occasionID: String) {
        file.write { it[booleanPreferencesKey(KEY_PREFIX + occasionID)] = true }
    }

    override suspend fun forget(childID: UUID) = remove { SagaOccasion.isID(it, childID) }

    override suspend fun deleteAll() = remove { true }

    private suspend fun remove(isGone: (occasionID: String) -> Boolean) {
        file.write { stored ->
            stored
                .asMap()
                .keys
                .filter { key -> occasionID(key)?.let(isGone) ?: false }
                .forEach { stored.remove(it) }
        }
    }

    /** The occasion [key] answers; `null` for a key that isn't an answer's. */
    private fun occasionID(key: Preferences.Key<*>): String? =
        if (key.name.startsWith(KEY_PREFIX)) key.name.removePrefix(KEY_PREFIX) else null

    companion object {
        /** Swift's (`UserDefaultsSagaOfferRepository`). */
        internal const val KEY_PREFIX = "sagaOffer.answered."
        const val FILE_NAME = "saga_offers.preferences_pb"

        fun inFiles(filesDir: File) = DataStoreSagaOfferRepository(SettingsFile.inFiles(filesDir, FILE_NAME))
    }
}
