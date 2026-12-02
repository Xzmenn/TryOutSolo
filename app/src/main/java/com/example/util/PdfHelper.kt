package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SelectedPdfMetadata(
    val uri: Uri,
    val filename: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val firstPagePreview: Bitmap?,
    val bytes: ByteArray
)

object PdfHelper {
    const val MAX_FILE_SIZE_BYTES = 20L * 1024L * 1024L // 20 MB
    const val MAX_PAGES = 100

    suspend fun inspectPdf(context: Context, uri: Uri): Result<SelectedPdfMetadata> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                var filename = "Materi_Numerasi.pdf"
                var sizeBytes = 0L

                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIndex >= 0) {
                            filename = cursor.getString(nameIndex) ?: filename
                        }
                        if (sizeIndex >= 0) {
                            sizeBytes = cursor.getLong(sizeIndex)
                        }
                    }
                }

                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("Gagal membaca file PDF."))

                if (sizeBytes <= 0L) {
                    sizeBytes = bytes.size.toLong()
                }

                if (sizeBytes > MAX_FILE_SIZE_BYTES) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Ukuran PDF melebihi batas maksimal 20 MB.")
                    )
                }

                var pageCount = 1
                var preview: Bitmap? = null
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pageCount = renderer.pageCount
                        if (pageCount > MAX_PAGES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Jumlah halaman ($pageCount) melebihi batas maksimal 100 halaman.")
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
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
