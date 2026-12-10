package app.dadsaga.data.settings

import androidx.datastore.preferences.core.MutablePreferences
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
        file.write { it[key(occasionID)] = true }
    }

    override suspend fun forget(childID: UUID) {
        file.write { stored -> stored.removeAnswers { SagaOccasion.isID(it, childID) } }
    }

    override suspend fun replaceAll(occasionIDs: Set<String>) {
        file.write { stored ->
            stored.removeAnswers { true }
            occasionIDs.forEach { stored[key(it)] = true }
        }
    }

    override suspend fun deleteAll() {
        file.write { stored -> stored.removeAnswers { true } }
    }

    private fun MutablePreferences.removeAnswers(isGone: (occasionID: String) -> Boolean) {
        asMap()
            .keys
            .filter { key -> occasionID(key)?.let(isGone) ?: false }
            .forEach { remove(it) }
    }

    private fun key(occasionID: String) = booleanPreferencesKey(KEY_PREFIX + occasionID)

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
