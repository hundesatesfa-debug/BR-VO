package com.example.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Renders high-resolution 1080×1350 (4:5 portrait) shareable motivational cards
 * completely offline using Android Canvas and shares them via FileProvider.
 */
object MotivationalCardRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1350
    private const val MARGIN = 72f

    suspend fun renderToCacheFile(
        context: Context,
        data: MotivationalCardData,
        theme: MotivationalCardTheme,
        quote: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        var bitmap: Bitmap? = null
        try {
            val cardsDir = File(context.cacheDir, "shared_cards").apply { if (!exists()) mkdirs() }
            // Prune stale card PNGs older than 24h to keep cache lean
            val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            cardsDir.listFiles()?.forEach { old ->
                if (old.lastModified() < cutoff) old.delete()
            }

            val outFile = File(cardsDir, "brvo_card_${System.currentTimeMillis()}.png")
            bitmap = renderBitmap(data, theme, quote)
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                fos.flush()
            }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            bitmap?.recycle()
        }
    }

    fun buildShareIntent(
        context: Context,
        imageFile: File,
        caption: String,
    ): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile,
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun renderBitmap(
        data: MotivationalCardData,
        theme: MotivationalCardTheme,
        quote: String,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Deep gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                WIDTH.toFloat(),
                HEIGHT.toFloat(),
                theme.startArgb,
                theme.endArgb,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

        // Subtle atmospheric radial glow orbs
        val glowTop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH * 0.85f,
                HEIGHT * 0.14f,
                460f,
                theme.glowArgb,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(WIDTH * 0.85f, HEIGHT * 0.14f, 460f, glowTop)

        val glowBottom = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH * 0.12f,
                HEIGHT * 0.88f,
                380f,
                Color.argb(46, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(WIDTH * 0.12f, HEIGHT * 0.88f, 380f, glowBottom)

        // Soft geometric border frame
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(48, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(36f, 36f, WIDTH - 36f, HEIGHT - 36f), 44f, 44f, framePaint)

        // Top row: Brand pill + Tier pill
        val brandPillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, 255, 255, 255)
        }
        val brandRect = RectF(MARGIN, 84f, MARGIN + 240f, 146f)
        canvas.drawRoundRect(brandRect, 31f, 31f, brandPillBg)
        val brandTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("BR@VO", MARGIN + 34f, 126f, brandTextPaint)

        val tierPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentArgb
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.08f
        }
        canvas.drawText(data.tier.badgeText, WIDTH - MARGIN, 124f, tierPaint)

        // Subject & exam title
        val subjectPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText("${data.subjectLabel} • ${data.formattedDate}", MARGIN, 224f, subjectPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 56f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder
            .obtain(data.examTitle, 0, data.examTitle.length, titlePaint, (WIDTH - MARGIN * 2).toInt())
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(MARGIN, 250f)
        titleLayout.draw(canvas)
        canvas.restore()

        val afterTitleY = 250f + titleLayout.height + 24f

        val scholarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentArgb
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(data.studentName, MARGIN, afterTitleY + 26f, scholarPaint)

        // Center circular score gauge
        val ringCenterX = WIDTH / 2f
        val ringCenterY = 590f
        val ringRadius = 152f
        val ringRect = RectF(
            ringCenterX - ringRadius,
            ringCenterY - ringRadius,
            ringCenterX + ringRadius,
            ringCenterY + ringRadius,
        )
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 28f
            color = Color.argb(45, 255, 255, 255)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawOval(ringRect, trackPaint)

        val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 28f
            color = theme.accentArgb
            strokeCap = Paint.Cap.ROUND
        }
        val sweepAngle = (data.percent / 100f) * 360f
        canvas.drawArc(ringRect, -90f, sweepAngle, false, progressPaint)

        val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 92f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${data.percent}%", ringCenterX, ringCenterY + 20f, pctPaint)

        val marksInsidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255)
            textSize = 30f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${data.marksSummary} Marks", ringCenterX, ringCenterY + 68f, marksInsidePaint)

        // 3 clear stat tiles: Questions | Time | Marks
        val tileTop = 795f
        val tileHeight = 166f
        val gap = 22f
        val tileWidth = (WIDTH - MARGIN * 2 - gap * 2) / 3f

        drawStatTile(
            canvas = canvas,
            rect = RectF(MARGIN, tileTop, MARGIN + tileWidth, tileTop + tileHeight),
            label = "QUESTIONS",
            value = "${data.totalQuestions}",
            sublabel = "Total items",
        )
        drawStatTile(
            canvas = canvas,
            rect = RectF(MARGIN + tileWidth + gap, tileTop, MARGIN + tileWidth * 2 + gap, tileTop + tileHeight),
            label = "TIME TAKEN",
            value = data.formattedDuration,
            sublabel = data.paceLabel,
        )
        drawStatTile(
            canvas = canvas,
            rect = RectF(MARGIN + (tileWidth + gap) * 2, tileTop, WIDTH - MARGIN, tileTop + tileHeight),
            label = "MARKS GOT",
            value = data.marksSummary,
            sublabel = "${data.percent}% score",
        )

        // Mini breakdown strip (Correct / Wrong / Skipped)
        val stripY = 1002f
        val breakdownText = "${data.correctCount} Correct   •   ${data.wrongCount} Wrong   •   ${data.skippedCount} Skipped"
        val breakdownPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(breakdownText, WIDTH / 2f, stripY, breakdownPaint)

        // Motivational quote container
        val quoteRect = RectF(MARGIN, 1044f, WIDTH - MARGIN, 1218f)
        val quoteBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(38, 0, 0, 0)
        }
        canvas.drawRoundRect(quoteRect, 28f, 28f, quoteBg)

        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 31f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val quoteText = "“$quote”"
        val quoteLayout = StaticLayout.Builder
            .obtain(quoteText, 0, quoteText.length, quotePaint, (quoteRect.width() - 64f).toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(3)
            .setLineSpacing(6f, 1.0f)
            .build()
        canvas.save()
        val qTop = quoteRect.top + ((quoteRect.height() - quoteLayout.height) / 2f).coerceAtLeast(16f)
        canvas.translate(quoteRect.left + 32f, qTop)
        quoteLayout.draw(canvas)
        canvas.restore()

        // Footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 255, 255, 255)
            textSize = 24f
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.04f
        }
        canvas.drawText(
            "Train smarter with BR@VO • Grade 12 ESSLCE Prep",
            WIDTH / 2f,
            1280f,
            footerPaint,
        )

        return bmp
    }

    private fun drawStatTile(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        sublabel: String,
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(36, 255, 255, 255)
        }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.argb(56, 255, 255, 255)
        }
        canvas.drawRoundRect(rect, 26f, 26f, bg)
        canvas.drawRoundRect(rect, 26f, 26f, border)

        val cx = rect.centerX()
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 255, 255, 255)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.08f
        }
        canvas.drawText(label, cx, rect.top + 46f, labelPaint)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (value.length > 7) 36f else 44f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(value, cx, rect.top + 104f, valuePaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 255, 255, 255)
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(sublabel, cx, rect.top + 140f, subPaint)
    }
}
