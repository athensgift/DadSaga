package app.dadsaga.data.persistence

/** What the photo store refuses (ADR-0087 §3's shape). A case comes with the code that throws it. */
internal sealed interface PhotoFileError {
    /** The data isn't an image the phone decodes. */
    data object NotAnImage : PhotoFileError
}

/** What a save of something that isn't a photo throws: Swift's `PhotoError.notAnImage`. */
internal class PhotoFileException(
    val error: PhotoFileError,
) : Exception(error.toString())
