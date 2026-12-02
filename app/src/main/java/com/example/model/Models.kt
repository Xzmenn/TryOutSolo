package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class Major(
    val displayName: String,
    val shortLabel: String,
    val subtitle: String,
    val colorLabel: String
) {
    SMA(
        displayName = "SMA (Fase E & F)",
        shortLabel = "SMA",
        subtitle = "Numerasi murni & penalaran kuantitatif SNBT/TKA",
        colorLabel = "Hijau"
    ),
    RPL(
        displayName = "SMK RPL (PPLG)",
        shortLabel = "RPL",
        subtitle = "Logika boolean, biner/hex, modulo, matriks & algoritma",
        colorLabel = "Biru"
    ),
    TKJ(
        displayName = "SMK TKJ (TJKT)",
        shortLabel = "TKJ",
        subtitle = "IP/subnetting CIDR & VLSM, arah antena & skala dB",
        colorLabel = "Biru"
    ),
    DKV(
        displayName = "SMK DKV",
        shortLabel = "DKV",
        subtitle = "Grid, rasio proporsi, konversi px/mm, DPI & skala",
        colorLabel = "Oranye"
    ),
    PRODUKSI_FILM(
        displayName = "SMK Produksi Film",
        shortLabel = "Film",
        subtitle = "Aspect ratio, FOV lensa, konversi fps & budgeting",
        colorLabel = "Merah"
    );

    companion object {
        fun fromRaw(raw: String?): Major =
            entries.firstOrNull { it.name == raw } ?: SMA
    }
}

enum class PracticeMode(
    val title: String,
    val subtitle: String,
    val defaultCount: Int,
    val hasTimer: Boolean
) {
    FOKUS("Mode Fokus", "Latihan terarah per topik CP Kemendikdasmen", 5, false),
    SIMULASI("Mode Simulasi", "Set soal utuh dengan timer ala TKA & SNBT", 10, true),
    KILAT("Mode Kilat", "5 soal acak pemanasan harian + feedback cepat", 5, false),
    PDF_SAYA("Mode PDF Saya", "Latihan dari materi PDF milikmu sendiri", 10, false)
}

enum class DifficultyLevel(val label: String) {
    MUDAH("Mudah"),
    SEDANG("Sedang"),
    SULIT("Sulit"),
    ADAPTIF("Adaptif");

    companion object {
        fun fromLabel(raw: String?): DifficultyLevel =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: SEDANG
    }
}

enum class QuestionType(val label: String) {
    NUMERASI_MURNI("Numerasi Murni"),
    PENALARAN_KUANTITATIF("Penalaran Kuantitatif"),
    CAMPURAN("Campuran");

    companion object {
        fun fromLabel(raw: String?): QuestionType =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: CAMPURAN
    }
}

enum class CpElement(val label: String) {
    BILANGAN("Bilangan"),
    ALJABAR_FUNGSI("Aljabar & Fungsi"),
    GEOMETRI("Geometri & Pengukuran"),
    ANALISIS_DATA_PELUANG("Analisis Data & Peluang")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val major: String = Major.SMA.name,
    val grade: Long = 10L,
    val points: Long = 0L,
    val streakDays: Long = 0L,
    val lastPracticeDate: String = "",
    val badges: List<String> = emptyList(),
    val dailyPdfUploads: Long = 0L,
    val dailyUploadDate: String = "",
    val pdfQuestionsCreatedCount: Long = 0L,
    val onboardingCompleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PdfUpload(
    @DocumentId val id: String = "",
    val userId: String = "",
    val filename: String = "",
    val pageCount: Long = 1L,
    val major: String = Major.SMA.name,
    val topic: String = "",
    val status: String = "processing",
    val questionsGenerated: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuestionItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pdfUploadId: String = "",
    val questionText: String = "",
    val options: List<String> = listOf("", "", "", ""),
    val correctAnswer: String = "A",
    val explanations: List<String> = emptyList(),
    val hints: List<String> = emptyList(),
    val sourcePdfName: String = "",
    val sourcePage: Long = 1L,
    val topic: String = "",
    val cpElement: String = CpElement.BILANGAN.label,
    val major: String = Major.SMA.name,
    val grade: Long = 10L,
    val difficulty: String = DifficultyLevel.SEDANG.label,
    val questionType: String = QuestionType.CAMPURAN.label,
    val favorite: Boolean = false,
    val sourceType: String = "BAWAAN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PracticeAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mode: String = PracticeMode.FOKUS.name,
    val major: String = Major.SMA.name,
    val topic: String = "",
    val cpElement: String = CpElement.BILANGAN.label,
    val sourceType: String = "BAWAAN",
    val totalQuestions: Long = 0L,
    val correctCount: Long = 0L,
    val durationSeconds: Long = 0L,
    val earnedPoints: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val major: String = Major.SMA.name,
    val points: Long = 0L,
    val streakDays: Long = 0L,
    val badgeCount: Long = 0L,
    val questionsSolved: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CurriculumTopic(
    val id: String,
    val title: String,
    val phaseLabel: String,
    val grade: Int,
    val cpElement: CpElement,
    val cpSummary: String,
    val vocationalContext: String,
    val applicableMajors: Set<Major>,
    val orderIndex: Int,
    val recommendedCount: Int = 10,
    val recommendedMinutes: Int = 15
)

data class BadgeDefinition(
    val id: String,
    val title: String,
    val description: String,
    val requiredMajor: Major? = null
)

data class PdfGenerationConfig(
    val major: Major,
    val grade: Int,
    val questionType: QuestionType,
    val difficulty: DifficultyLevel,
    val questionCount: Int,
    val specificTopic: String
)

data class GroundedReference(
    val title: String,
    val uri: String
)

data class GroundedExamInfo(
    val answerText: String,
    val searchQueries: List<String>,
    val sources: List<GroundedReference>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
