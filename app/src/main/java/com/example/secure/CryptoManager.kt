package com.example.secure

import android.os.Build
import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Modul Enkripsi & Dekripsi AES-256-GCM.
 *
 * Mengikuti spesifikasi ketat PROMPT UPDATE v2.1 Bagian 2:
 * - Algoritma WAJIB: AES-256-GCM (authenticated encryption)
 * - IV (Initialization Vector) unik & acak 16 byte dari SecureRandom
 * - Auth Tag (16 byte / 128 bit) disimpan bersama ciphertext untuk verifikasi integritas
 * - Format penyimpanan: [IV (16B)] + [AuthTag (16B)] + [Ciphertext] -> di-encode Base64
 * - Error dekripsi (auth tag gagal): TIDAK BOLEH expose ciphertext ke UI
 */
class CryptoManager(private val masterKeyBytes: ByteArray) {

    init {
        require(masterKeyBytes.size == 32) {
            "Master key wajib berukuran tepat 256-bit (32 byte) untuk AES-256-GCM."
        }
    }

    private val secretKey = SecretKeySpec(masterKeyBytes, "AES")
    private val secureRandom = SecureRandom()

    private fun encodeBase64(bytes: ByteArray): String {
        return try {
            java.util.Base64.getEncoder().encodeToString(bytes)
        } catch (e: Throwable) {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    }

    private fun decodeBase64(str: String): ByteArray {
        return try {
            java.util.Base64.getDecoder().decode(str.trim())
        } catch (e: Throwable) {
            Base64.decode(str.trim(), Base64.NO_WRAP)
        }
    }

    /**
     * Mengenkripsi teks biasa menjadi string Base64 dengan format:
     * [IV (16B)] + [AuthTag (16B)] + [Ciphertext]
     */
    fun encrypt(plainText: String): String {
        val plainBytes = plainText.toByteArray(Charsets.UTF_8)
        val iv = ByteArray(IV_SIZE_BYTES)
        secureRandom.nextBytes(iv)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        val spec = GCMParameterSpec(TAG_BIT_LENGTH, iv)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, spec)

        // Pada Java AES/GCM, cipher.doFinal mengembalikan [ciphertext + tag(16B)]
        val encryptedOutput = cipher.doFinal(plainBytes)
        val cipherLength = encryptedOutput.size - TAG_SIZE_BYTES
        val cipherBytes = encryptedOutput.copyOfRange(0, cipherLength)
        val authTagBytes = encryptedOutput.copyOfRange(cipherLength, encryptedOutput.size)

        // Susun format PROMPT UPDATE v2.1: [IV (16B)] + [AuthTag (16B)] + [Ciphertext]
        val payload = ByteArray(IV_SIZE_BYTES + TAG_SIZE_BYTES + cipherBytes.size)
        System.arraycopy(iv, 0, payload, 0, IV_SIZE_BYTES)
        System.arraycopy(authTagBytes, 0, payload, IV_SIZE_BYTES, TAG_SIZE_BYTES)
        System.arraycopy(cipherBytes, 0, payload, IV_SIZE_BYTES + TAG_SIZE_BYTES, cipherBytes.size)

        return encodeBase64(payload)
    }

    /**
     * Mendekripsi string Base64 kembali ke teks asli.
     * Memverifikasi keaslian Auth Tag dan tidak mengekspos ciphertext jika gagal.
     */
    fun decrypt(cipherText: String): String {
        val payload = try {
            decodeBase64(cipherText)
        } catch (e: Exception) {
            throw SecurityException("Format data terenkripsi tidak valid.", e)
        }

        if (payload.size < (IV_SIZE_BYTES + TAG_SIZE_BYTES)) {
            throw SecurityException("Data terenkripsi tidak lengkap atau rusak.")
        }

        val iv = payload.copyOfRange(0, IV_SIZE_BYTES)
        val authTag = payload.copyOfRange(IV_SIZE_BYTES, IV_SIZE_BYTES + TAG_SIZE_BYTES)
        val cipherBytes = payload.copyOfRange(IV_SIZE_BYTES + TAG_SIZE_BYTES, payload.size)

        // Susun kembali urutan cipher yang diharapkan oleh Java AES/GCM: [ciphertext + tag]
        val javaGcmInput = ByteArray(cipherBytes.size + authTag.size)
        System.arraycopy(cipherBytes, 0, javaGcmInput, 0, cipherBytes.size)
        System.arraycopy(authTag, 0, javaGcmInput, cipherBytes.size, authTag.size)

        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(TAG_BIT_LENGTH, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
            val decryptedBytes = cipher.doFinal(javaGcmInput)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            // Sesuai aturan: Error dekripsi tidak boleh expose ciphertext ke UI
            throw SecurityException("Verifikasi integritas data enkripsi gagal (Auth Tag tidak cocok).", e)
        }
    }

    companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE_BYTES = 16
        const val TAG_SIZE_BYTES = 16
        const val TAG_BIT_LENGTH = 128
    }
}
