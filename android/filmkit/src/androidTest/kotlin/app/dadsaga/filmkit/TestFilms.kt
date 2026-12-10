package app.dadsaga.filmkit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.Image
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import java.io.File

/** Films for the writer's tests on a device, and the means to read every frame of one back. */
internal object TestFilms {
    /** The longest film `contract/rules/saga-film-timing.json` times, as Swift counts its clips and fades. */
    fun longestGoldenFilm(): Pair<String, List<Pair<Int, Int?>>> {
        val text =
            InstrumentationRegistry.getInstrumentation().context.assets.open("saga-film-timing.json").use {
                it.readBytes().decodeToString()
            }
        val films = JSONObject(text).getJSONArray("films")
        val longest = (0 until films.length()).map(films::getJSONObject).maxBy { it.getInt("frameCount") }
        val clips = longest.getJSONArray("clips")
        return longest.getString("name") to
            (0 until clips.length()).map(clips::getJSONObject).map {
                it.getInt("frames") to it.optInt("transitionFrames", -1).takeIf { frames -> frames >= 0 }
            }
    }

    /**
     * A film of [clips] (frames and the fade asked for): every other clip a photo as large as the store keeps one,
     * gliding in or out, every third a card over it or over black, as a saga film mixes them.
     */
    fun timeline(
        clips: List<Pair<Int, Int?>>,
        spec: FilmSpec = FilmSpec.VERTICAL,
        failAt: Int? = null,
        failCardAt: Int? = null,
        music: FilmMusic? = null,
    ): FilmTimeline =
        FilmTimeline(
            spec,
            clips.mapIndexed { index, (frames, fade) ->
                val picture =
                    if (index % 2 == 1) {
                        FilmPicture.Image {
                            check(index != failAt) { "photo $index can't be read" }
                            FilmPhoto(photo(index))
                        }
                    } else {
                        FilmPicture.Solid(FilmColor(0.08, 0.07, 0.11))
                    }
                val closeUp = FilmCamera(1.12, 0.5, 0.45)
                FilmClip(
                    frames,
                    picture,
                    if (index % 4 ==
                        1
                    ) {
                        FilmMotion.KenBurns(FilmCamera(), closeUp)
                    } else {
                        FilmMotion.KenBurns(closeUp, FilmCamera())
                    },
                    overlay =
                        if (index % 3 == 0) {
                            {
                                check(index != failCardAt) { "card $index can't be drawn" }
                                card(spec, index)
                            }
                        } else {
                            null
                        },
                    transitionIn = fade?.let(FilmTransition::Crossfade) ?: FilmTransition.Cut,
                )
            },
            music,
        )

    /** A photo 2048 pixels on its longest side, portrait and landscape in turn, with a gradient and a corner tell. */
    private fun photo(index: Int): Bitmap {
        val (width, height) = if (index % 3 == 0) 2048 to 1536 else 1536 to 2048
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val hue = index * 37f % 360
        val paint =
            Paint().apply {
                shader =
                    LinearGradient(
                        0f,
                        0f,
                        width.toFloat(),
                        height.toFloat(),
                        Color.HSVToColor(floatArrayOf(hue, 0.6f, 0.9f)),
                        Color.HSVToColor(floatArrayOf((hue + 120) % 360, 0.7f, 0.4f)),
                        Shader.TileMode.CLAMP,
                    )
            }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        canvas.drawRect(0f, 0f, width / 8f, height / 8f, Paint().apply { color = Color.WHITE })
        return bitmap
    }

    /** A card's words at the film's size, transparent where the picture shows, as a card is drawn (4.4a). */
    private fun card(
        spec: FilmSpec,
        index: Int,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(spec.width, spec.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawRect(
            0f,
            spec.height * 0.6f,
            spec.width.toFloat(),
            spec.height.toFloat(),
            Paint().apply {
                color =
                    0xD6000000.toInt()
            },
        )
        val ink =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = spec.width * 0.085f
            }
        canvas.drawText("Το πρώτο χαμόγελο $index", spec.width * 0.07f, spec.height * 0.75f, ink)
        return bitmap
    }

    /** Each frame's number in 12 squares of 32 pixels along the top, white for a 1: a reader checks every frame. */
    val marker =
        FilmFrameHook { canvas, number ->
            check(number < 1 shl BITS) { "frame $number past the marker's $BITS bits" }
            val paint = Paint()
            for (bit in 0 until BITS) {
                paint.color = if (number shr bit and 1 == 1) Color.WHITE else Color.BLACK
                canvas.drawRect(bit * SQUARE, 0f, bit * SQUARE + SQUARE, SQUARE, paint)
            }
        }

    /** What a written film holds, frame by frame. */
    class ReadBack(
        val format: MediaFormat,
        /** Each picture's marker, in the order the file plays them. */
        val numbers: List<Int>,
        /** Each picture's time in microseconds, in the same order. */
        val times: List<Long>,
        /** Each picture's Y, Cb and Cr at each of the points asked for, in the same order. */
        val colours: List<List<Yuv>>,
    )

    /** A pixel as the film keeps it: BT.709, limited range, 16 to 235 for Y and 16 to 240 for Cb and Cr. */
    data class Yuv(
        val y: Int,
        val cb: Int,
        val cr: Int,
    )

    /**
     * Decodes every picture of [file], reads its marker back from the luma of each square's middle, and the colour at
     * each of [points] (x, y in the film's pixels).
     */
    fun readBack(
        file: File,
        points: List<Pair<Int, Int>> = emptyList(),
    ): ReadBack {
        val extractor = MediaExtractor().apply { setDataSource(file.path) }
        val track =
            (0 until extractor.trackCount).first {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/")
            }
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        val decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        decoder.configure(format, null, null, 0)
        decoder.start()
        val frames = mutableListOf<Frame>()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        try {
            while (!outputDone) {
                if (!inputDone) inputDone = feed(decoder, extractor)
                val output = decoder.dequeueOutputBuffer(info, TIMEOUT_US)
                if (output >= 0) {
                    if (info.size > 0) frames += frame(decoder, output, info.presentationTimeUs, points)
                    decoder.releaseOutputBuffer(output, false)
                    outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                }
            }
        } finally {
            decoder.stop()
            decoder.release()
            extractor.release()
        }
        return ReadBack(format, frames.map { it.number }, frames.map { it.time }, frames.map { it.colours })
    }

    /** Gives the decoder the file's next sample, if it has room; true once the file is all given. */
    private fun feed(
        decoder: MediaCodec,
        extractor: MediaExtractor,
    ): Boolean {
        val input = decoder.dequeueInputBuffer(TIMEOUT_US)
        val size = if (input < 0) 0 else extractor.readSampleData(decoder.getInputBuffer(input)!!, 0)
        when {
            input < 0 -> {
                Unit
            }

            size < 0 -> {
                decoder.queueInputBuffer(input, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }

            else -> {
                decoder.queueInputBuffer(input, 0, size, extractor.sampleTime, 0)
                extractor.advance()
            }
        }
        return input >= 0 && size < 0
    }

    /** The frame number the marker drew on [image], from the luma of each square's middle. */
    private fun marker(image: Image): Int {
        val luma = image.planes[0]
        return (0 until BITS).sumOf { bit ->
            val x = (bit * SQUARE + SQUARE / 2).toInt()
            val y = (SQUARE / 2).toInt()
            val value = luma.buffer.get(y * luma.rowStride + x * luma.pixelStride).toInt() and 0xFF
            if (value > MID_LUMA) 1 shl bit else 0
        }
    }

    private class Frame(
        val number: Int,
        val time: Long,
        val colours: List<Yuv>,
    )

    private fun frame(
        decoder: MediaCodec,
        output: Int,
        time: Long,
        points: List<Pair<Int, Int>>,
    ) = decoder.getOutputImage(output)!!.use { image ->
        Frame(marker(image), time, points.map { (x, y) -> colour(image, x, y) })
    }

    private fun colour(
        image: Image,
        x: Int,
        y: Int,
    ): Yuv {
        fun sample(
            plane: Int,
            atX: Int,
            atY: Int,
        ): Int {
            val pixels = image.planes[plane]
            return pixels.buffer.get(atY * pixels.rowStride + atX * pixels.pixelStride).toInt() and 0xFF
        }
        return Yuv(sample(0, x, y), sample(1, x / 2, y / 2), sample(2, x / 2, y / 2))
    }

    private const val BITS = 12
    private const val SQUARE = 32f
    private const val MID_LUMA = 128
    private const val TIMEOUT_US = 10_000L
}
