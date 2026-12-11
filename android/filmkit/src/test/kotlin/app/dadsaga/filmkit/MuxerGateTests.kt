package app.dadsaga.filmkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.nio.ByteBuffer

/** The muxer's gate (ADR-0119 §4): the muxer starts with its last track, and what came before waits in order. */
class MuxerGateTests {
    private class Recorder(
        private val failStart: Boolean = false,
    ) : SampleMuxer<String> {
        val calls = mutableListOf<String>()

        override fun addTrack(format: String): Int =
            calls.count { it.startsWith("add") }.also { calls += "add $format" }

        override fun start() {
            check(!failStart) { "refused" }
            calls += "start"
        }

        override fun write(
            track: Int,
            data: ByteBuffer,
            micros: Long,
            flags: Int,
        ) {
            calls +=
                "write $track ${ByteArray(data.remaining()).also { data.duplicate().get(it) }.toList()} $micros $flags"
        }

        override fun stop() {
            calls += "stop"
        }

        override fun release() {
            calls += "release"
        }
    }

    private fun bytes(vararg values: Byte) = ByteBuffer.wrap(values)

    @Test
    fun `given pictures alone, when their track is added, then the muxer starts and samples go through`() {
        val muxer = Recorder()
        val gate = MuxerGate(muxer, 1)

        val track = gate.addTrack("video")
        gate.write(track, bytes(1, 2), 0, 1)
        gate.stop()
        gate.release()

        assertEquals(listOf("add video", "start", "write 0 [1, 2] 0 1", "stop", "release"), muxer.calls)
    }

    @Test
    fun `given two tracks, when samples come before the second is added, then they wait and are written in order`() {
        for (order in listOf(listOf("video", "audio"), listOf("audio", "video"))) {
            val muxer = Recorder()
            val gate = MuxerGate(muxer, 2)

            val first = gate.addTrack(order[0])
            gate.write(first, bytes(1), 0, 1)
            gate.write(first, bytes(2), 33_333, 0)
            assertEquals(listOf("add ${order[0]}"), muxer.calls)
            val second = gate.addTrack(order[1])
            gate.write(second, bytes(3), 0, 1)
            gate.write(first, bytes(4), 66_666, 0)

            assertEquals(
                listOf(
                    "add ${order[0]}",
                    "add ${order[1]}",
                    "start",
                    "write 0 [1] 0 1",
                    "write 0 [2] 33333 0",
                    "write 1 [3] 0 1",
                    "write 0 [4] 66666 0",
                ),
                muxer.calls,
            )
        }
    }

    @Test
    fun `given a sample that waits, when its buffer is used again, then the gate wrote what it was given`() {
        val muxer = Recorder()
        val gate = MuxerGate(muxer, 2)
        val buffer = ByteBuffer.wrap(byteArrayOf(9, 1, 2, 9))
        buffer.position(1).limit(3)

        gate.write(gate.addTrack("video"), buffer, 0, 1)
        assertEquals(1, buffer.position())
        buffer.put(1, 7)
        gate.addTrack("audio")

        assertEquals("write 0 [1, 2] 0 1", muxer.calls.last())
    }

    @Test
    fun `given a film that failed before its second track, when released, then the muxer never stops`() {
        val muxer = Recorder()
        val gate = MuxerGate(muxer, 2)
        gate.write(gate.addTrack("video"), bytes(1), 0, 1)

        assertThrows(FilmError.WriterFailed::class.java) { gate.stop() }
        gate.release()
        gate.release()

        assertEquals(listOf("add video", "release"), muxer.calls)
    }

    @Test
    fun `given a film cancelled while being written, when released, then the muxer is stopped once and released`() {
        val muxer = Recorder()
        val gate = MuxerGate(muxer, 1)
        gate.addTrack("video")

        gate.release()
        gate.release()

        assertEquals(listOf("add video", "start", "stop", "release"), muxer.calls)
    }

    @Test
    fun `given a muxer that refuses to start, when the last track is added, then its failure comes back`() {
        val muxer = Recorder(failStart = true)
        val gate = MuxerGate(muxer, 1)

        assertThrows(IllegalStateException::class.java) { gate.addTrack("video") }
        gate.release()

        assertEquals(listOf("add video", "release"), muxer.calls)
    }

    @Test
    fun `given a finished film, when released, then the muxer is not stopped twice`() {
        val muxer = Recorder()
        val gate = MuxerGate(muxer, 1)
        gate.addTrack("video")

        gate.stop()
        gate.release()

        assertEquals(listOf("add video", "start", "stop", "release"), muxer.calls)
    }
}
