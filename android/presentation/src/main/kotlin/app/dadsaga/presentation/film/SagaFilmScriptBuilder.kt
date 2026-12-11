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
import app.dadsaga.presentation.shared.childGender
import app.dadsaga.presentation.shared.childTrait
import app.dadsaga.presentation.shared.heroFeatures
import app.dadsaga.presentation.shared.heroItem
import app.dadsaga.presentation.shared.heroStyle
import java.text.BreakIterator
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
                    traits = film.childFirsts.mapNotNull { first -> first.companionTrait?.let(::childTrait) }.toSet(),
                ),
        )
    }

    companion object {
        /** The app's name, as it ends a film's file name. A name, not a sentence, so it isn't in the catalog. */
        private const val FILE_NAME_SUFFIX = " – DadSaga"

        /** Leaves room for the suffix, the extension and the sidecar names a writer adds while it works. */
        private const val FILE_NAME_BYTE_BUDGET = 160

        /**
         * The child's name with what a file name can't hold replaced by "-", as Swift's `CharacterSet` does it, code
         * point by code point: "/" would start a folder, ":" reads as one in a Mac's Finder, and newlines, controls and
         * format characters (a zero-width joiner among them). A name longer than a file name can hold is cut at a whole
         * character: a file name is at most 255 bytes, and a Greek letter takes two.
         */
        fun fileName(childName: String): String {
            val replaced =
                buildString {
                    childName.codePoints().forEach { point ->
                        if (isUnsafe(point)) append('-') else appendCodePoint(point)
                    }
                }
            var name = replaced
            while (name.toByteArray(Charsets.UTF_8).size > FILE_NAME_BYTE_BUDGET) {
                val characters = BreakIterator.getCharacterInstance().apply { setText(name) }
                characters.last()
                name = name.substring(0, characters.previous())
            }
            return name.trim(::isSpace) + FILE_NAME_SUFFIX
        }

        /** Swift's `.newlines`, `.controlCharacters` (Cc and Cf) and "/:". */
        private fun isUnsafe(point: Int): Boolean =
            point == '/'.code ||
                point == ':'.code ||
                point in NEWLINES ||
                Character.getType(point).toByte() in setOf(Character.CONTROL, Character.FORMAT)

        private val NEWLINES = setOf(0x0A, 0x0B, 0x0C, 0x0D, 0x85, 0x2028, 0x2029)

        /** Swift's `.whitespaces`: the space separators and the tab. */
        private fun isSpace(character: Char): Boolean =
            character == '\t' || Character.getType(character) == Character.SPACE_SEPARATOR.toInt()

        /** A note with something in it, or `null`: Swift's trimming of whitespace and newlines. */
        private fun words(note: String): String? = note.trimmingWhitespacesAndNewlines().ifEmpty { null }
    }
}
