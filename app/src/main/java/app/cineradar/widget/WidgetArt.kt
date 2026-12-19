package app.cineradar.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.graphics.ColorUtils
import kotlin.random.Random

/**
 * Draws the widget background as one small bitmap because Glance cannot directly
 * render gradients, blur, grain, or masked images. Text remains real Glance text.
 * 720x360 px stays comfortably below the RemoteViews bitmap memory limit.
 */
object WidgetArt {
    private const val W = 720
    private const val H = 360
    private const val RADIUS = 56f

    fun compose(poster: Bitmap?, scrimColor: Int, seed: Int): Bitmap {
        val full = RectF(0f, 0f, W.toFloat(), H.toFloat())
        val content = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(content)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (poster != null && !poster.isRecycled) {
            val base = ColorUtils.blendARGB(scrimColor, Color.BLACK, 0.45f)
            canvas.drawColor(base)

            // Soft colour glow from the poster.
            paint.alpha = 190
            drawCover(canvas, softBlur(poster), full, 0.3f, paint)
            paint.alpha = 255

            // Sharp poster on the right side of the card.
            drawCover(canvas, poster, RectF(W * 0.42f, 0f, W.toFloat(), H.toFloat()), 0.2f, paint)

            // Fade the poster into the dark text area.
            paint.shader = LinearGradient(
                0f, 0f, W * 0.70f, 0f,
                intArrayOf(
                    ColorUtils.setAlphaComponent(base, 255),
                    ColorUtils.setAlphaComponent(base, 235),
                    ColorUtils.setAlphaComponent(base, 0)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(full, paint)
            paint.shader = null
        } else {
            // Gradient fallback when no verified poster is available.
            paint.shader = LinearGradient(
                0f, H.toFloat(), W.toFloat(), 0f,
                intArrayOf(0xFF3B1A78.toInt(), 0xFFC2347A.toInt(), 0xFFFF8A3D.toInt()),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(full, paint)
            paint.shader = RadialGradient(
                W * 0.82f, H * 0.3f, H * 0.9f,
                Color.argb(90, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(full, paint)
            paint.shader = null
        }

        // Subtle shade behind the countdown row.
        paint.shader = LinearGradient(
            0f, H * 0.45f, 0f, H.toFloat(),
            Color.TRANSPARENT, Color.argb(170, 0, 0, 0),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(full, paint)
        paint.shader = null

        // Fine film grain for a less flat, more tactile finish.
        val random = Random(seed)
        val tile = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(96 * 96) {
            val value = random.nextInt(256)
            Color.argb(random.nextInt(10, 26), value, value, value)
        }
        tile.setPixels(pixels, 0, 96, 0, 0, 96, 96)
        paint.shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        canvas.drawRect(full, paint)
        paint.shader = null
        tile.recycle()

        // Anti-aliased rounded corners work across Android versions.
        val output = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        Canvas(output).drawRoundRect(full, RADIUS, RADIUS, mask)
        content.recycle()
        return output
    }

    /** Fill [destination] with [bitmap] without distortion. focusY: 0 = top, 1 = bottom. */
    private fun drawCover(
        canvas: Canvas,
        bitmap: Bitmap,
        destination: RectF,
        focusY: Float,
        paint: Paint
    ) {
        val scale = maxOf(destination.width() / bitmap.width, destination.height() / bitmap.height)
        val sourceWidth = destination.width() / scale
        val sourceHeight = destination.height() / scale
        val sourceX = (bitmap.width - sourceWidth) / 2f
        val sourceY = (bitmap.height - sourceHeight) * focusY
        canvas.drawBitmap(
            bitmap,
            Rect(
                sourceX.toInt(),
                sourceY.toInt(),
                (sourceX + sourceWidth).toInt(),
                (sourceY + sourceHeight).toInt()
            ),
            destination,
            paint
        )
    }

    /** Cheap blur for minSdk 26: shrink the image, then enlarge it with filtering. */
    private fun softBlur(source: Bitmap): Bitmap {
        val width = 32
        val height = (32f * source.height / source.width).toInt().coerceAtLeast(8)
        val tiny = Bitmap.createScaledBitmap(source, width, height, true)
        val blurred = Bitmap.createScaledBitmap(tiny, width * 4, height * 4, true)
        if (blurred !== tiny) tiny.recycle()
        return blurred
    }
}
