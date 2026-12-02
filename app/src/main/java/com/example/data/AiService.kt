package com.example.data

import android.util.Log
import com.example.model.CpElement
import com.example.model.GroundedExamInfo
import com.example.model.GroundedReference
import com.example.model.Major
import com.example.model.PdfGenerationConfig
import com.example.model.QuestionItem
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiService"

data class PdfPreCheckResult(
    val hasSufficientNumeracy: Boolean,
    val detectedTopic: String,
    val warningMessage: String
)

class AiService {

    // Schema for PDF pre-check (low-latency gemini-3.1-flash-lite)
    private val preCheckSchema = Schema.obj(
        properties = mapOf(
            "hasSufficientNumeracy" to Schema.boolean("Apakah dokumen mengandung materi hitungan, rumus, data, atau numerasi."),
            "detectedTopic" to Schema.string("Topik utama materi pada dokumen PDF (singkat)."),
            "warningMessage" to Schema.string("Peringatan singkat jika konten numerasi minim, atau string kosong jika memadai.")
        )
    )

    // Schema for structured question generation (high-thinking gemini-4-carbon)
    private val questionListSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "questionText" to Schema.string("Teks soal numerasi kontekstual yang jelas dan tidak ambigu."),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Tepat 4 opsi jawaban pilihan ganda (tanpa awalan huruf A/B/C/D)."
                        ),
                        "correctAnswer" to Schema.enumeration(
                            values = listOf("A", "B", "C", "D"),
                            description = "Huruf kunci jawaban yang benar."
                        ),
                        "explanations" to Schema.array(
                            items = Schema.string(),
                            description = "Minimal 2 metode pembahasan langkah demi langkah yang berbeda (mis. Metode 1 & Metode 2)."
                        ),
                        "hints" to Schema.array(
                            items = Schema.string(),
                            description = "3 tingkat petunjuk bertahap tanpa membocorkan jawaban akhir."
                        ),
                        "sourcePage" to Schema.integer("Nomor halaman perkiraan sumber materi pada PDF (mulai dari 1)."),
                        "topic" to Schema.string("Topik numerasi singkat sesuai CP Kemendikdasmen."),
                        "cpElement" to Schema.enumeration(
                            values = listOf(
                                CpElement.BILANGAN.label,
                                CpElement.ALJABAR_FUNGSI.label,
                                CpElement.GEOMETRI.label,
                                CpElement.ANALISIS_DATA_PELUANG.label
                            ),
                            description = "Elemen Capaian Pembelajaran Matematika Kemendikdasmen."
                        )
                    )
                ),
                description = "Daftar soal pilihan ganda numerasi."
            )
        )
    )

    // 1. Low-latency model: gemini-3.1-flash-lite
    private val fastPreCheckModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = preCheckSchema
            }
        )
    }

    private val fastTextModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.1-flash-lite")
    }

    // 2. High-thinking model: gemini-4-carbon (ThinkingLevel.HIGH, NO maxOutputTokens)
    private val deepQuestionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = questionListSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            }
        )
    }

    // 3. Google Search Grounded model: gemini-4-hydrogen with Tool.googleSearch()
    private val searchGroundedModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            tools = listOf(Tool.googleSearch())
        )
    }

    suspend fun preCheckPdfNumericContent(
        pdfBytes: ByteArray,
        filename: String
    ): Result<PdfPreCheckResult> {
        return try {
            val response = withTimeout(30_000L) {
                fastPreCheckModel.generateContent(
                    content {
                        inlineData(pdfBytes, "application/pdf")
                        text(
                            "Periksa sekilas dokumen PDF '$filename'. " +
                                "Apakah dokumen ini memiliki konten perhitungan, rumus, grafik/tabel, atau konsep yang bisa dijadikan soal numerasi SMA/SMK? " +
                                "Jawab dengan bahasa Indonesia yang singkat."
                        )
                    }
                )
            }
            val json = JSONObject(response.text ?: "{}")
            Result.success(
                PdfPreCheckResult(
                    hasSufficientNumeracy = json.optBoolean("hasSufficientNumeracy", true),
                    detectedTopic = json.optString("detectedTopic", "Materi Numerasi"),
                    warningMessage = json.optString("warningMessage", "")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "preCheckPdfNumericContent failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateQuestionsFromPdf(
        pdfBytes: ByteArray,
        filename: String,
        config: PdfGenerationConfig
    ): Result<List<QuestionItem>> {
        return try {
            val majorSpecificHint = when (config.major) {
                Major.TKJ -> "Konteks kejuruan TKJ/TJKT: libatkan perhitungan IP address, subnetting CIDR/VLSM, jumlah host, arah antena, atau skala dB, sertakan langkah biner bila relevan."
                Major.DKV -> "Konteks kejuruan DKV: libatkan rasio & proporsi grid, skala desain, atau konversi satuan px/cm/mm & DPI/PPI pada poster atau UI."
                Major.PRODUKSI_FILM -> "Konteks kejuruan Produksi Film: libatkan rasio aspek (16:9, 2.35:1), FOV lensa, konversi durasi/fps, atau budgeting produksi film."
                Major.RPL -> "Konteks kejuruan RPL/PPLG: libatkan logika boolean, biner/hex, aritmatika modulo, matriks, atau kompleksitas algoritma."
                Major.SMA -> "Konteks SMA Fase E & F: fokus pada penalaran kuantitatif TKA/AKM dan SNBT yang mendalam dan akurat."
            }

            val topicLine = if (config.specificTopic.isNotBlank()) {
                "Fokus topik spesifik: ${config.specificTopic}."
            } else {
                "Sesuaikan topik dengan isi materi pada PDF."
            }

            // Blueprint Section 4 & Section 8 System Prompt
            val prompt = """
                Anda adalah pembuat soal numerasi untuk siswa SMA/SMK di aplikasi SoloTryOut.
                Dari materi pada dokumen PDF '$filename' berikut, buatlah tepat ${config.questionCount} soal pilihan ganda (4 opsi).
                Fokus pada ${config.questionType.label}, perhitungan, penalaran kuantitatif, dan penerapan konteks ${config.major.displayName} (Kelas ${config.grade}).
                Tingkat kesulitan: ${config.difficulty.label}.
                $topicLine
                $majorSpecificHint
                Sertakan pada setiap soal: pertanyaan jelas berbahasa Indonesia (istilah teknis Inggris diperbolehkan), 4 pilihan jawaban tanpa label huruf, kunci jawaban ('A'/'B'/'C'/'D') yang terverifikasi benar secara matematis, 3 petunjuk bertingkat (hints), serta minimal 2 metode pembahasan langkah demi langkah yang berbeda di field explanations.
                Pastikan soal tidak ambigu, bebas duplikasi, dan dapat dijawab berdasarkan materi PDF.
            """.trimIndent()

            val response = withTimeout(60_000L) {
                deepQuestionModel.generateContent(
                    content {
                        inlineData(pdfBytes, "application/pdf")
                        text(prompt)
                    }
                )
            }

            val parsed = parseQuestionsJson(
                jsonString = response.text ?: "",
                filename = filename,
                config = config
            )
            if (parsed.isEmpty()) {
                Result.failure(IllegalStateException("AI tidak mengembalikan soal yang valid dari PDF ini."))
            } else {
                Result.success(parsed)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "PDF generation timed out", e)
            Result.failure(IllegalStateException("Waktu proses AI habis (60 detik). Coba jumlah soal lebih sedikit."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateQuestionsFromPdf failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateAdaptiveRecommendations(
        major: Major,
        grade: Int,
        weakTopics: List<String>,
        accuracySummary: String
    ): Result<List<QuestionItem>> {
        return try {
            val focusTopics = if (weakTopics.isEmpty()) {
                CurriculumCatalog.topicsFor(major, grade).take(2).joinToString(", ") { it.title }
            } else {
                weakTopics.joinToString(", ")
            }

            val prompt = """
                Anda adalah tutor numerasi adaptif di SoloTryOut (mengikuti Capaian Pembelajaran Kemendikdasmen Fase E & F).
                Siswa berada di jurusan ${major.displayName} Kelas $grade.
                Ringkasan performa siswa: $accuracySummary.
                Topik kelemahan prioritas: $focusTopics.
                Buatlah 3 soal latihan adaptif pilihan ganda (4 opsi) untuk menutup kelemahan pada topik tersebut dengan konteks nyata ${major.shortLabel}.
                Setiap soal wajib memiliki kunci terverifikasi benar, 3 petunjuk bertingkat, dan minimal 2 metode pembahasan langkah demi langkah.
            """.trimIndent()

            val response = withTimeout(60_000L) {
                deepQuestionModel.generateContent(prompt)
            }

            val config = PdfGenerationConfig(
                major = major,
                grade = grade,
                questionType = com.example.model.QuestionType.CAMPURAN,
                difficulty = com.example.model.DifficultyLevel.ADAPTIF,
                questionCount = 3,
                specificTopic = focusTopics
            )
            val parsed = parseQuestionsJson(
                jsonString = response.text ?: "",
                filename = "",
                config = config
            ).map { it.copy(sourceType = "BAWAAN", sourcePage = 0L) }

            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateAdaptiveRecommendations failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateFastHint(question: QuestionItem, hintLevel: Int): Result<String> {
        return try {
            val prompt = """
                Berikan petunjuk konseptual level $hintLevel dari 3 (maksimal 2 kalimat singkat) dalam bahasa Indonesia untuk membantu siswa menyelesaikan soal numerasi berikut TANPA menyebutkan jawaban atau angka hasil akhir:
                Soal: ${question.questionText}
            """.trimIndent()

            val response = withTimeout(30_000L) {
                fastTextModel.generateContent(prompt)
            }
            val hint = response.text?.trim().orEmpty()
            if (hint.isBlank()) {
                Result.failure(IllegalStateException("Petunjuk kosong."))
            } else {
                Result.success(hint)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateFastHint failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateKilatFeedback(question: QuestionItem, selectedLetter: String, isCorrect: Boolean): Result<String> {
        return try {
            val prompt = """
                Siswa menjawab $selectedLetter untuk soal: "${question.questionText}".
                Kunci benar: ${question.correctAnswer}. Status: ${if (isCorrect) "BENAR" else "BELUM TEPAT"}.
                Berikan micro-feedback super singkat (1-2 kalimat) berbahasa Indonesia yang memotivasi dan menyoroti konsep intinya.
            """.trimIndent()

            val response = withTimeout(25_000L) {
                fastTextModel.generateContent(prompt)
            }
            Result.success(response.text?.trim().orEmpty().ifBlank {
                if (isCorrect) "Tepat! Konsep perhitunganmu sudah akurat." else "Coba cek kembali rumus atau konversi satuannya ya."
            })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateKilatFeedback failed", e)
            Result.failure(e)
        }
    }

    suspend fun fetchExamAndCurriculumInfo(major: Major, query: String): Result<GroundedExamInfo> {
        return try {
            val prompt = """
                Cari informasi terkini dan akurat (menggunakan Google Search) terkait persiapan TKA / SNBT / UTBK dan Capaian Pembelajaran Matematika Kemendikdasmen Fase E & F untuk siswa ${major.displayName}.
                Pertanyaan spesifik pengguna: $query
                Berikan ringkasan yang padat, terstruktur dalam poin-poin berbahasa Indonesia, dan relevan untuk latihan numerasi siswa.
            """.trimIndent()

            val response = withTimeout(45_000L) {
                searchGroundedModel.generateContent(prompt)
            }

            val answer = response.text?.trim().orEmpty()
            if (answer.isBlank()) {
                return Result.failure(IllegalStateException("Tidak ada jawaban dari pencarian."))
            }

            val metadata = response.candidates.firstOrNull()?.groundingMetadata
            val queries = metadata?.webSearchQueries ?: emptyList()
            val sources = metadata?.groundingChunks?.mapNotNull { chunk ->
                val web = chunk.web
                val uri = web?.uri
                val title = web?.title
                if (!uri.isNullOrBlank()) {
                    GroundedReference(title = title ?: uri, uri = uri)
                } else null
            }?.distinctBy { it.uri } ?: emptyList()

            Result.success(
                GroundedExamInfo(
                    answerText = answer,
                    searchQueries = queries,
                    sources = sources
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "fetchExamAndCurriculumInfo failed", e)
            Result.failure(e)
        }
    }

    private fun parseQuestionsJson(
        jsonString: String,
        filename: String,
        config: PdfGenerationConfig
    ): List<QuestionItem> {
        if (jsonString.isBlank()) return emptyList()
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("questions") ?: return emptyList()
        val items = mutableListOf<QuestionItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val qText = obj.optString("questionText").trim()
            if (qText.isBlank()) continue

            val optArr = obj.optJSONArray("options")
            val opts = if (optArr != null) {
                (0 until optArr.length()).map { optArr.optString(it).trim() }.filter { it.isNotBlank() }
            } else emptyList()
            val finalOpts = (opts + listOf("Opsi A", "Opsi B", "Opsi C", "Opsi D")).take(4)

            val expArr = obj.optJSONArray("explanations")
            val exps = if (expArr != null) {
                (0 until expArr.length()).map { expArr.optString(it).trim() }.filter { it.isNotBlank() }
            } else emptyList()

            val hintArr = obj.optJSONArray("hints")
            val hints = if (hintArr != null) {
                (0 until hintArr.length()).map { hintArr.optString(it).trim() }.filter { it.isNotBlank() }
            } else emptyList()

            val key = obj.optString("correctAnswer", "A").trim().uppercase().take(1)
                .let { if (it in listOf("A", "B", "C", "D")) it else "A" }

            items.add(
                QuestionItem(
                    id = "gen_${System.currentTimeMillis()}_$i",
                    questionText = qText,
                    options = finalOpts,
                    correctAnswer = key,
                    explanations = exps.ifEmpty { listOf("Metode 1: Gunakan konsep dasar dari materi.") },
                    hints = hints,
                    sourcePdfName = filename,
                    sourcePage = obj.optInt("sourcePage", 1).coerceIn(1, 100).toLong(),
                    topic = obj.optString("topic", config.specificTopic.ifBlank { "Numerasi PDF" }),
                    cpElement = obj.optString("cpElement", CpElement.BILANGAN.label),
                    major = config.major.name,
                    grade = config.grade.toLong(),
                    difficulty = config.difficulty.label,
                    questionType = config.questionType.label,
                    favorite = false,
                    sourceType = "PDF"
                )
            )
        }
        return items
    }
}
