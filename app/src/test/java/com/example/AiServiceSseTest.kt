package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AiService
import com.example.model.DifficultyLevel
import com.example.model.Major
import com.example.model.PdfGenerationConfig
import com.example.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.StringReader

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AiServiceSseTest {

    @Test
    fun `parseSseStream accumulates delta tokens and preserves jsonMode extraction`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val aiService = AiService(context)

        val ssePayload = """
            : OPENROUTER PROCESSING

            data: {"id":"gen-1","choices":[{"index":0,"delta":{"content":"{\"hasSufficient"}}]}

            data: {"id":"gen-1","choices":[{"index":0,"delta":{"content":"Numeracy\": true, \"detectedTopic\": \"Aljabar\"}"}}]}

            data: [DONE]
        """.trimIndent()

        val aggregatedJson = aiService.parseSseStream(BufferedReader(StringReader(ssePayload)))
        val extracted = aiService.extractAssistantText(aggregatedJson, jsonMode = true)

        assertTrue(extracted.isSuccess)
        assertEquals(
            """{"hasSufficientNumeracy": true, "detectedTopic": "Aljabar"}""",
            extracted.getOrThrow()
        )
    }

    @Test
    fun `parseSseStream handles event header and reasoning_details without failing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val aiService = AiService(context)

        val ssePayload = """
            event: message
            id: chunk-1
            data: {"choices":[{"delta":{"reasoning_details":[{"type":"reasoning.text","text":"berpikir..."}]}}]}

            data: {"choices":[{"delta":{"content":[{"type":"text","text":"{\"questions\":[{\"questionText\":\"Berapa hasil 2 + 3 x 4?\",\"options\":[\"14\",\"20\",\"10\",\"24\"],\"correctAnswer\":\"A\"}]}"}]}}]}

            data: [DONE]
        """.trimIndent()

        val aggregated = aiService.parseSseStream(BufferedReader(StringReader(ssePayload)))
        val extracted = aiService.extractAssistantText(aggregated, jsonMode = true)
        assertTrue(extracted.isSuccess)
        val jsonObj = aiService.extractJsonObjectString(extracted.getOrThrow())
        assertTrue(jsonObj.contains("\"questions\""))
    }

    @Test
    fun `extractJsonObjectString ignores latex braces outside json and recovers truncated questions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val aiService = AiService(context)

        val proseWithLatex = """
            Berikut soal dengan himpunan {x | x > 0} dan pecahan \frac{1}{2}:
            ```json
            {"questions":[{"questionText":"Jika sebuah server RPL memproses 240 request per menit, berapa request dalam 5 detik?","options":["20","24","12","40"],"correctAnswer":"A"}]}
            ```
            Catatan: nilai \frac{1}{2} = 0.5.
        """.trimIndent()

        val cleanJson = aiService.extractJsonObjectString(proseWithLatex)
        val config = PdfGenerationConfig(
            major = Major.RPL,
            grade = 10,
            questionType = QuestionType.CAMPURAN,
            difficulty = DifficultyLevel.ADAPTIF,
            questionCount = 3,
            specificTopic = ""
        )
        val parsed = aiService.parseQuestionsJson(cleanJson, "", config)
        assertEquals(1, parsed.size)
        assertEquals("A", parsed.first().correctAnswer)

        val truncatedPayload = """
            {"questions":[{"questionText":"Sebuah algoritma berjalan O(n log n). Jika n = 8, berapa nilai n log2(n)?","options":["24","16","32","64"],"correctAnswer":"A"},{"questionText":"Soal kedua terpotong di tengah
        """.trimIndent()
        val recovered = aiService.extractJsonObjectString(truncatedPayload)
        val recoveredQuestions = aiService.parseQuestionsJson(recovered, "", config)
        assertEquals(1, recoveredQuestions.size)
    }

    @Test
    fun `parseQuestionsJson supports variant field names and option map`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val aiService = AiService(context)

        val variantJson = """
            {
              "items": [
                {
                  "question": "Dalam basis biner, berapakah hasil konversi bilangan desimal 13?",
                  "choices": {
                    "A": "A. 1011",
                    "B": "B. 1101",
                    "C": "C. 1110",
                    "D": "D. 1001"
                  },
                  "answer": "B",
                  "explanation": "13 = 8 + 4 + 1 = 1101 dalam biner.",
                  "hint": "Gunakan pembagian berulang dengan 2."
                }
              ]
            }
        """.trimIndent()

        val config = PdfGenerationConfig(
            major = Major.RPL,
            grade = 10,
            questionType = QuestionType.CAMPURAN,
            difficulty = DifficultyLevel.ADAPTIF,
            questionCount = 1,
            specificTopic = ""
        )
        val items = aiService.parseQuestionsJson(variantJson, "", config)
        assertEquals(1, items.size)
        assertEquals("B", items.first().correctAnswer)
        assertEquals("1101", items.first().options[1])
        assertEquals(1, items.first().hints.size)
    }

    @Test
    fun `parseSseStream falls back cleanly for standard non-stream json`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val aiService = AiService(context)

        val plainJson = """{"choices":[{"message":{"content":"<thought>cek</thought><answer>Hasil: 42</answer>"}}]}"""
        val parsed = aiService.parseSseStream(BufferedReader(StringReader(plainJson)))
        val extracted = aiService.extractAssistantText(parsed, jsonMode = false)

        assertTrue(extracted.isSuccess)
        assertEquals("Hasil: 42", extracted.getOrThrow())
    }

    @Test
    fun `historyList trims FIFO to 10 items and filters default 5 preview items`() {
        val uploads = (1..12).map { index ->
            com.example.model.PdfUpload(
                id = "upload_$index",
                filename = "Modul_$index.pdf",
                pageCount = index.toLong(),
                status = if (index % 2 == 0) "completed" else "review_ready",
                questionsGenerated = 5L
            )
        }

        val trimmed = com.example.viewmodel.SoloTryOutViewModel.trimHistoryListToMax(uploads)
        assertEquals(10, trimmed.size)
        assertEquals("upload_1", trimmed.first().id)
        assertEquals("upload_10", trimmed.last().id)

        val collapsed = com.example.viewmodel.SoloTryOutViewModel.filterPreviewHistory(trimmed, isExpanded = false)
        assertEquals(5, collapsed.size)
        assertEquals("upload_5", collapsed.last().id)

        val expanded = com.example.viewmodel.SoloTryOutViewModel.filterPreviewHistory(trimmed, isExpanded = true)
        assertEquals(10, expanded.size)
    }

    @Test
    fun `purgeOriginalPdfData zeroes bytes and deletes temp pdf cache files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempPdf = java.io.File(context.cacheDir, "temp_materi_123.pdf")
        tempPdf.writeText("%PDF-1.4 dummy")
        assertTrue(tempPdf.exists())

        val rawBytes = "%PDF-1.4 payload".toByteArray()
        val metadata = com.example.util.SelectedPdfMetadata(
            uri = android.net.Uri.parse("content://example/doc.pdf"),
            filename = "doc.pdf",
            sizeBytes = rawBytes.size.toLong(),
            pageCount = 12,
            firstPagePreview = null,
            bytes = rawBytes
        )

        com.example.util.PdfHelper.purgeOriginalPdfData(context, metadata)

        assertTrue(rawBytes.all { it == 0.toByte() })
        assertTrue(!tempPdf.exists())
    }

    @Test
    fun `only review_ready history status is clickable and transitions to completed after quiz`() {
        assertTrue(com.example.viewmodel.SoloTryOutViewModel.isReviewReadyClickable("review_ready"))
        assertTrue(!com.example.viewmodel.SoloTryOutViewModel.isReviewReadyClickable("completed"))
        assertTrue(!com.example.viewmodel.SoloTryOutViewModel.isReviewReadyClickable("processing"))
        assertTrue(!com.example.viewmodel.SoloTryOutViewModel.isReviewReadyClickable("failed"))

        assertEquals(
            "completed",
            com.example.viewmodel.SoloTryOutViewModel.resolveNextPdfStatusAfterQuiz("review_ready")
        )
        assertEquals(
            "completed",
            com.example.viewmodel.SoloTryOutViewModel.resolveNextPdfStatusAfterQuiz("completed")
        )
        assertEquals(
            "failed",
            com.example.viewmodel.SoloTryOutViewModel.resolveNextPdfStatusAfterQuiz("failed")
        )
    }

    @Test
    fun `primary OpenRouter model uses deepseek v4_1 flash 1017 with sail-research fp4 and reasoning enabled`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val aiService = AiService(context)

        assertEquals("deepseek/deepseek-v4.1-flash-1017", com.example.data.OPENROUTER_MODEL)
        assertEquals("sail-research/fp4", com.example.data.OPENROUTER_PRIMARY_PROVIDER)

        val payloadJson = aiService.buildOpenRouterPayload(
            modelId = com.example.data.OPENROUTER_MODEL,
            systemPrompt = "System prompt",
            userPrompt = "User prompt",
            maxTokens = 512,
            temperature = 0.35,
            useResponseFormat = true,
            useReasoningConfig = true
        )
        val root = org.json.JSONObject(payloadJson)
        assertEquals("deepseek/deepseek-v4.1-flash-1017", root.getString("model"))

        val reasoningObj = root.getJSONObject("reasoning")
        assertTrue(reasoningObj.getBoolean("enabled"))

        val providerObj = root.getJSONObject("provider")
        val onlyArr = providerObj.getJSONArray("only")
        assertEquals(1, onlyArr.length())
        assertEquals("sail-research/fp4", onlyArr.getString(0))
        assertEquals(false, providerObj.getBoolean("allow_fallbacks"))

        assertTrue(root.getInt("max_tokens") >= 2048)
    }

    @Test
    fun `parseSseStream and buildAssistantMessageWithReasoning preserve reasoning_details for follow-up calls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val aiService = AiService(context)

        val ssePayload = """
            data: {"choices":[{"delta":{"reasoning_details":[{"index":0,"type":"reasoning.text","text":"Langkah 1: "}]}}]}
            data: {"choices":[{"delta":{"reasoning_details":[{"index":0,"type":"reasoning.text","text":"hitung huruf r"}]}}]}
            data: {"choices":[{"delta":{"content":"Ada 3 huruf r."}}]}
            data: [DONE]
        """.trimIndent()

        val aggregated = aiService.parseSseStream(BufferedReader(StringReader(ssePayload)))
        val assistantMsg = aiService.buildAssistantMessageWithReasoning(aggregated)
        assertTrue(assistantMsg != null)
        assertEquals("assistant", assistantMsg!!.getString("role"))
        assertEquals("Ada 3 huruf r.", assistantMsg.getString("content"))

        val details = assistantMsg.getJSONArray("reasoning_details")
        assertEquals(1, details.length())
        assertEquals("Langkah 1: hitung huruf r", details.getJSONObject(0).getString("text"))

        val firstUserMsg = org.json.JSONObject()
            .put("role", "user")
            .put("content", "How many r's are in strawberry?")
        val followUpPayload = aiService.buildOpenRouterPayload(
            modelId = com.example.data.OPENROUTER_MODEL,
            systemPrompt = "",
            userPrompt = "Are you sure?",
            maxTokens = 2048,
            temperature = 0.3,
            useResponseFormat = false,
            useReasoningConfig = true,
            conversationMessages = listOf(firstUserMsg, assistantMsg)
        )
        val messages = org.json.JSONObject(followUpPayload).getJSONArray("messages")
        assertEquals(3, messages.length())
        val preservedAssistant = messages.getJSONObject(1)
        assertEquals("assistant", preservedAssistant.getString("role"))
        assertEquals(
            "Langkah 1: hitung huruf r",
            preservedAssistant.getJSONArray("reasoning_details").getJSONObject(0).getString("text")
        )
    }

    @Test
    fun `model registry configures DeepSeek primary and Nemotron fallbacks accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val aiService = AiService(context)

        val registry = com.example.data.OPENROUTER_MODEL_REGISTRY
        assertEquals(3, registry.size)
        assertEquals("deepseek/deepseek-v4.1-flash-1017", registry[0].modelId)
        assertEquals("sail-research/fp4", registry[0].provider)
        assertEquals("personality1", registry[0].personality)
        assertTrue(registry[0].enabled)

        assertEquals(
            listOf(
                "nvidia/nemotron-3.5-lightning:free",
                "nvidia/nemotron-3.5-super-vl:free"
            ),
            com.example.data.OPENROUTER_FALLBACK_MODELS
        )
        assertEquals("openrouter", registry[1].provider)
        assertEquals("personality2", registry[1].personality)
        assertEquals("openrouter", registry[2].provider)
        assertEquals("personality3", registry[2].personality)

        val nemotronPayload = org.json.JSONObject(
            aiService.buildOpenRouterPayload(
                modelId = "nvidia/nemotron-3.5-lightning:free",
                systemPrompt = "System",
                userPrompt = "Test",
                maxTokens = 1024,
                temperature = 0.4,
                useResponseFormat = false,
                useReasoningConfig = true
            )
        )
        assertEquals("nvidia/nemotron-3.5-lightning:free", nemotronPayload.getString("model"))
        assertEquals("latency", nemotronPayload.getJSONObject("provider").getString("sort"))
        assertTrue(nemotronPayload.getJSONObject("reasoning").getBoolean("enabled"))
    }
}
