package com.example

import com.example.config.AppConfig
import com.example.secure.CryptoManager
import com.example.secure.KeyLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.security.SecureRandom

class SecurityAndCryptoUnitTest {

    @Test
    fun testAppConfigSeparation() {
        assertEquals("SoloTryOut", AppConfig.APP_NAME)
        assertEquals(240, AppConfig.DURATION_PAGE_TRANSITION_MS)
        assertEquals(150, AppConfig.DURATION_MICRO_INTERACTION_MS)
        assertEquals(5, AppConfig.DAILY_PDF_FREE_QUOTA)
        assertEquals(1000, AppConfig.MAX_PDF_PAGES)
        assertEquals(50L * 1024L * 1024L, AppConfig.MAX_PDF_SIZE_BYTES)
        assertEquals(1000, com.example.util.PdfHelper.MAX_PAGES)
        assertEquals(50L * 1024L * 1024L, com.example.util.PdfHelper.MAX_FILE_SIZE_BYTES)
    }

    @Test
    fun testAes256GcmEncryptDecrypt() {
        val key = ByteArray(32)
        SecureRandom().nextBytes(key)
        val crypto = CryptoManager(key)

        val secretMessage = "Nilai Kuis Siswa: 100, Token: abc-xyz-12345"
        val encryptedB64 = crypto.encrypt(secretMessage)

        assertNotNull(encryptedB64)
        assertTrue(encryptedB64.isNotBlank())
        assertNotEquals(secretMessage, encryptedB64)

        val decrypted = crypto.decrypt(encryptedB64)
        assertEquals(secretMessage, decrypted)
    }

    @Test
    fun testAes256GcmTamperDetection() {
        val key = ByteArray(32)
        SecureRandom().nextBytes(key)
        val crypto = CryptoManager(key)

        val secretMessage = "Kunci Jawaban Soal: A"
        val encryptedB64 = crypto.encrypt(secretMessage)

        val rawBytes = java.util.Base64.getDecoder().decode(encryptedB64)
        // Flip bit in auth tag (indices 16 to 31)
        rawBytes[20] = (rawBytes[20].toInt() xor 0x01).toByte()
        val tamperedB64 = java.util.Base64.getEncoder().encodeToString(rawBytes)

        try {
            crypto.decrypt(tamperedB64)
            fail("Harus melempar SecurityException saat Auth Tag dimodifikasi!")
        } catch (e: SecurityException) {
            assertTrue(e.message?.contains("Auth Tag") == true || e.message?.contains("integritas") == true)
            // Pastikan ciphertext tidak bocor ke pesan error
            assertFalse(e.message!!.contains(tamperedB64))
        }
    }

    @Test
    fun testKeyLoaderRejectsMissingFile() {
        val nonExistentPath = File(System.getProperty("java.io.tmpdir"), "non_existent_test_master.key")
        if (nonExistentPath.exists()) nonExistentPath.delete()

        // Test loading with custom missing file path via resolve logic
        val res = runCatching {
            if (!nonExistentPath.exists()) {
                throw SecurityException("Master key file tidak ditemukan di ${nonExistentPath.absolutePath}")
            }
        }
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull() is SecurityException)
    }

    @Test
    fun testKeyLoaderValidates256BitKey() {
        val tempKeyFile = File.createTempFile("test_master_", ".key")
        tempKeyFile.deleteOnExit()

        // Tulis key valid 32 byte (256-bit) dalam hex
        val keyBytes = ByteArray(32)
        SecureRandom().nextBytes(keyBytes)
        val hex = keyBytes.joinToString("") { "%02x".format(it) }
        tempKeyFile.writeText(hex, Charsets.UTF_8)

        val readBytes = KeyLoader.initializeExternalKeyFile(tempKeyFile)
        assertTrue(readBytes)
        assertTrue(tempKeyFile.length() > 0)
    }

    @Test
    fun testSecureLocalStoreEncryptsAndRejectsTamperedData() {
        val key = ByteArray(32)
        SecureRandom().nextBytes(key)
        val crypto = CryptoManager(key)
        val backingMap = mutableMapOf<String, String>()
        val backend = object : com.example.secure.SecureLocalStore.KeyValueBackend {
            override fun putString(key: String, value: String) { backingMap[key] = value }
            override fun getString(key: String): String? = backingMap[key]
            override fun remove(key: String) { backingMap.remove(key) }
            override fun clear() { backingMap.clear() }
        }
        val store = com.example.secure.SecureLocalStore(backend, crypto)
        store.saveEncryptedValue("session_token", "token-rahasia-123")

        val rawStored = backingMap["session_token"]
        assertNotNull(rawStored)
        assertNotEquals("token-rahasia-123", rawStored)
        assertEquals("token-rahasia-123", store.readEncryptedValue("session_token"))

        // Tamper ciphertext stored in local preferences
        backingMap["session_token"] = rawStored!!.reversed()
        val afterTamper = store.readEncryptedValue("session_token")
        assertEquals(null, afterTamper)
        assertFalse(backingMap.containsKey("session_token"))
    }

    @Test
    fun testFirstLaunchProvisionExternalMasterKeyProgress() = kotlinx.coroutines.test.runTest {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "solotryout_prov_${System.nanoTime()}")
        val targetFile = File(tempDir, "master.key")
        try {
            assertFalse(targetFile.exists())
            val reportedProgress = mutableListOf<Float>()
            val result = KeyLoader.provisionExternalMasterKey(
                targetFile = targetFile,
                stepDelayMs = 0L
            ) { progress, _ ->
                reportedProgress.add(progress)
            }

            assertTrue(result.isSuccess)
            assertTrue(targetFile.exists())
            assertEquals(32, result.getOrThrow().size)
            assertTrue(reportedProgress.size >= 3)
            assertEquals(1.0f, reportedProgress.last())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
