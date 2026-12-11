package app.dadsaga.data.photoanalysis

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import java.io.ByteArrayOutputStream

/**
 * Photos made in the test, so no photo of a person is committed (ADR-0120 §6): faces drawn as the platform's detector
 * needs them, two dark eyes under brows on a shaded oval of skin, with a nose and a mouth.
 */
object DrawnFaces {
    /** A face to draw: the point between its eyes, how far apart they are, and how it is turned, in degrees. */
    data class Drawn(
        val midX: Float,
        val midY: Float,
        val eyeDistance: Float,
        val degrees: Float = 0f,
    )

    /** A JPEG of [width] × [height] with [faces] on a plain wall. */
    fun jpeg(
        width: Int,
        height: Int,
        faces: List<Drawn>,
    ): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(WALL)
        faces.forEach { face ->
            canvas.save()
            canvas.rotate(face.degrees, face.midX, face.midY)
            canvas.translate(face.midX, face.midY)
            canvas.scale(face.eyeDistance, face.eyeDistance)
            draw(canvas)
            canvas.restore()
        }
        return ByteArrayOutputStream()
            .also { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
            .toByteArray()
            .also { bitmap.recycle() }
    }

    /** One face with the point between its eyes at the origin and its eyes one unit apart. */
    private fun draw(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Hair behind, then the head lit from the front.
        paint.color = HAIR
        canvas.drawOval(RectF(-1.25f, -1.45f, 1.25f, 1.2f), paint)
        paint.shader = RadialGradient(0f, 0.3f, 1.6f, SKIN, SKIN_SHADE, Shader.TileMode.CLAMP)
        canvas.drawOval(RectF(-1.05f, -1.0f, 1.05f, 1.75f), paint)
        paint.shader = null
        for (side in listOf(-0.5f, 0.5f)) {
            // The socket's shadow, the eye, its iris, and the brow over it.
            paint.color = SOCKET
            canvas.drawOval(RectF(side - 0.3f, -0.17f, side + 0.3f, 0.17f), paint)
            paint.color = Color.WHITE
            canvas.drawOval(RectF(side - 0.2f, -0.09f, side + 0.2f, 0.09f), paint)
            paint.color = IRIS
            canvas.drawCircle(side, 0f, 0.1f, paint)
            paint.color = HAIR
            canvas.drawRect(side - 0.3f, -0.33f, side + 0.3f, -0.24f, paint)
        }
        paint.color = SOCKET
        canvas.drawOval(RectF(-0.22f, 0.5f, 0.22f, 0.72f), paint)
        paint.color = SKIN
        canvas.drawOval(RectF(-0.14f, 0.1f, 0.14f, 0.62f), paint)
        paint.color = MOUTH
        canvas.drawOval(RectF(-0.4f, 1.0f, 0.4f, 1.17f), paint)
    }

    private const val QUALITY = 92
    private val WALL = Color.rgb(196, 204, 210)
    private val HAIR = Color.rgb(52, 36, 28)
    private val SKIN = Color.rgb(236, 196, 168)
    private val SKIN_SHADE = Color.rgb(190, 140, 112)
    private val SOCKET = Color.rgb(170, 120, 98)
    private val IRIS = Color.rgb(40, 28, 24)
    private val MOUTH = Color.rgb(150, 70, 70)
}
