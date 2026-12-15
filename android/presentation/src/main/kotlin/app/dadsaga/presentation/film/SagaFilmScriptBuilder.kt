package app.dadsaga.presentation.film

import app.dadsaga.application.SagaFilm
import app.dadsaga.application.Soundtrack
import app.dadsaga.domain.SagaScene
import app.dadsaga.domain.TimelineEntry
import app.dadsaga.domain.hero
import app.dadsaga.domain.trimmingWhitespacesAndNewlines
import app.dadsaga.localization.LocalizedText
import app.dadsaga.presentation.home.Companion
import app.dadsaga.presentation.home.HomeHero
import app.dadsaga.presentation.shared.CompanionStage
import app.dadsaga.presentation.shared.avatarSkin
import app.dadsaga.presentation.shared.bilingual
import app.dadsaga.presentation.shared.childFeatures
import app.dadsaga.presentation.shared.childGender
import app.dadsaga.presentation.shared.childTrait
import app.dadsaga.presentation.shared.heroFeatures
import app.dadsaga.presentation.shared.heroItem
import app.dadsaga.presentation.shared.heroStyle
import java.text.Normalizer
import java.time.ZoneId

/**
 * Turns the film's query into the script the renderer draws, iOS's `SagaFilmScriptBuilder`: one scene per storyboard
 * scene, each as long as the storyboard says (ADR-0036 §5). What goes in was decided in Domain; this only chooses the
 * words and the looks. Days are chosen in [zone], the sheet's.
 */
class SagaFilmScriptBuilder(
    zone: ZoneId,
) {
    private val texts = SagaFilmTexts(zone)

    fun script(
        film: SagaFilm,
        format: SagaFilmFormat,
        reduceMotion: Boolean,
        showsDates: Boolean,
        music: Soundtrack,
    ): SagaFilmScript =
        SagaFilmScript(
            format = format,
            reduceMotion = reduceMotion,
            scenes =
                film.storyboard.scenes.mapNotNull { scene ->
                    card(scene.kind, film, showsDates, music)?.let { SagaFilmScene(scene.seconds, it) }
                },
            music = music,
            title = fileName(film.child.name),
        )

    private fun card(
        kind: SagaScene.Kind,
        film: SagaFilm,
        showsDates: Boolean,
        music: Soundtrack,
    ): SagaFilmCard? =
        when (kind) {
            SagaScene.Kind.Opening -> {
                SagaFilmCard.Opening(
                    name = LocalizedText.Verbatim(film.child.name),
                    period = texts.periodTitle(film),
                    dates = if (showsDates) texts.span(film.storyboard.span) else null,
                    family = family(film),
                )
            }

            is SagaScene.Kind.Chapter -> {
                SagaFilmCard.Chapter(
                    heading = texts.chapterHeading(kind.number),
                    title = kind.world.title.bilingual(),
                    tagline = kind.world.tagline.bilingual(),
                )
            }

            is SagaScene.Kind.Entry -> {
                card(kind.entry, if (showsDates) texts.day(kind.entry.date) else null)
            }

            is SagaScene.Kind.Photo -> {
                SagaFilmCard.Photo(kind.id)
            }

            is SagaScene.Kind.Credits -> {
                texts.credits(kind.credits, film, music)
            }
        }

    private fun card(
        entry: TimelineEntry,
        date: LocalizedText?,
    ): SagaFilmCard? =
        when (val kind = entry.kind) {
            is TimelineEntry.Kind.First -> {
                SagaFilmCard.First(
                    emoji = kind.first.emoji,
                    title = kind.first.title.bilingual(),
                    date = date,
                    note = entry.note?.let(::words),
                    photoID = entry.coverPhotoID,
                )
            }

            is TimelineEntry.Kind.Boss -> {
                SagaFilmCard.Boss(
                    badge = kind.boss.badge.bilingual(),
                    title = kind.boss.title.bilingual(),
                    date = date,
                    photoID = entry.coverPhotoID,
                )
            }

            // The storyboard keeps only quests with a photo; one without has nothing to show.
            is TimelineEntry.Kind.Quest -> {
                entry.coverPhotoID?.let(SagaFilmCard::Photo)
            }
        }

    /** The hero and the child as they were when the period ended, as home would have drawn them then. */
    private fun family(film: SagaFilm): SagaFilmFamily {
        val profile = film.profile
        val child = film.child
        return SagaFilmFamily(
            hero =
                HomeHero(
                    style = heroStyle(film.catalog.hero(profile)?.look),
                    skin = profile.dadSkinTone.avatarSkin,
                    features = profile.dadAppearance.heroFeatures,
                    items = film.equippedGear.mapNotNull { heroItem(it.look) },
                    medals = film.medalCount,
                ),
            // The child as they were when the period ended: the mark for a film before the birth (ADR-0053 §2).
            child =
                Companion(
                    id = child.id,
                    spokenName = LocalizedText.Verbatim(child.name),
                    stage = CompanionStage.of(film.storyboard.childAge),
                    gender = child.gender.childGender,
                    skin = child.skinTone.avatarSkin,
                    features = child.look.childFeatures,
                    traits = film.childFirsts.mapNotNull { first -> first.companionTrait?.let(::childTrait) }.toSet(),
                ),
        )
    }

    companion object {
        /** The app's name, as it starts a film's file name. A name, not a sentence, so it isn't in the catalog. */
        private const val APP_NAME = "DadSaga"

        /** The most characters of the child's name a film's file name keeps. */
        private const val NAME_LIMIT = 40

        /**
         * The film's file name without its extension: "DadSaga-Nikos" for "Νίκος", or "DadSaga" when nothing of the
         * name is left. ASCII letters, digits and "-" only, never a space: a mail client encodes any other name
         * (RFC 2047), and iPhone Mail can't open an attachment named that way. The same rule as iOS's: accents are
         * dropped, Greek is written letter by letter in Latin (θ "th", χ "ch", ψ "ps"), and every run of anything else
         * between the letters kept becomes one "-". The name is cut at [NAME_LIMIT] characters.
         */
        fun fileName(childName: String): String {
            val latin =
                buildString {
                    Normalizer.normalize(childName, Normalizer.Form.NFD).codePoints().forEach { point ->
                        if (Character.getType(point).toByte() in MARKS) return@forEach
                        val char = point.toChar()
                        val greek = if (point in GREEK_LETTERS) GREEK[char.lowercaseChar()] else null
                        val kept = char in ASCII_KEPT && Character.isBmpCodePoint(point)
                        append(
                            when {
                                greek == null -> if (kept) char.toString() else "-"
                                char.isUpperCase() -> greek.replaceFirstChar(Char::uppercaseChar)
                                else -> greek
                            },
                        )
                    }
                }
            val name =
                latin
                    .replace(DASHES, "-")
                    .trim('-')
                    .take(NAME_LIMIT)
                    .trimEnd('-')
            return if (name.isEmpty()) APP_NAME else "$APP_NAME-$name"
        }

        /** What a file name keeps as it is: ASCII letters and digits. */
        private val ASCII_KEPT = (('a'..'z') + ('A'..'Z') + ('0'..'9')).toSet()

        private val DASHES = Regex("-+")

        /** Greek capitals and small letters, Α to ω: ϴ, ϑ and the signs beside them are not a name's letters. */
        private val GREEK_LETTERS = 0x0391..0x03C9

        /** Swift's marks: the accents NFD splits off, and any other combining sign. */
        private val MARKS =
            setOf(Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK)

        /** Greek's small letters, and each one in Latin letters below it, in the same order. */
        private const val GREEK_SMALL = "αβγδεζηθικλμνξοπρσςτυφχψω"
        private const val GREEK_IN_LATIN = "a v g d e z i th i k l m n x o p r s s t y f ch ps o"

        /** Greek in Latin letters, one letter at a time, accents already dropped. */
        private val GREEK = GREEK_SMALL.toList().zip(GREEK_IN_LATIN.split(" ")).toMap()

        /** A note with something in it, or `null`: Swift's trimming of whitespace and newlines. */
        private fun words(note: String): String? = note.trimmingWhitespacesAndNewlines().ifEmpty { null }
    }
}
