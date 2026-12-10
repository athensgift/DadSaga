package app.dadsaga.data.settings

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.dadsaga.application.SagaFilmChoicesRepository
import java.io.File

/**
 * What the film sheet remembers (ADR-0041 §5, ADR-0046 §4), in a file of its own that starting over never touches
 * (ADR-0087 §8). The file's path and its two keys freeze at Android's first Play production release, with ADR-0089
 * §8's.
 */
class DataStoreSagaFilmChoicesRepository internal constructor(
    private val file: SettingsFile,
) : SagaFilmChoicesRepository {
    override suspend fun showsDates(): Boolean = file.read()[SHOWS_DATES] as? Boolean ?: true

    override suspend fun setShowsDates(showsDates: Boolean) = file.write { it[SHOWS_DATES] = showsDates }

    override suspend fun soundtrackID(): String? = file.read()[SOUNDTRACK_ID] as? String

    override suspend fun setSoundtrackID(id: String) = file.write { it[SOUNDTRACK_ID] = id }

    companion object {
        /** Swift's keys (`UserDefaultsSagaFilmChoicesRepository`). */
        private val SHOWS_DATES = booleanPreferencesKey("sagaFilm.showsDates")
        private val SOUNDTRACK_ID = stringPreferencesKey("sagaFilm.soundtrackID")
        const val FILE_NAME = "saga_film.preferences_pb"

        fun inFiles(filesDir: File) = DataStoreSagaFilmChoicesRepository(SettingsFile.inFiles(filesDir, FILE_NAME))
    }
}
