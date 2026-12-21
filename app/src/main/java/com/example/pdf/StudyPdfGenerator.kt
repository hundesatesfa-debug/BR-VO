package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.ExamQuestion
import com.example.data.SavedStudyPdf
import com.example.data.StudyPdfStore
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReviewPdfItem(
    val question: ExamQuestion,
    val userPick: String?,
    val isSkipped: Boolean,
    val explanation: String,
)

/**
 * Generates crisp, multi-page A4 study review PDFs offline using Android's
 * built-in PdfDocument API and stores them in app-internal storage until deleted.
 */
object StudyPdfGenerator {

    private const val PAGE_WIDTH = 595 // A4 @ 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN * 2).toInt()
    private const val FOOTER_Y = PAGE_HEIGHT - 24f

    fun generateReviewPdf(
        context: Context,
        store: StudyPdfStore,
        examId: String,
        examTitle: String,
        subjectName: String,
        scoreCorrect: Int,
        totalScored: Int,
        wrongCount: Int,
        skippedCount: Int,
        items: List<ReviewPdfItem>,
    ): Result<SavedStudyPdf> {
        var document: PdfDocument? = null
        var outputFile: File? = null
        return try {
            val now = System.currentTimeMillis()
            val dateText = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(Date(now))
            val cleanExamSlug = examId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64).ifBlank { "exam" }
            val safeId = "pdf_${cleanExamSlug}_$now"
            val fileName = "${cleanExamSlug}_review_$now.pdf"
            outputFile = store.resolveSafeFile(fileName)
                ?: return Result.failure(SecurityException("Invalid review PDF filename."))
            document = PdfDocument()

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(255, 237, 225)
                textSize = 11f
            }
            val questionHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(198, 40, 40)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val skippedHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(180, 95, 6)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(33, 37, 41)
                textSize = 10.5f
            }
            val answerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(27, 118, 60)
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val pickPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(176, 36, 36)
                textSize = 10f
            }
            val explainTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(230, 81, 0)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val explainBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(55, 65, 81)
                textSize = 9.8f
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(120, 128, 138)
                textSize = 9f
                textAlign = Paint.Align.CENTER
            }
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(252, 249, 246)
            }
            val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(232, 224, 216)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val headerBannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(242, 112, 48)
            }
            val explainBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(255, 246, 238)
            }

            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            var page = document.startPage(pageInfo)
            var canvas = page.canvas
            var cursorY = MARGIN

            val percent = if (totalScored > 0) ((scoreCorrect.toDouble() / totalScored.toDouble()) * 100.0).toInt().coerceIn(0, 100) else 0

            // Draw page 1 header banner
            val bannerRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cursorY + 78f)
            canvas.drawRoundRect(bannerRect, 12f, 12f, headerBannerPaint)
            canvas.drawText("BR@VO • Wrong & Skipped Review Sheet", MARGIN + 18f, cursorY + 28f, titlePaint)
            canvas.drawText("$subjectName  |  $examTitle  |  $dateText", MARGIN + 18f, cursorY + 48f, subHeaderPaint)
            canvas.drawText(
                "Score: $scoreCorrect/$totalScored ($percent%)   •   Wrong: $wrongCount   •   Skipped: $skippedCount",
                MARGIN + 18f,
                cursorY + 64f,
                subHeaderPaint,
            )
            cursorY += 96f

            fun startNewPage() {
                canvas.drawText("BR@VO Study Review • Page $pageNumber", PAGE_WIDTH / 2f, FOOTER_Y, footerPaint)
                document.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = document.startPage(pageInfo)
                canvas = page.canvas
                cursorY = MARGIN
            }

            fun measureLayout(text: String, paint: TextPaint, width: Int): StaticLayout =
                StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2.5f, 1.0f)
                    .setIncludePad(false)
                    .build()

            items.forEach { item ->
                val innerWidth = CONTENT_WIDTH - 28
                val statusText = if (item.isSkipped) {
                    "Question ${item.question.number}  •  SKIPPED"
                } else {
                    "Question ${item.question.number}  •  WRONG"
                }
                val promptLayout = measureLayout(item.question.prompt, bodyPaint, innerWidth)
                val correctOptionText = item.question.options.firstOrNull {
                    it.label.equals(item.question.correctAnswer, ignoreCase = true)
                }?.text.orEmpty()
                val userOptionText = item.question.options.firstOrNull {
                    it.label.equals(item.userPick, ignoreCase = true)
                }?.text.orEmpty()

                val pickLine = if (!item.isSkipped && !item.userPick.isNullOrBlank()) {
                    "Your answer (${item.userPick}): $userOptionText"
                } else {
                    "Your answer: (not answered)"
                }
                val pickLayout = measureLayout(pickLine, pickPaint, innerWidth)
                val correctLayout = measureLayout(
                    "Correct answer (${item.question.correctAnswer}): $correctOptionText",
                    answerPaint,
                    innerWidth,
                )
                val explainText = item.explanation.ifBlank { "No AI explanation was saved for this question." }
                val explainLayout = measureLayout(explainText, explainBodyPaint, innerWidth - 16)

                val questionSectionHeight = 14f + 16f + promptLayout.height + 8f + pickLayout.height + 4f +
                    correctLayout.height + 10f
                val cardHeight = questionSectionHeight + (16f + explainLayout.height + 14f) + 12f
                val maxUsableHeight = (PAGE_HEIGHT - 44f) - MARGIN

                if (cursorY + cardHeight > PAGE_HEIGHT - 44f && cursorY > MARGIN + 10f) {
                    startNewPage()
                }

                if (cardHeight <= maxUsableHeight) {
                    // Fits on a single page cleanly
                    val cardBottom = cursorY + cardHeight
                    val cardRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, cardBottom)
                    canvas.drawRoundRect(cardRect, 10f, 10f, cardBgPaint)
                    canvas.drawRoundRect(cardRect, 10f, 10f, cardBorderPaint)

                    var y = cursorY + 18f
                    val x = MARGIN + 14f
                    canvas.drawText(
                        statusText,
                        x,
                        y,
                        if (item.isSkipped) skippedHeaderPaint else questionHeaderPaint,
                    )
                    y += 10f
                    drawLayout(canvas, promptLayout, x, y)
                    y += promptLayout.height + 8f
                    drawLayout(canvas, pickLayout, x, y)
                    y += pickLayout.height + 4f
                    drawLayout(canvas, correctLayout, x, y)
                    y += correctLayout.height + 10f

                    val boxHeight = 14f + explainLayout.height + 12f
                    val expRect = RectF(x, y, PAGE_WIDTH - MARGIN - 14f, y + boxHeight)
                    canvas.drawRoundRect(expRect, 8f, 8f, explainBgPaint)
                    canvas.drawText("AI Tutor Explanation", x + 8f, y + 12f, explainTitlePaint)
                    drawLayout(canvas, explainLayout, x + 8f, y + 18f)

                    cursorY += cardHeight + 12f
                } else {
                    // Paginate oversized explanation text across multiple pages instead of clipping
                    val x = MARGIN + 14f
                    val headerBottom = (cursorY + questionSectionHeight + 6f).coerceAtMost(PAGE_HEIGHT - 44f)
                    val headerRect = RectF(MARGIN, cursorY, PAGE_WIDTH - MARGIN, headerBottom)
                    canvas.drawRoundRect(headerRect, 10f, 10f, cardBgPaint)
                    canvas.drawRoundRect(headerRect, 10f, 10f, cardBorderPaint)

                    var y = cursorY + 18f
                    canvas.drawText(
                        statusText,
                        x,
                        y,
                        if (item.isSkipped) skippedHeaderPaint else questionHeaderPaint,
                    )
                    y += 10f
                    drawLayout(canvas, promptLayout, x, y)
                    y += promptLayout.height + 8f
                    drawLayout(canvas, pickLayout, x, y)
                    y += pickLayout.height + 4f
                    drawLayout(canvas, correctLayout, x, y)
                    cursorY = headerBottom + 8f

                    var startLine = 0
                    val totalLines = explainLayout.lineCount
                    while (startLine < totalLines) {
                        val availForBox = (PAGE_HEIGHT - 44f) - cursorY
                        if (availForBox < 64f) {
                            startNewPage()
                            canvas.drawText(
                                "Question ${item.question.number} • AI Tutor Explanation (cont.)",
                                x,
                                cursorY + 12f,
                                explainTitlePaint,
                            )
                            cursorY += 18f
                        }
                        val usableTextHeight = ((PAGE_HEIGHT - 44f) - cursorY - 30f).coerceAtLeast(16f)
                        var endLine = startLine
                        val startTop = explainLayout.getLineTop(startLine)
                        while (endLine < totalLines &&
                            (explainLayout.getLineBottom(endLine) - startTop) <= usableTextHeight
                        ) {
                            endLine++
                        }
                        if (endLine == startLine) endLine++
                        val chunkStart = explainLayout.getLineStart(startLine)
                        val chunkEnd = explainLayout.getLineEnd(endLine - 1)
                        val chunkText = explainText.substring(chunkStart, chunkEnd).trimEnd()
                        val chunkLayout = measureLayout(chunkText, explainBodyPaint, innerWidth - 16)
                        val boxHeight = 20f + chunkLayout.height + 10f
                        val expRect = RectF(x, cursorY, PAGE_WIDTH - MARGIN - 14f, cursorY + boxHeight)
                        canvas.drawRoundRect(expRect, 8f, 8f, explainBgPaint)
                        canvas.drawRoundRect(expRect, 8f, 8f, cardBorderPaint)
                        val label = if (startLine == 0) "AI Tutor Explanation" else "AI Tutor Explanation (continued)"
                        canvas.drawText(label, x + 8f, cursorY + 12f, explainTitlePaint)
                        drawLayout(canvas, chunkLayout, x + 8f, cursorY + 18f)
                        cursorY += boxHeight + 10f
                        startLine = endLine
                    }
                    cursorY += 6f
                }
            }

            canvas.drawText("BR@VO Study Review • Page $pageNumber", PAGE_WIDTH / 2f, FOOTER_Y, footerPaint)
            document.finishPage(page)

            FileOutputStream(outputFile).use { out ->
                document.writeTo(out)
            }

            val record = SavedStudyPdf(
                id = safeId,
                examId = cleanExamSlug,
                examTitle = examTitle.trim().take(120),
                subjectName = subjectName.trim().take(40),
                fileName = fileName,
                wrongCount = wrongCount,
                skippedCount = skippedCount,
                scorePercent = percent,
                createdAtMillis = now,
                fileSizeBytes = outputFile.length(),
            )
            store.saveRecord(record)
            Result.success(record)
        } catch (e: Exception) {
            outputFile?.let { if (it.exists()) it.delete() }
            Result.failure(e)
        } finally {
            try {
                document?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    fun getContentUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun openPdfExternally(context: Context, file: File): Boolean {
        return try {
            val uri = getContentUri(context, file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open review PDF"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun sharePdf(context: Context, file: File, title: String): Boolean {
        return try {
            val uri = getContentUri(context, file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Save or share review PDF"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun copyPdfToUri(context: Context, file: File, destination: Uri): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(destination)?.use { out ->
                file.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: return Result.failure(IllegalStateException("Could not open selected file location."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
