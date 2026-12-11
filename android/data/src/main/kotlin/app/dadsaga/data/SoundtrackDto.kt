package app.dadsaga.data

import app.dadsaga.application.Soundtrack
import app.dadsaga.application.SoundtrackLicence

/** A track of `soundtracks.json`, the film's bundled music (ADR-0036 §8). */
internal data class SoundtrackDto(
    val id: String,
    /** The audio's file name, in the folder the catalog is in. */
    val file: String,
    val title: LocalizedTextDto,
    val mood: LocalizedTextDto,
    val artist: String,
    /** A `SoundtrackLicence`, as the Swift core's raw value. */
    val licence: String,
    /** Where the track came from: for the repository's reader, never shown. */
    val source: String,
)

internal fun JsonFields.toSoundtrackDto() =
    SoundtrackDto(
        id = string("id"),
        file = string("file"),
        title = item("title") { it.toLocalizedTextDto() },
        mood = item("mood") { it.toLocalizedTextDto() },
        artist = string("artist"),
        licence = string("licence"),
        source = string("source"),
    )

/** The licences as the Swift core's `SoundtrackLicence` writes them. */
private val soundtrackLicences = mapOf("original" to SoundtrackLicence.ORIGINAL, "cc0" to SoundtrackLicence.CC0)

/** The track, its audio named by its file: an asset is opened by name. */
internal fun SoundtrackDto.toDomain(): Soundtrack =
    Soundtrack(
        id = id,
        title = title.toDomain(),
        mood = mood.toDomain(),
        artist = artist,
        licence = soundtrackLicences[licence] ?: throw ContentDataError.UnknownLicence(itemID = id, licence = licence),
        audio = file,
    )
