package app.dadsaga.presentation.film

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.LocaleList
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Photos and music made in the test: no photo of a person and no track is committed (ADR-0121 §6). */
internal object FilmTestMedia {
    /** A flat photo of [color], [width] × [height], as a JPEG; with [faces] drawn faces across its upper middle. */
    fun photo(
        width: Int,
        height: Int,
        color: Int,
        faces: Int = 0,
    ): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(color)
        val eyes = width / 14f
        for (index in 0 until faces) {
            canvas.save()
            canvas.translate(width * (index + 1f) / (faces + 1), height * 0.4f)
            canvas.scale(eyes, eyes)
            face(canvas)
            canvas.restore()
        }
        return ByteArrayOutputStream()
            .also { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
            .toByteArray()
            .also { bitmap.recycle() }
    }

    /** A face the platform's detector finds, its eyes one unit apart: `:data`'s `DrawnFaces`, simplified. */
    private fun face(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(52, 36, 28)
        canvas.drawOval(RectF(-1.25f, -1.45f, 1.25f, 1.2f), paint)
        paint.color = Color.rgb(236, 196, 168)
        canvas.drawOval(RectF(-1.05f, -1.0f, 1.05f, 1.75f), paint)
        for (side in listOf(-0.5f, 0.5f)) {
            paint.color = Color.rgb(170, 120, 98)
            canvas.drawOval(RectF(side - 0.3f, -0.17f, side + 0.3f, 0.17f), paint)
            paint.color = Color.WHITE
            canvas.drawOval(RectF(side - 0.2f, -0.09f, side + 0.2f, 0.09f), paint)
            paint.color = Color.rgb(40, 28, 24)
            canvas.drawCircle(side, 0f, 0.1f, paint)
            paint.color = Color.rgb(52, 36, 28)
            canvas.drawRect(side - 0.3f, -0.33f, side + 0.3f, -0.24f, paint)
        }
        paint.color = Color.rgb(150, 70, 70)
        canvas.drawOval(RectF(-0.4f, 1.0f, 0.4f, 1.17f), paint)
    }

    /** A stereo 44.1 kHz sine as a 16-bit WAV file, as long as [seconds]. */
    fun tone(
        file: File,
        seconds: Double,
    ): File {
        val frames = (seconds * RATE).roundToInt()
        val body = ByteBuffer.allocate(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (frame in 0 until frames) {
            val sample = (sin(2 * PI * HZ * frame / RATE) * Short.MAX_VALUE / 2).toInt().toShort()
            body.putShort(sample).putShort(sample)
        }
        val header =
            ByteBuffer
                .allocate(HEADER)
                .order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".toByteArray())
                .putInt(HEADER - 8 + frames * 4)
                .put("WAVEfmt ".toByteArray())
                .putInt(16)
                .putShort(1)
                .putShort(2)
                .putInt(RATE)
                .putInt(RATE * 4)
                .putShort(4)
                .putShort(16)
                .put("data".toByteArray())
                .putInt(frames * 4)
        file.outputStream().use {
            it.write(header.array())
            it.write(body.array())
        }
        return file
    }

    /** The context in [language], as the app's own language would give it. */
    fun inLanguage(
        context: Context,
        language: String,
    ): Context =
        context.createConfigurationContext(
            Configuration(context.resources.configuration).apply {
                setLocales(LocaleList(Locale.forLanguageTag(language)))
            },
        )

    private const val QUALITY = 90
    private const val RATE = 44_100
    private const val HZ = 440.0
    private const val HEADER = 44
}
