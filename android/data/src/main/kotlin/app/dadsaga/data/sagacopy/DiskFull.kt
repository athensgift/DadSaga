package app.dadsaga.data.sagacopy

private const val MOST_CAUSES = 8
private val fullDiskWords = listOf("ENOSPC", "No space left on device")

/**
 * Whether [error], or one of its causes, says the disk is full (ADR-0091 §4). Android's file calls fail with libcore's
 * `ErrnoException` text ("write failed: ENOSPC (No space left on device)") and `java.nio` with bionic's `strerror`
 * text: both fixed English, never translated. Read from the text, so it runs on the JVM with no `android.system`.
 * A cause chain that loops ends after [MOST_CAUSES].
 */
internal fun isDiskFull(error: Throwable): Boolean =
    generateSequence(error) { it.cause }
        .take(MOST_CAUSES)
        .any { cause -> cause.message.orEmpty().let { message -> fullDiskWords.any { it in message } } }
