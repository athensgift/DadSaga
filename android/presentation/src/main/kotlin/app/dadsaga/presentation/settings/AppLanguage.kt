package app.dadsaga.presentation.settings

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList

/** The language the dad chose for DadSaga (ADR-0109 §5): the phone's, or one of the two the app speaks. */
enum class LanguageChoice { AUTOMATIC, ENGLISH, GREEK }

/**
 * The app's own language, kept by Android, not by DadSaga (ADR-0109 §5). A seam, as the Undo bar's time is, so the
 * view model imports nothing from `android.*` and its tests run on the JVM.
 */
interface AppLanguage {
    /** What is set now; a language the app doesn't speak reads as [LanguageChoice.AUTOMATIC]. */
    fun current(): LanguageChoice

    /** Sets [choice]; the system recreates the Activity in the new language. */
    fun set(choice: LanguageChoice)
}

/**
 * [AppLanguage] through the system's per-app language (`LocaleManager`, API 33, the app's minimum): the same setting
 * as the system's own page for DadSaga, which stays in step.
 */
class LocaleManagerLanguage(
    context: Context,
) : AppLanguage {
    private val locales = context.applicationContext.getSystemService(LocaleManager::class.java)

    override fun current(): LanguageChoice {
        val set = locales.applicationLocales
        if (set.isEmpty) return LanguageChoice.AUTOMATIC
        return when (set[0].language) {
            ENGLISH -> LanguageChoice.ENGLISH
            GREEK -> LanguageChoice.GREEK
            else -> LanguageChoice.AUTOMATIC
        }
    }

    override fun set(choice: LanguageChoice) {
        locales.applicationLocales =
            when (choice) {
                LanguageChoice.AUTOMATIC -> LocaleList.getEmptyLocaleList()
                LanguageChoice.ENGLISH -> LocaleList.forLanguageTags(ENGLISH)
                LanguageChoice.GREEK -> LocaleList.forLanguageTags(GREEK)
            }
    }

    private companion object {
        const val ENGLISH = "en"
        const val GREEK = "el"
    }
}
