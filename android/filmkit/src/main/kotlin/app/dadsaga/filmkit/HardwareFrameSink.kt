package app.dadsaga.filmkit

import android.graphics.Canvas
import android.graphics.HardwareRenderer
import android.graphics.RenderNode
import android.view.Surface
import kotlinx.coroutines.delay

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
        HardwareRenderer().apply {
            setContentRoot(node)
            setSurface(surface)
            isOpaque = true
            start()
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
        while (true) {
            vsync = pacer.vsync(System.nanoTime(), vsync)
            val result =
                renderer
                    .createRenderRequest()
                    .setVsyncTime(vsync)
                    .setWaitForPresent(number == frameCount - 1)
                    .syncAndDraw()
            if (result and
                (HardwareRenderer.SYNC_LOST_SURFACE_REWARD_IF_FOUND or HardwareRenderer.SYNC_CONTEXT_IS_STOPPED) !=
                0
            ) {
                throw FilmError.WriterFailed("the renderer lost the encoder's surface ($result)")
            }
            if (result and HardwareRenderer.SYNC_FRAME_DROPPED == 0) return
            redrawn++
        }
    }

    /** Lets the renderer go: before the surface is released. */
    fun close() {
        renderer.destroy()
        node.discardDisplayList()
    }

    private companion object {
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
