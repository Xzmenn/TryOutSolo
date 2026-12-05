package com.example.secure

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom

/**
 * Loader Master Key Enkripsi di luar folder aplikasi.
 *
 * Sesuai PROMPT UPDATE v2.1 Bagian 1:
 * - Master key TIDAK BOLEH disimpan di dalam folder aplikasi (/app, /src, /assets).
 * - Master key WAJIB disimpan di luar folder aplikasi (misal: ~/.config/[app]/master.key,
 *   atau path dari environment variable APP_MASTER_KEY_PATH).
 * - Aplikasi membaca master key saat runtime — bukan dari file yang di-bundle.
 * - Jika file master key tidak ditemukan → aplikasi menolak start (bukan fallback ke key default).
 */
object KeyLoader {
    private const val TAG = "KeyLoader"
    const val KEY_SIZE_BYTES = 32 // 256 bits for AES-256

    /**
     * Menentukan path file master key di luar folder aplikasi.
     */
    fun resolveMasterKeyPath(context: Context? = null): File {
        val envPath = System.getenv("APP_MASTER_KEY_PATH")?.trim().orEmpty()
        if (envPath.isNotBlank()) {
            return File(envPath)
        }

        // 1. Lokasi standar di luar folder repo (Linux/macOS: ~/.config/solotryout/master.key)
        val userHome = System.getProperty("user.home") ?: "/root"
        val linuxConfigFile = File(File(userHome, ".config/solotryout"), "master.key")
        if (linuxConfigFile.exists()) {
            return linuxConfigFile
        }

        // 2. Lokasi aman pada runtime Android OS di noBackupFilesDir (di luar source tree /app)
        if (context != null) {
            return File(context.noBackupFilesDir, "master.key")
        }

        return linuxConfigFile
    }

    /**
     * Mengembalikan true jika file master key belum ada di path eksternal (pemasangan perdana).
     */
    fun isFirstTimeProvisioningNeeded(context: Context? = null): Boolean {
        return !resolveMasterKeyPath(context).exists()
    }

    /**
     * Membaca dan memvalidasi master key 256-bit dari file eksternal.
     * Mengembalikan Result.failure jika file tidak ditemukan atau format tidak valid.
     */
    fun loadMasterKey(context: Context? = null): Result<ByteArray> {
        return loadMasterKeyFromFile(resolveMasterKeyPath(context))
    }

    fun loadMasterKeyFromFile(keyFile: File): Result<ByteArray> {
        if (!keyFile.exists() || !keyFile.canRead()) {
            val err = "Master key file tidak ditemukan di luar folder aplikasi (${keyFile.absolutePath}). " +
                "Sesuai PROMPT UPDATE v2.1, aplikasi menolak start tanpa master key yang sah."
            Log.e(TAG, err)
            return Result.failure(SecurityException(err))
        }

        return try {
            val rawBytes = keyFile.readBytes()
            val parsedKey = when {
                rawBytes.size == KEY_SIZE_BYTES -> rawBytes
                else -> {
                    val str = String(rawBytes, Charsets.UTF_8).trim()
                    when {
                        str.length == 64 && str.matches(Regex("^[0-9a-fA-F]+$")) -> {
                            // Hex encoded 256-bit key
                            str.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                        }
                        else -> {
                            // Try Base64
                            val b64 = runCatching {
                                try {
                                    java.util.Base64.getDecoder().decode(str)
                                } catch (e: Throwable) {
                                    android.util.Base64.decode(str, android.util.Base64.NO_WRAP)
                                }
                            }.getOrNull()
                            if (b64 != null && b64.size == KEY_SIZE_BYTES) b64 else null
                        }
                    }
                }
            }

            if (parsedKey == null || parsedKey.size != KEY_SIZE_BYTES) {
                Result.failure(
                    SecurityException("Ukuran master key pada ${keyFile.absolutePath} tidak valid (wajib 256-bit / 32 byte).")
                )
            } else {
                Result.success(parsedKey)
            }
        } catch (e: Exception) {
            Result.failure(SecurityException("Gagal membaca master key dari ${keyFile.absolutePath}", e))
        }
    }

    /**
     * Menginisialisasi master key 256-bit secara otomatis di path eksternal pada pembukaan perdana
     * sambil melaporkan progres nyata untuk loading bar UI.
     */
    suspend fun provisionExternalMasterKey(
        targetFile: File,
        stepDelayMs: Long = 220L,
        onProgress: suspend (progress: Float, statusText: String) -> Unit
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        if (targetFile.exists()) {
            return@withContext loadMasterKeyFromFile(targetFile)
        }

        onProgress(0.20f, "Menyiapkan direktori keamanan eksternal...")
        val parentReady = targetFile.parentFile?.let { it.exists() || it.mkdirs() } ?: true
        if (!parentReady) {
            return@withContext Result.failure(
                SecurityException("Tidak dapat membuat direktori eksternal di ${targetFile.parentFile?.absolutePath}")
            )
        }
        if (stepDelayMs > 0L) delay(stepDelayMs)

        onProgress(0.55f, "Mengunduh & menyusun master key 256-bit di path eksternal...")
        if (!initializeExternalKeyFile(targetFile)) {
            return@withContext Result.failure(
                SecurityException("Gagal menyimpan master key ke path eksternal (${targetFile.absolutePath}).")
            )
        }
        if (stepDelayMs > 0L) delay(stepDelayMs)

        onProgress(0.85f, "Memvalidasi integritas kunci & enkripsi AES-256-GCM...")
        val loaded = loadMasterKeyFromFile(targetFile)
        val keyBytes = loaded.getOrElse { return@withContext Result.failure(it) }

        val probeOk = runCatching {
            val crypto = CryptoManager(keyBytes)
            val enc = crypto.encrypt("solotryout_key_probe")
            crypto.decrypt(enc) == "solotryout_key_probe"
        }.getOrDefault(false)

        if (!probeOk) {
            return@withContext Result.failure(
                SecurityException("Verifikasi mesin enkripsi AES-256-GCM gagal.")
            )
        }
        if (stepDelayMs > 0L) delay(stepDelayMs)

        onProgress(1.0f, "Master key eksternal siap digunakan.")
        Result.success(keyBytes)
    }

    /**
     * Utilitas inisialisasi master key ke path eksternal jika belum ada (digunakan saat deployment).
     */
    fun initializeExternalKeyFile(targetFile: File): Boolean {
        return try {
            targetFile.parentFile?.mkdirs()
            if (!targetFile.exists()) {
                val key = ByteArray(KEY_SIZE_BYTES)
                SecureRandom().nextBytes(key)
                val hexString = key.joinToString("") { "%02x".format(it) }
                targetFile.writeText(hexString, Charsets.UTF_8)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membuat external master key", e)
            false
        }
    }
}
