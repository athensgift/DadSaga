package app.dadsaga.filmkit

import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer

/** What the gate needs of a muxer, so a JVM test can stand in for `MediaMuxer`. [F] is a track's format. */
internal interface SampleMuxer<F> {
    fun addTrack(format: F): Int

    fun start()

    /** [data] from its position to its limit, heard or shown at [micros], with the codec's [flags]. */
    fun write(
        track: Int,
        data: ByteBuffer,
        micros: Long,
        flags: Int,
    )

    fun stop()

    fun release()
}

/**
 * The film's one muxer, shared by its tracks (ADR-0119 §4). A muxer takes every track before it starts, and each
 * encoder learns its track's format only with its first output, on its own thread: so the gate starts the muxer when
 * the last of the [expected] tracks is added, and keeps a copy of every sample that comes before that, written in
 * order at the start. No caller waits for another track to begin, only for a write in progress: the muxer is
 * touched under one lock.
 */
internal class MuxerGate<F>(
    private val muxer: SampleMuxer<F>,
    private val expected: Int,
) {
    private class Held(
        val track: Int,
        val data: ByteBuffer,
        val micros: Long,
        val flags: Int,
    )

    private val lock = Any()
    private val waiting = ArrayDeque<Held>()
    private var tracks = 0
    private var started = false
    private var released = false

    /** Adds a track and gives its number; the last expected one starts the muxer and writes what waited. */
    fun addTrack(format: F): Int =
        synchronized(lock) {
            check(tracks < expected) { "a track more than the film's $expected" }
            val track = muxer.addTrack(format)
            tracks++
            if (tracks == expected) {
                muxer.start()
                started = true
                while (true) {
                    val held = waiting.removeFirstOrNull() ?: break
                    muxer.write(held.track, held.data, held.micros, held.flags)
                }
            }
            track
        }

    /** Writes a sample, or keeps a copy of it until the muxer starts: [data] is the caller's again on return. */
    fun write(
        track: Int,
        data: ByteBuffer,
        micros: Long,
        flags: Int,
    ) = synchronized(lock) {
        if (started) {
            muxer.write(track, data, micros, flags)
        } else {
            val copy = ByteBuffer.allocate(data.remaining()).put(data.duplicate())
            copy.flip()
            waiting += Held(track, copy, micros, flags)
        }
    }

    /** Finishes the file once every track has ended. A film whose tracks never all came has no file to finish. */
    fun stop() =
        synchronized(lock) {
            if (!started) throw FilmError.WriterFailed("the film ended before its tracks began")
            started = false
            try {
                muxer.stop()
            } catch (
                @Suppress("TooGenericExceptionCaught") error: RuntimeException,
            ) {
                throw FilmError.WriterFailed("finishing the file failed", error)
            }
        }

    /** Lets the muxer go; the file stays as it is. Safe after a failure, before the start, and to call twice. */
    fun release() {
        synchronized(lock) {
            if (released) return
            released = true
            waiting.clear()
            if (started) runCatching { muxer.stop() }
            started = false
            runCatching { muxer.release() }
        }
    }
}

/** `MediaMuxer` writing an MP4 file, as the gate's muxer. */
internal class Mp4SampleMuxer(
    output: File,
) : SampleMuxer<MediaFormat> {
    private val muxer = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val info = MediaCodec.BufferInfo()

    override fun addTrack(format: MediaFormat): Int = muxer.addTrack(format)

    override fun start() = muxer.start()

    override fun write(
        track: Int,
        data: ByteBuffer,
        micros: Long,
        flags: Int,
    ) {
        info.set(data.position(), data.remaining(), micros, flags)
        muxer.writeSampleData(track, data, info)
    }

    override fun stop() = muxer.stop()

    override fun release() = muxer.release()
}
