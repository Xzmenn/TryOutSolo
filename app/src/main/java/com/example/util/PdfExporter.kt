package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.Major
import com.example.model.PracticeAttempt
import com.example.model.QuestionItem
import com.example.model.UserProfile
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f

    fun exportQuestionBankToPdf(
        context: Context,
        questions: List<QuestionItem>,
        userName: String
    ): Result<Intent> {
        return try {
            val doc = PdfDocument()
            val titlePaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 10.5f
            }
            val metaPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 9f
            }

            var pageNumber = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = MARGIN + 10f

            canvas.drawText("SoloTryOut — Bank Soal Pribadi", MARGIN, y, titlePaint)
            y += 18f
            val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())
            canvas.drawText("Pemilik: $userName • Diekspor: $dateStr • Total: ${questions.size} soal", MARGIN, y, metaPaint)
            y += 24f

            fun newPageIfNeeded(neededHeight: Float) {
                if (y + neededHeight > PAGE_HEIGHT - MARGIN) {
                    doc.finishPage(page)
                    pageNumber++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = MARGIN + 10f
                }
            }

            fun drawWrapped(text: String, paint: Paint, indent: Float = 0f, lineHeight: Float = 14f) {
                val maxWidth = PAGE_WIDTH - MARGIN * 2 - indent
                val words = text.split(" ")
                var line = StringBuilder()
                for (word in words) {
                    val candidate = if (line.isEmpty()) word else "$line $word"
                    if (paint.measureText(candidate) > maxWidth) {
                        newPageIfNeeded(lineHeight)
                        canvas.drawText(line.toString(), MARGIN + indent, y, paint)
                        y += lineHeight
                        line = StringBuilder(word)
                    } else {
                        line = StringBuilder(candidate)
                    }
                }
                if (line.isNotEmpty()) {
                    newPageIfNeeded(lineHeight)
                    canvas.drawText(line.toString(), MARGIN + indent, y, paint)
                    y += lineHeight
                }
            }

            questions.forEachIndexed { idx, q ->
                newPageIfNeeded(80f)
                val sourceLabel = if (q.sourcePdfName.isNotBlank()) "Dari PDF: ${q.sourcePdfName} (hal. ${q.sourcePage})" else "Soal Kontekstual ${Major.fromRaw(q.major).shortLabel}"
                drawWrapped("${idx + 1}. [${q.topic} • ${q.difficulty}]", titlePaint.apply { textSize = 11.5f })
                drawWrapped(sourceLabel, metaPaint)
                drawWrapped(q.questionText, bodyPaint)
                val letters = listOf("A", "B", "C", "D")
                q.options.forEachIndexed { optIdx, opt ->
                    val prefix = letters.getOrElse(optIdx) { "?" }
                    drawWrapped("$prefix. $opt", bodyPaint, indent = 12f)
                }
                drawWrapped("Kunci: ${q.correctAnswer}", metaPaint, indent = 12f)
                q.explanations.firstOrNull()?.let { exp ->
                    drawWrapped("Pembahasan: $exp", metaPaint, indent = 12f)
                }
                y += 10f
            }

            doc.finishPage(page)

            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(outDir, "SoloTryOut_Bank_Soal.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            doc.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SoloTryOut - Bank Soal Pribadi")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Result.success(Intent.createChooser(shareIntent, "Bagikan / Simpan PDF Soal"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportWeeklyReportToPdf(
        context: Context,
        profile: UserProfile,
        attempts: List<PracticeAttempt>,
        masteryByElement: Map<String, Int>
    ): Result<Intent> {
        return try {
            val doc = PdfDocument()
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
            val canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint().apply {
                color = Color.parseColor("#475569")
                textSize = 11f
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            var y = MARGIN + 16f
            canvas.drawText("SoloTryOut — Laporan Mingguan Numerasi", MARGIN, y, titlePaint)
            y += 22f
            val major = Major.fromRaw(profile.major)
            canvas.drawText("${profile.name} • ${major.displayName} • Kelas ${profile.grade}", MARGIN, y, subPaint)
            y += 18f
            canvas.drawText("Poin XP: ${profile.points} • Streak: ${profile.streakDays} hari • Lencana: ${profile.badges.size}", MARGIN, y, subPaint)
            y += 30f

            val totalQ = attempts.sumOf { it.totalQuestions }
            val totalCorrect = attempts.sumOf { it.correctCount }
            val acc = if (totalQ > 0) (totalCorrect * 100 / totalQ) else 0L

            canvas.drawText("Ringkasan Performa", MARGIN, y, sectionPaint)
            y += 20f
            canvas.drawText("Total Sesi Latihan: ${attempts.size}", MARGIN, y, subPaint)
            y += 16f
            canvas.drawText("Total Soal Dikerjakan: $totalQ (Akurasi: $acc%)", MARGIN, y, subPaint)
            y += 28f

            canvas.drawText("Penguasaan Elemen CP Kemendikdasmen", MARGIN, y, sectionPaint)
            y += 20f
            masteryByElement.forEach { (element, score) ->
                canvas.drawText("• $element: $score%", MARGIN + 8f, y, subPaint)
                y += 18f
            }

            doc.finishPage(page)

            val outDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(outDir, "SoloTryOut_Laporan_Mingguan.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            doc.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Laporan Mingguan SoloTryOut")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Result.success(Intent.createChooser(shareIntent, "Bagikan Laporan Mingguan PDF"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
