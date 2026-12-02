package app.dadsaga.localization

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import java.util.Locale

/**
 * Text a view state carries, resolved only where it is drawn (ADR-0096 §2): a view model outlives a change of
 * language, so text it had resolved would stay in the old one. Made through the generated [Strings].
 */
sealed interface LocalizedText {
    /** A string resource; each argument is a [LocalizedText] or an [Int]. */
    data class Resource(
        val id: Int,
        val args: List<Any> = emptyList(),
    ) : LocalizedText

    /** A plurals resource, [count] choosing the form; [args] are all its arguments in order, the count included. */
    data class Plural(
        val id: Int,
        val count: Int,
        val args: List<Any>,
    ) : LocalizedText

    /** Text the dad wrote, such as a child's name, shown as it is. */
    data class Verbatim(
        val text: String,
    ) : LocalizedText

    /**
     * The content's own text, in both languages (ADR-0097 §6): a hero's title, a card's text. Shown in the language the
     * strings around it are in, Greek or else English, as iOS chooses.
     */
    data class Bilingual(
        val el: String,
        val en: String,
    ) : LocalizedText {
        /** Greek when [language], the resources' first language, is Greek; English otherwise. */
        fun inLanguage(language: String): String = if (language == GREEK) el else en

        private companion object {
            const val GREEK = "el"
        }
    }
}

/** The languages the catalogs have (ADR-0085): English, the default resources, and Greek. */
private val appLanguages = setOf("en", "el")

/**
 * Resources in the language the app speaks on this phone: the first of the phone's languages the app has, or English
 * (ADR-0096 §2). Android picks a text by the languages it has but a plural's form by the phone's first language, so on
 * a French phone the English "%lld quests" would read "0 quest", and on a Japanese one "1 quests"; iOS uses the
 * language it shows. Resolve through these, never `Context.resources` alone.
 */
fun Context.resourcesInAppLanguage(): Resources {
    val locales = resources.configuration.locales
    if (locales[0].language in appLanguages) return resources
    val language =
        (0 until locales.size()).map(locales::get).firstOrNull { it.language in appLanguages } ?: Locale.ENGLISH
    val configuration = Configuration(resources.configuration).apply { setLocales(LocaleList(language)) }
    return createConfigurationContext(configuration).resources
}

/**
 * The one resolver, over [Context.resourcesInAppLanguage]'s resources, its arguments resolved first. A string without
 * arguments is read with `getString(id)` alone: a format with no arguments still formats, and throws on the bare `%`
 * ADR-0085 §5 writes.
 */
fun LocalizedText.resolve(resources: Resources): String =
    when (this) {
        is LocalizedText.Verbatim -> {
            text
        }

        is LocalizedText.Resource -> {
            if (args.isEmpty()) {
                resources.getString(id)
            } else {
                resources.getString(id, *resolved(args, resources))
            }
        }

        is LocalizedText.Plural -> {
            resources.getQuantityString(id, count, *resolved(args, resources))
        }

        is LocalizedText.Bilingual -> {
            inLanguage(resources.configuration.locales[0].language)
        }
    }

private fun resolved(
    args: List<Any>,
    resources: Resources,
): Array<Any> = args.map { if (it is LocalizedText) it.resolve(resources) else it }.toTypedArray()
