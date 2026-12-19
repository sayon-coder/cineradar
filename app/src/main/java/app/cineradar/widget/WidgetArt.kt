package app.cineradar.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import app.cineradar.R
import java.util.Locale
import kotlin.random.Random

/** Everything the card needs to draw itself. */
data class CardInfo(
    val title: String,
    val language: String?,
    val dateText: String,
    val days: Long?,
    val statusText: String?,
    val badge: String,
    val scrim: Int,
    val accent: Int
)

/**
 * Draws the entire widget as one bitmap. Glance cannot directly render gradients,
 * blends, grain, custom fonts, or arcs. 768x384 px stays under the RemoteViews
 * bitmap memory limit. The widget supplies a contentDescription for TalkBack.
 */
object WidgetArt {
    private const val W = 768
    private const val H = 384
    private const val RADIUS = 60f
    private const val PAD = 40f
    private const val HOT_PINK = 0xFFFF3D7F.toInt()

    fun compose(context: Context, poster: Bitmap?, info: CardInfo): Bitmap {
        val font = ResourcesCompat.getFont(context, R.font.bebas_neue) ?: Typeface.DEFAULT_BOLD
        val full = RectF(0f, 0f, W.toFloat(), H.toFloat())
        val content = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(content)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val base = ColorUtils.blendARGB(info.scrim, Color.BLACK, 0.45f)
        val posterPanel = RectF(W * 0.42f, 0f, W.toFloat(), H.toFloat())

        if (poster != null && !poster.isRecycled) {
            canvas.drawColor(base)

            // Colour glow from the poster itself.
            paint.alpha = 190
            val glow = softBlur(poster)
            drawCover(canvas, glow, full, 0.3f, paint)
            glow.recycle()
            paint.alpha = 255

            // Slightly punchier poster on the right.
            paint.colorFilter = ColorMatrixColorFilter(
                ColorMatrix().apply { setSaturation(1.2f) }
            )
            drawCover(canvas, poster, posterPanel, 0.2f, paint)
            paint.colorFilter = null

            // Duotone wash (poster accent / pink) over the poster.
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
            paint.shader = LinearGradient(
                posterPanel.right, posterPanel.top, posterPanel.left, posterPanel.bottom,
                ColorUtils.setAlphaComponent(info.accent, 190),
                ColorUtils.setAlphaComponent(0xFFB5179E.toInt(), 170),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(posterPanel, paint)
            paint.shader = null
            paint.xfermode = null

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

        // Vignette and bottom shade.
        paint.shader = RadialGradient(
            W / 2f, H / 2f, W * 0.75f,
            Color.TRANSPARENT, Color.argb(120, 0, 0, 0),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(full, paint)
        paint.shader = LinearGradient(
            0f, H * 0.45f, 0f, H.toFloat(),
            Color.TRANSPARENT, Color.argb(150, 0, 0, 0),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(full, paint)

        // Fine film grain.
        val random = Random(info.title.hashCode())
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

        drawInfo(canvas, font, info)

        // Anti-aliased rounded corners on every Android version.
        val output = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val mask = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(content, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        Canvas(output).drawRoundRect(full, RADIUS, RADIUS, mask)
        content.recycle()
        return output
    }

    private fun drawInfo(canvas: Canvas, font: Typeface, info: CardInfo) {
        val white = Color.WHITE
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font }
        val glass = Paint(Paint.ANTI_ALIAS_FLAG)

        // Brand.
        text.textSize = 30f
        text.letterSpacing = 0.25f
        text.color = info.accent
        canvas.drawText("CINERADAR", PAD, 56f, text)

        // Title: largest size that fits in no more than two lines.
        val width = (W * 0.44f).toInt()
        val title = info.title.uppercase(Locale.ENGLISH)
        text.color = white
        text.letterSpacing = 0.02f
        var titleLayout: StaticLayout? = null
        var size = 96f
        while (size >= 40f) {
            text.textSize = size
            val candidate = buildLayout(title, text, width, false)
            val fits = candidate.lineCount <= 2 &&
                candidate.height <= 128 &&
                (0 until candidate.lineCount).all { candidate.getLineWidth(it) <= width }
            if (fits) {
                titleLayout = candidate
                break
            }
            size -= 4f
        }
        val finalTitleLayout = titleLayout ?: run {
            text.textSize = 40f
            buildLayout(title, text, width, true)
        }
        canvas.save()
        canvas.translate(PAD, 70f)
        finalTitleLayout.draw(canvas)
        canvas.restore()

        // Glass chips: date and language.
        var x = PAD
        fun chip(label: String) {
            text.textSize = 26f
            text.letterSpacing = 0.12f
            text.color = white
            val chipWidth = text.measureText(label) + 28f
            val rect = RectF(x, 206f, x + chipWidth, 246f)
            glass.style = Paint.Style.FILL
            glass.color = Color.argb(46, 255, 255, 255)
            canvas.drawRoundRect(rect, 20f, 20f, glass)
            glass.style = Paint.Style.STROKE
            glass.strokeWidth = 1.5f
            glass.color = Color.argb(80, 255, 255, 255)
            canvas.drawRoundRect(rect, 20f, 20f, glass)
            canvas.drawText(label, x + 14f, 235f, text)
            x += chipWidth + 10f
        }
        chip(info.dateText)
        info.language?.let { chip(it) }

        // Countdown: progress ring + number, or a status line.
        val centerY = 306f
        val days = info.days
        if (days != null) {
            val urgent = days <= 7
            val color = if (urgent) HOT_PINK else info.accent
            val radius = 40f
            val centerX = PAD + radius + 4f
            val oval = RectF(
                centerX - radius, centerY - radius,
                centerX + radius, centerY + radius
            )
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 9f
                strokeCap = Paint.Cap.ROUND
            }
            ring.color = Color.argb(70, 255, 255, 255)
            canvas.drawArc(oval, 0f, 360f, false, ring)

            val sweep = 360f * (1f - (days / 60f).coerceIn(0f, 1f))
                .coerceAtLeast(0.04f)
            if (urgent) {
                val glow = Paint(ring).apply {
                    this.color = Color.argb(
                        200, Color.red(color), Color.green(color), Color.blue(color)
                    )
                    maskFilter = BlurMaskFilter(16f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawArc(oval, -90f, sweep, false, glow)
            }
            ring.color = color
            canvas.drawArc(oval, -90f, sweep, false, ring)

            text.textSize = 56f
            text.letterSpacing = 0f
            text.color = white
            text.textAlign = Paint.Align.CENTER
            canvas.drawText(days.toString(), centerX, centerY + 20f, text)
            text.textAlign = Paint.Align.LEFT
            text.textSize = 40f
            text.letterSpacing = 0.08f
            text.color = color
            canvas.drawText(
                if (days == 1L) "DAY" else "DAYS",
                centerX + radius + 18f,
                centerY + 2f,
                text
            )
            text.textSize = 28f
            text.color = Color.argb(205, 255, 255, 255)
            canvas.drawText("TO GO", centerX + radius + 18f, centerY + 32f, text)
        } else {
            text.letterSpacing = 0.06f
            text.color = info.accent
            val label = info.statusText.orEmpty()
            var statusSize = 50f
            text.textSize = statusSize
            while (text.measureText(label) > W * 0.44f && statusSize > 24f) {
                statusSize -= 2f
                text.textSize = statusSize
            }
            canvas.drawText(label, PAD, centerY + 16f, text)
        }

        // Top-right badge, over the poster.
        text.textSize = 24f
        text.letterSpacing = 0.14f
        text.color = white
        val badgeWidth = text.measureText(info.badge) + 30f
        val badgeRect = RectF(W - PAD - badgeWidth, 30f, W - PAD, 68f)
        glass.style = Paint.Style.FILL
        glass.color = Color.argb(110, 0, 0, 0)
        canvas.drawRoundRect(badgeRect, 19f, 19f, glass)
        glass.style = Paint.Style.STROKE
        glass.strokeWidth = 1.5f
        glass.color = Color.argb(90, 255, 255, 255)
        canvas.drawRoundRect(badgeRect, 19f, 19f, glass)
        canvas.drawText(info.badge, badgeRect.left + 15f, 56f, text)
    }

    private fun buildLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        ellipsize: Boolean
    ): StaticLayout {
        val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 0.92f)
        if (ellipsize) {
            builder.setEllipsize(TextUtils.TruncateAt.END).setMaxLines(2)
        }
        return builder.build()
    }

    /** Fill [dst] with [bmp] (crop, no distortion). focusY: 0 = top, 1 = bottom. */
    private fun drawCover(
        canvas: Canvas,
        bmp: Bitmap,
        dst: RectF,
        focusY: Float,
        paint: Paint
    ) {
        val scale = maxOf(dst.width() / bmp.width, dst.height() / bmp.height)
        val sourceWidth = dst.width() / scale
        val sourceHeight = dst.height() / scale
        val sourceX = (bmp.width - sourceWidth) / 2f
        val sourceY = (bmp.height - sourceHeight) * focusY
        canvas.drawBitmap(
            bmp,
            Rect(
                sourceX.toInt(),
                sourceY.toInt(),
                (sourceX + sourceWidth).toInt(),
                (sourceY + sourceHeight).toInt()
            ),
            dst,
            paint
        )
    }

    /** Cheap blur for minSdk 26: shrink hard, then enlarge with filtering. */
    private fun softBlur(source: Bitmap): Bitmap {
        val width = 32
        val height = (32f * source.height / source.width).toInt().coerceAtLeast(8)
        val tiny = Bitmap.createScaledBitmap(source, width, height, true)
        val blurred = Bitmap.createScaledBitmap(tiny, width * 4, height * 4, true)
        if (blurred !== tiny) tiny.recycle()
        return blurred
    }
}
