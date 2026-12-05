package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

data class SelectedPdfMetadata(
    val uri: Uri,
    val filename: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val firstPagePreview: Bitmap?,
    val bytes: ByteArray
)

object PdfHelper {
    const val MAX_FILE_SIZE_BYTES = 50L * 1024L * 1024L // 50 MB
    const val MAX_PAGES = 1000
    private val pdfBoxInitialized = AtomicBoolean(false)
    private val PDF_MAGIC = "%PDF-".toByteArray(Charsets.US_ASCII)

    private fun hasPdfMagicHeader(bytes: ByteArray): Boolean {
        if (bytes.size < PDF_MAGIC.size) return false
        val scanLimit = (bytes.size - PDF_MAGIC.size).coerceAtMost(1024)
        for (offset in 0..scanLimit) {
            var matched = true
            for (j in PDF_MAGIC.indices) {
                if (bytes[offset + j] != PDF_MAGIC[j]) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }

    suspend fun inspectPdf(context: Context, uri: Uri): Result<SelectedPdfMetadata> =
        withContext(Dispatchers.IO) {
            try {
                val scheme = uri.scheme?.lowercase()
                if (scheme != "content" && scheme != "file") {
                    return@withContext Result.failure(
                        IllegalArgumentException("Sumber file PDF tidak valid.")
                    )
                }

                val resolver = context.contentResolver
                var filename = "Materi_Numerasi.pdf"
                var sizeBytes = 0L

                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIndex >= 0) {
                            filename = (cursor.getString(nameIndex) ?: filename)
                                .replace(Regex("[\\r\\n/\\\\]"), "_")
                                .take(255)
                        }
                        if (sizeIndex >= 0) {
                            sizeBytes = cursor.getLong(sizeIndex)
                        }
                    }
                }

                if (sizeBytes > MAX_FILE_SIZE_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Ukuran PDF melebihi batas maksimal 50 MB.")
                    )
                }

                val initialCapacity = if (sizeBytes in 1L..MAX_FILE_SIZE_BYTES) sizeBytes.toInt() else 65536
                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(16384)
                    val out = java.io.ByteArrayOutputStream(initialCapacity)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_FILE_SIZE_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Ukuran PDF melebihi batas maksimal 50 MB.")
                            )
                        }
                        out.write(buffer, 0, read)
                    }
                    out.toByteArray()
                } ?: return@withContext Result.failure(IllegalStateException("Gagal membaca file PDF."))

                if (!hasPdfMagicHeader(bytes)) {
                    return@withContext Result.failure(
                        IllegalArgumentException("File yang dipilih bukan dokumen PDF yang valid.")
                    )
                }

                sizeBytes = bytes.size.toLong()

                var pageCount = 1
                var preview: Bitmap? = null
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pageCount = renderer.pageCount
                        if (pageCount > MAX_PAGES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Jumlah halaman ($pageCount) melebihi batas maksimal 1000 halaman.")
                            )
                        }
                        if (pageCount > 0) {
                            renderer.openPage(0).use { page ->
                                val width = 360
                                val height = (width * page.height / page.width.coerceAtLeast(1)).coerceIn(180, 520)
                                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                preview = bmp
                            }
                        }
                    }
                }

                Result.success(
                    SelectedPdfMetadata(
                        uri = uri,
                        filename = filename,
                        sizeBytes = sizeBytes,
                        pageCount = pageCount.coerceAtLeast(1),
                        firstPagePreview = preview,
                        bytes = bytes
                    )
                )
            } catch (e: SecurityException) {
                Result.failure(IllegalStateException("Izin baca file PDF ditolak sistem.", e))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun extractTextFromPdf(
        context: Context,
        pdfBytes: ByteArray,
        maxChars: Int = 45_000
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!hasPdfMagicHeader(pdfBytes)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Dokumen PDF tidak valid atau rusak.")
                )
            }

            if (pdfBoxInitialized.compareAndSet(false, true)) {
                try {
                    PDFBoxResourceLoader.init(context.applicationContext)
                } catch (e: Exception) {
                    pdfBoxInitialized.set(false)
                    throw e
                }
            }

            PDDocument.load(ByteArrayInputStream(pdfBytes)).use { document ->
                val totalPages = document.numberOfPages.coerceIn(0, MAX_PAGES)
                if (totalPages == 0) {
                    return@withContext Result.failure(
                        IllegalStateException("Dokumen PDF tidak memiliki halaman yang dapat dibaca.")
                    )
                }

                val stripper = PDFTextStripper()
                val sb = StringBuilder()

                for (pageIndex in 1..totalPages) {
                    if (sb.length >= maxChars) break
                    stripper.startPage = pageIndex
                    stripper.endPage = pageIndex
                    val pageText = stripper.getText(document).trim()
                    if (pageText.isNotBlank()) {
                        sb.append("--- Halaman ").append(pageIndex).append(" ---\n")
                        val remaining = maxChars - sb.length
                        if (pageText.length <= remaining) {
                            sb.append(pageText).append("\n\n")
                        } else {
                            sb.append(pageText.substring(0, remaining.coerceAtLeast(0))).append("\n")
                            break
                        }
                    }
                }

                val extracted = sb.toString().trim()
                if (extracted.isBlank()) {
                    Result.failure(
                        IllegalStateException(
                            "Teks tidak dapat diekstrak dari PDF ini. Pastikan PDF berisi teks (bukan scan gambar murni)."
                        )
                    )
                } else {
                    Result.success(extracted)
                }
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Gagal mengekstrak teks PDF: ${e.localizedMessage ?: "format tidak didukung"}",
                    e
                )
            )
        }
    }

    /**
     * Menghapus file PDF asli dari memori dan direktori cache aplikasi setelah soal selesai
     * diproses/disimpan ke Bank Soal, agar penggunaan storage & RAM tetap ringan.
     */
    fun purgeOriginalPdfData(context: Context?, metadata: SelectedPdfMetadata?) {
        metadata?.let { meta ->
            // Kosongkan byte array PDF asli di memori agar segera bisa dibersihkan GC
            java.util.Arrays.fill(meta.bytes, 0.toByte())
            // Daur ulang bitmap preview halaman pertama jika masih aktif
            meta.firstPagePreview?.let { bmp ->
                if (!bmp.isRecycled) {
                    bmp.recycle()
                }
            }
        }
        // Hapus file sementara PDF di cacheDir aplikasi agar storage tidak membengkak
        runCatching {
            val cacheDir = context?.cacheDir ?: return@runCatching
            cacheDir.listFiles()?.forEach { file ->
                val name = file.name.lowercase()
                if (file.isFile && (name.endsWith(".pdf") || name.startsWith("pdfbox") || name.startsWith("pdf_temp"))) {
                    file.delete()
                }
            }
        }
    }
}
