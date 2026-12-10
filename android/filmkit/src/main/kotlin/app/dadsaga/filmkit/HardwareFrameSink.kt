package app.dadsaga.filmkit

import android.graphics.Canvas
import android.graphics.HardwareRenderer
import android.graphics.RenderNode
import android.view.Surface
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

/** Draws over every frame of the film after its picture: the read-back test's frame numbers. Never set in the app. */
internal fun interface FilmFrameHook {
    fun onFrame(
        canvas: Canvas,
        number: Int,
    )
}

/**
 * Draws each frame into a [RenderNode] and hands it to the encoder's surface through a [HardwareRenderer], paced at
 * the film's rate (ADR-0118 §1, §2). A frame the renderer reports as dropped is drawn again, so none goes missing;
 * the last is waited for until it is presented, so the encoder has it before its input ends. Not thread-safe: one
 * thread draws every frame and closes it.
 */
internal class HardwareFrameSink(
    private val spec: FilmSpec,
    surface: Surface,
    private val frameCount: Int,
    private val hook: FilmFrameHook?,
) : FrameSink<BitmapShot> {
    private val painter = FilmPainter(spec)
    private val pacer = FramePacer(spec.framesPerSecond)
    private val node = RenderNode("film").apply { setPosition(0, 0, spec.width, spec.height) }
    private val renderer =
        HardwareRenderer().also { renderer ->
            writing("starting the renderer", onFailure = renderer::destroy) {
                renderer.setContentRoot(node)
                renderer.setSurface(surface)
                renderer.isOpaque = true
                renderer.start()
            }
        }
    private var vsync = 0L

    /** How many times a frame was reported dropped and drawn again. */
    var redrawn = 0
        private set

    override suspend fun draw(
        number: Int,
        shot: BitmapShot,
        local: Int,
        fade: Fade<BitmapShot>?,
    ) {
        val canvas = node.beginRecording()
        try {
            painter.draw(canvas, shot, local, fade)
            hook?.onFrame(canvas, number)
        } finally {
            node.endRecording()
        }
        val wait = pacer.wait(number, System.nanoTime())
        if (wait > 0) delay((wait + NANOS_PER_MILLI - 1) / NANOS_PER_MILLI)
        repeat(MAX_TRIES) {
            currentCoroutineContext().ensureActive()
            if (present(number)) return
            redrawn++
        }
        throw FilmError.WriterFailed("the renderer dropped frame $number $MAX_TRIES times")
    }

    /** Draws the recorded frame on the surface; false if the renderer dropped it. */
    private fun present(number: Int): Boolean {
        vsync = pacer.vsync(System.nanoTime(), vsync)
        val result =
            writing("drawing frame $number") {
                renderer
                    .createRenderRequest()
                    .setVsyncTime(vsync)
                    .setWaitForPresent(number == frameCount - 1)
                    .syncAndDraw()
            }
        if (result and LOST != 0) throw FilmError.WriterFailed("the renderer lost the encoder's surface ($result)")
        return result and HardwareRenderer.SYNC_FRAME_DROPPED == 0
    }

    /** Lets the renderer go: before the surface is released. */
    fun close() {
        renderer.destroy()
        node.discardDisplayList()
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L

        /** How many times a frame is drawn before a renderer that keeps dropping it fails the film. */
        const val MAX_TRIES = 10
        const val LOST = HardwareRenderer.SYNC_LOST_SURFACE_REWARD_IF_FOUND or HardwareRenderer.SYNC_CONTEXT_IS_STOPPED

        /** [block], with the platform's own failure as the writer's. */
        inline fun <T> writing(
            step: String,
            onFailure: () -> Unit = {},
            block: () -> T,
        ): T =
            try {
                block()
            } catch (
                @Suppress("TooGenericExceptionCaught") error: RuntimeException,
            ) {
                onFailure()
                throw FilmError.WriterFailed("$step failed", error)
            }
    }
}
