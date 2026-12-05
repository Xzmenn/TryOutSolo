package com.example.data

import android.content.Context
import com.example.R
import com.example.config.AppConfig
import com.example.model.CpElement
import com.example.model.DifficultyLevel
import com.example.model.LeaderboardEntry
import com.example.model.Major
import com.example.model.PdfUpload
import com.example.model.PracticeAttempt
import com.example.model.PracticeMode
import com.example.model.QuestionItem
import com.example.model.QuestionType
import com.example.model.UserProfile
import com.example.util.PdfHelper
import com.example.util.SelectedPdfMetadata
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.memoryCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class SoloTryOutRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val appContext: Context? = null
) {
    constructor(context: Context) : this(
        db = createConfiguredFirestore(context.applicationContext),
        appContext = context.applicationContext
    )

    companion object {
        fun createConfiguredFirestore(appContext: Context): FirebaseFirestore {
            val dbId = appContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(dbId)
            try {
                instance.firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(memoryCacheSettings {})
                    .build()
            } catch (_: Exception) {
                // Settings may already be locked if instance was previously accessed
            }
            return instance
        }

        private fun todayKey(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        private fun yesterdayKey(): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -1)
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")

    private fun validateDocId(id: String, label: String): String {
        val trimmed = id.trim()
        if (trimmed.isEmpty() || trimmed.length > 128 || !Regex("^[a-zA-Z0-9_\\-]+$").matches(trimmed)) {
            throw IllegalArgumentException("ID $label tidak valid.")
        }
        return trimmed
    }

    private fun safeQuestionText(raw: String): String {
        val cleaned = raw.trim().take(2500)
        return when {
            cleaned.isEmpty() -> "Pertanyaan numerasi"
            cleaned.length < 5 -> cleaned.padEnd(5, '.')
            else -> cleaned
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observePdfUploads(userId: String): Flow<List<PdfUpload>> = flow {
        val path = "users/$userId/pdf_uploads"
        emitAll(
            db.collection("users").document(userId).collection("pdf_uploads")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(AppConfig.MAX_PDF_HISTORY_STORED.toLong())
                .snapshots()
                .map { snapshot ->
                    // Potong daftar riwayat maksimal 10 item terbaru (FIFO)
                    snapshot.toObjects(
                        PdfUpload::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).take(AppConfig.MAX_PDF_HISTORY_STORED)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeQuestions(userId: String): Flow<List<QuestionItem>> = flow {
        val path = "users/$userId/questions"
        emitAll(
            db.collection("users").document(userId).collection("questions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        QuestionItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAttempts(userId: String): Flow<List<PracticeAttempt>> = flow {
        val path = "users/$userId/attempts"
        emitAll(
            db.collection("users").document(userId).collection("attempts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PracticeAttempt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(userId: String): Flow<List<LeaderboardEntry>> = flow {
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereGreaterThanOrEqualTo("points", 0L)
                .orderBy("points", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        val current = auth.currentUser ?: return Result.failure(IllegalStateException("Belum masuk."))
        val uid = current.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val displayName = (current.displayName?.takeIf { it.isNotBlank() } ?: "Pelajar SoloTryOut")
                    .take(120)
                val email = (current.email ?: "").take(255)
                val today = todayKey()
                val payload = mapOf(
                    "userId" to uid,
                    "name" to displayName,
                    "email" to email,
                    "major" to Major.SMA.name,
                    "grade" to 10L,
                    "points" to 0L,
                    "streakDays" to 0L,
                    "lastPracticeDate" to "",
                    "badges" to emptyList<String>(),
                    "dailyPdfUploads" to 0L,
                    "dailyUploadDate" to today,
                    "pdfQuestionsCreatedCount" to 0L,
                    "onboardingCompleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                syncLeaderboard(
                    uid = uid,
                    displayName = displayName,
                    major = Major.SMA,
                    points = 0L,
                    streakDays = 0L,
                    badgeCount = 0L,
                    questionsSolved = 0L
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMajorAndGrade(
        major: Major,
        grade: Int,
        displayName: String? = null,
        markOnboardingDone: Boolean = true
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val currentName = (displayName?.takeIf { it.isNotBlank() }
                ?: snap.getString("name")?.takeIf { it.isNotBlank() }
                ?: "Pelajar SoloTryOut").trim().take(120).ifBlank { "Pelajar SoloTryOut" }
            val safeGrade = grade.coerceIn(10, 12).toLong()

            docRef.update(
                mapOf(
                    "name" to currentName,
                    "major" to major.name,
                    "grade" to safeGrade,
                    "onboardingCompleted" to markOnboardingDone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val pts = (snap.getLong("points") ?: 0L).coerceAtLeast(0L)
            val streak = (snap.getLong("streakDays") ?: 0L).coerceAtLeast(0L)
            val badges = (snap.get("badges") as? List<*>)?.size?.toLong() ?: 0L
            syncLeaderboard(uid, currentName, major, pts, streak, badges, 0L)

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createPdfUpload(
        filename: String,
        pageCount: Int,
        major: Major,
        topic: String
    ): Result<String> {
        var path = "users/pdf_uploads"
        return try {
            val uid = requireUserId()
            val userSnap = db.collection("users").document(uid).get().await()
            val today = todayKey()
            val uploadDate = userSnap.getString("dailyUploadDate") ?: ""
            val usedToday = if (uploadDate == today) (userSnap.getLong("dailyPdfUploads") ?: 0L) else 0L
            if (usedToday >= 5L) {
                return Result.failure(IllegalStateException("Kuota harian 5 PDF tercapai. Coba lagi besok."))
            }

            // Manajemen Penyimpanan FIFO: batas maksimal riwayat di database adalah 10 item.
            // Jika user mengunggah PDF ke-11, hapus riwayat paling lama terlebih dahulu.
            val existingUploads = db.collection("users").document(uid)
                .collection("pdf_uploads")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get()
                .await()
            if (existingUploads.size() >= AppConfig.MAX_PDF_HISTORY_STORED) {
                val excessCount = existingUploads.size() - (AppConfig.MAX_PDF_HISTORY_STORED - 1)
                val fifoBatch = db.batch()
                existingUploads.documents.take(excessCount).forEach { oldestDoc ->
                    fifoBatch.delete(oldestDoc.reference)
                }
                fifoBatch.commit().await()
            }

            val ref = db.collection("users").document(uid).collection("pdf_uploads").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "filename" to filename.trim().take(255).ifBlank { "Materi.pdf" },
                "pageCount" to pageCount.coerceIn(1, AppConfig.MAX_PDF_PAGES).toLong(),
                "major" to major.name,
                "topic" to topic.trim().take(120),
                "status" to "processing",
                "questionsGenerated" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePdfUpload(uploadId: String): Result<Unit> {
        var path = "users/pdf_uploads/$uploadId"
        return try {
            val uid = requireUserId()
            val safeUploadId = validateDocId(uploadId, "upload")
            val ref = db.collection("users").document(uid).collection("pdf_uploads").document(safeUploadId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun purgePdfMemoryAndCache(metadata: SelectedPdfMetadata?) {
        PdfHelper.purgeOriginalPdfData(appContext, metadata)
    }

    suspend fun updatePdfUploadStatus(
        uploadId: String,
        status: String,
        questionsGenerated: Int
    ): Result<Unit> {
        var path = "users/pdf_uploads/$uploadId"
        return try {
            val uid = requireUserId()
            val safeUploadId = validateDocId(uploadId, "upload")
            val ref = db.collection("users").document(uid).collection("pdf_uploads").document(safeUploadId)
            path = ref.path
            val safeStatus = if (status in listOf("processing", "review_ready", "completed", "failed")) status else "failed"
            ref.update(
                mapOf(
                    "status" to safeStatus,
                    "questionsGenerated" to questionsGenerated.coerceIn(0, 50).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Menyelesaikan lifecycle PDF setelah user menyelesaikan latihan:
     * memastikan status menjadi "completed" ("Selesai") dan menghapus file/cache PDF asli.
     */
    suspend fun completePdfUploadAfterPractice(
        uploadId: String,
        questionsGenerated: Int
    ): Result<Unit> {
        val result = if (uploadId.isNotBlank() && Regex("^[a-zA-Z0-9_\\-]+$").matches(uploadId)) {
            try {
                val uid = requireUserId()
                val ref = db.collection("users").document(uid).collection("pdf_uploads").document(uploadId)
                val snap = ref.get().await()
                val currentStatus = snap.getString("status")
                if (snap.exists() && currentStatus != "completed") {
                    updatePdfUploadStatus(uploadId, "completed", questionsGenerated)
                } else {
                    Result.success(Unit)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        } else {
            Result.success(Unit)
        }
        // Hapus sisa data PDF dari cache aplikasi agar storage tetap ringan
        PdfHelper.purgeOriginalPdfData(appContext, null)
        return result
    }

    /**
     * Menyimpan soal hasil generate AI ke Firestore segera saat status menjadi "review_ready"
     * agar data soal tetap aman tersimpan meskipun user menutup halaman review.
     */
    suspend fun saveGeneratedQuestionsForReview(
        uploadId: String,
        questions: List<QuestionItem>,
        profile: UserProfile?
    ): Result<List<QuestionItem>> {
        var path = "users/questions"
        return try {
            val uid = requireUserId()
            val safeUploadId = validateDocId(uploadId, "upload")
            val safeQuestions = questions.take(50)
            val col = db.collection("users").document(uid).collection("questions")
            path = col.path

            val existingForUpload = col.whereEqualTo("pdfUploadId", safeUploadId).get().await()
            val isFirstSaveForUpload = existingForUpload.isEmpty

            val batch = db.batch()
            existingForUpload.documents.forEach { oldDoc ->
                batch.delete(oldDoc.reference)
            }

            val savedItems = mutableListOf<QuestionItem>()
            safeQuestions.forEach { q ->
                val docRef = col.document()
                val normalizedOptions = (q.options + listOf("", "", "", "")).take(4).map { it.trim().ifBlank { "-" } }
                val normalizedExp = q.explanations.map { it.trim() }.filter { it.isNotBlank() }.take(5)
                    .ifEmpty { listOf("Lihat langkah perhitungan pada materi sumber.") }
                val normalizedHints = q.hints.map { it.trim() }.filter { it.isNotBlank() }.take(5)
                val cleanText = safeQuestionText(q.questionText)
                val cleanAnswer = q.correctAnswer.uppercase().take(1).let { if (it in listOf("A", "B", "C", "D")) it else "A" }
                val cleanPdfName = q.sourcePdfName.trim().take(255)
                val cleanPage = q.sourcePage.coerceIn(0L, AppConfig.MAX_PDF_PAGES.toLong())
                val cleanTopic = q.topic.trim().take(120).ifBlank { "Numerasi PDF" }
                val cleanCp = q.cpElement.trim().take(80).ifBlank { CpElement.BILANGAN.label }
                val cleanMajor = Major.fromRaw(q.major).name
                val cleanGrade = q.grade.coerceIn(10L, 12L)
                val cleanDiff = DifficultyLevel.fromLabel(q.difficulty).label
                val cleanType = QuestionType.fromLabel(q.questionType).label

                val payload = mapOf(
                    "userId" to uid,
                    "pdfUploadId" to safeUploadId,
                    "questionText" to cleanText,
                    "options" to normalizedOptions,
                    "correctAnswer" to cleanAnswer,
                    "explanations" to normalizedExp,
                    "hints" to normalizedHints,
                    "sourcePdfName" to cleanPdfName,
                    "sourcePage" to cleanPage,
                    "topic" to cleanTopic,
                    "cpElement" to cleanCp,
                    "major" to cleanMajor,
                    "grade" to cleanGrade,
                    "difficulty" to cleanDiff,
                    "questionType" to cleanType,
                    "favorite" to q.favorite,
                    "sourceType" to "PDF",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
                savedItems.add(
                    q.copy(
                        id = docRef.id,
                        userId = uid,
                        pdfUploadId = safeUploadId,
                        questionText = cleanText,
                        options = normalizedOptions,
                        correctAnswer = cleanAnswer,
                        explanations = normalizedExp,
                        hints = normalizedHints,
                        sourcePdfName = cleanPdfName,
                        sourcePage = cleanPage,
                        topic = cleanTopic,
                        cpElement = cleanCp,
                        major = cleanMajor,
                        grade = cleanGrade,
                        difficulty = cleanDiff,
                        questionType = cleanType,
                        sourceType = "PDF"
                    )
                )
            }

            val uploadRef = db.collection("users").document(uid).collection("pdf_uploads").document(safeUploadId)
            batch.update(
                uploadRef,
                mapOf(
                    "status" to "review_ready",
                    "questionsGenerated" to safeQuestions.size.coerceIn(0, 50).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            var updatedName = profile?.name ?: "Pelajar SoloTryOut"
            var activeMajor = Major.fromRaw(profile?.major)
            var currentStreak = profile?.streakDays ?: 0L
            var newPoints = profile?.points ?: 0L
            var badgeSize = profile?.badges?.size?.toLong() ?: 0L

            if (isFirstSaveForUpload) {
                val userRef = db.collection("users").document(uid)
                val userSnap = userRef.get().await()
                val today = todayKey()
                val currentUploadDate = userSnap.getString("dailyUploadDate") ?: profile?.dailyUploadDate ?: ""
                val currentDailyUploads = userSnap.getLong("dailyPdfUploads") ?: profile?.dailyPdfUploads ?: 0L
                val existingDaily = if (currentUploadDate == today) (currentDailyUploads + 1L) else 1L
                val currentPdfCreated = userSnap.getLong("pdfQuestionsCreatedCount") ?: profile?.pdfQuestionsCreatedCount ?: 0L
                val newPdfCount = (currentPdfCreated + safeQuestions.size.toLong()).coerceAtMost(100000L)
                val serverBadges = (userSnap.get("badges") as? List<*>)?.filterIsInstance<String>()
                    ?: profile?.badges ?: emptyList()
                val updatedBadges = serverBadges.toMutableSet()
                if (newPdfCount >= 10L) {
                    updatedBadges.add("pembuat_soal")
                }
                val currentPoints = userSnap.getLong("points") ?: profile?.points ?: 0L
                newPoints = (currentPoints + (safeQuestions.size * 10L)).coerceAtMost(10000000L)
                updatedName = (userSnap.getString("name") ?: profile?.name ?: "").trim().ifBlank { "Pelajar SoloTryOut" }
                activeMajor = Major.fromRaw(userSnap.getString("major") ?: profile?.major)
                currentStreak = userSnap.getLong("streakDays") ?: profile?.streakDays ?: 0L
                badgeSize = updatedBadges.size.toLong()

                batch.update(
                    userRef,
                    mapOf(
                        "dailyPdfUploads" to existingDaily.coerceAtMost(50L),
                        "dailyUploadDate" to today,
                        "pdfQuestionsCreatedCount" to newPdfCount,
                        "badges" to updatedBadges.take(20),
                        "points" to newPoints,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()

            if (isFirstSaveForUpload) {
                syncLeaderboard(
                    uid = uid,
                    displayName = updatedName,
                    major = activeMajor,
                    points = newPoints,
                    streakDays = currentStreak,
                    badgeCount = badgeSize,
                    questionsSolved = 0L
                )
            }

            Result.success(savedItems)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Memperbarui perubahan soal saat user meninjau di dialog review,
     * sambil tetap mempertahankan status "review_ready" hingga user selesai mengerjakan kuis.
     */
    suspend fun syncReviewedQuestions(
        uploadId: String,
        questions: List<QuestionItem>,
        removedQuestionIds: Set<String>
    ): Result<Unit> {
        var path = "users/questions"
        return try {
            val uid = requireUserId()
            val safeUploadId = validateDocId(uploadId, "upload")
            val col = db.collection("users").document(uid).collection("questions")
            path = col.path
            val batch = db.batch()
            val safeQuestions = questions.take(50)

            removedQuestionIds
                .filter { it.isNotBlank() && Regex("^[a-zA-Z0-9_\\-]+$").matches(it) }
                .forEach { delId ->
                    batch.delete(col.document(delId))
                }

            safeQuestions.forEach { q ->
                val normalizedOptions = (q.options + listOf("", "", "", "")).take(4).map { it.trim().ifBlank { "-" } }
                val normalizedExp = q.explanations.map { it.trim() }.filter { it.isNotBlank() }.take(5)
                    .ifEmpty { listOf("Lihat langkah perhitungan pada materi sumber.") }
                val normalizedHints = q.hints.map { it.trim() }.filter { it.isNotBlank() }.take(5)
                val cleanText = safeQuestionText(q.questionText)
                val cleanAnswer = q.correctAnswer.uppercase().take(1).let { if (it in listOf("A", "B", "C", "D")) it else "A" }
                val cleanTopic = q.topic.trim().take(120).ifBlank { "Numerasi PDF" }
                val cleanCp = q.cpElement.trim().take(80).ifBlank { CpElement.BILANGAN.label }
                val cleanDiff = DifficultyLevel.fromLabel(q.difficulty).label

                if (q.id.isNotBlank() && Regex("^[a-zA-Z0-9_\\-]+$").matches(q.id)) {
                    val docRef = col.document(q.id)
                    batch.update(
                        docRef,
                        mapOf(
                            "questionText" to cleanText,
                            "options" to normalizedOptions,
                            "correctAnswer" to cleanAnswer,
                            "explanations" to normalizedExp,
                            "hints" to normalizedHints,
                            "topic" to cleanTopic,
                            "cpElement" to cleanCp,
                            "difficulty" to cleanDiff,
                            "favorite" to q.favorite,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val docRef = col.document()
                    batch.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "pdfUploadId" to safeUploadId,
                            "questionText" to cleanText,
                            "options" to normalizedOptions,
                            "correctAnswer" to cleanAnswer,
                            "explanations" to normalizedExp,
                            "hints" to normalizedHints,
                            "sourcePdfName" to q.sourcePdfName.trim().take(255),
                            "sourcePage" to q.sourcePage.coerceIn(0L, AppConfig.MAX_PDF_PAGES.toLong()),
                            "topic" to cleanTopic,
                            "cpElement" to cleanCp,
                            "major" to Major.fromRaw(q.major).name,
                            "grade" to q.grade.coerceIn(10L, 12L),
                            "difficulty" to cleanDiff,
                            "questionType" to QuestionType.fromLabel(q.questionType).label,
                            "favorite" to q.favorite,
                            "sourceType" to "PDF",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            val uploadRef = db.collection("users").document(uid).collection("pdf_uploads").document(safeUploadId)
            batch.update(
                uploadRef,
                mapOf(
                    "status" to "review_ready",
                    "questionsGenerated" to safeQuestions.size.coerceIn(0, 50).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Mengambil daftar soal tersimpan untuk riwayat PDF berstatus "Siap Review".
     */
    suspend fun getQuestionsForPdfUpload(
        uploadId: String,
        fallbackFilename: String = "",
        expectedLimit: Int = 50
    ): Result<List<QuestionItem>> {
        var path = "users/questions"
        return try {
            val uid = requireUserId()
            val safeUploadId = validateDocId(uploadId, "upload")
            val col = db.collection("users").document(uid).collection("questions")
            path = col.path

            val byUploadSnap = col.whereEqualTo("pdfUploadId", safeUploadId).get().await()
            val direct = byUploadSnap.toObjects(
                QuestionItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            if (direct.isNotEmpty()) {
                return Result.success(direct)
            }

            val cleanName = fallbackFilename.trim()
            if (cleanName.isNotBlank()) {
                val byNameSnap = col.whereEqualTo("sourcePdfName", cleanName).get().await()
                val byName = byNameSnap.toObjects(
                    QuestionItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).take(expectedLimit.coerceIn(1, 50))
                if (byName.isNotEmpty()) {
                    return Result.success(byName)
                }
            }

            Result.success(emptyList())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun saveBuiltInQuestionAsFavorite(question: QuestionItem): Result<Unit> {
        var path = "users/questions"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("questions")
            val candidateId = question.id.trim()
            val docId = if (candidateId.isNotEmpty() && candidateId.length <= 128 && Regex("^[a-zA-Z0-9_\\-]+$").matches(candidateId)) {
                candidateId
            } else {
                col.document().id
            }
            val ref = col.document(docId)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val currentFav = snap.getBoolean("favorite") ?: false
                ref.update(
                    mapOf(
                        "favorite" to !currentFav,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "pdfUploadId" to "",
                    "questionText" to safeQuestionText(question.questionText),
                    "options" to (question.options + listOf("", "", "", "")).take(4).map { it.trim().ifBlank { "-" } },
                    "correctAnswer" to question.correctAnswer.uppercase().take(1).let { if (it in listOf("A", "B", "C", "D")) it else "A" },
                    "explanations" to question.explanations.map { it.trim() }.filter { it.isNotBlank() }.take(5).ifEmpty { listOf("Pembahasan tersedia di modul.") },
                    "hints" to question.hints.map { it.trim() }.filter { it.isNotBlank() }.take(5),
                    "sourcePdfName" to "",
                    "sourcePage" to 0L,
                    "topic" to question.topic.trim().take(120).ifBlank { "Numerasi" },
                    "cpElement" to question.cpElement.trim().take(80).ifBlank { CpElement.BILANGAN.label },
                    "major" to Major.fromRaw(question.major).name,
                    "grade" to question.grade.coerceIn(10L, 12L),
                    "difficulty" to DifficultyLevel.fromLabel(question.difficulty).label,
                    "questionType" to QuestionType.fromLabel(question.questionType).label,
                    "favorite" to true,
                    "sourceType" to "BAWAAN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(questionId: String, newFavorite: Boolean): Result<Unit> {
        var path = "users/questions/$questionId"
        return try {
            val uid = requireUserId()
            val safeId = validateDocId(questionId, "soal")
            val ref = db.collection("users").document(uid).collection("questions").document(safeId)
            path = ref.path
            ref.update(
                mapOf(
                    "favorite" to newFavorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteQuestion(questionId: String): Result<Unit> {
        var path = "users/questions/$questionId"
        return try {
            val uid = requireUserId()
            val safeId = validateDocId(questionId, "soal")
            val ref = db.collection("users").document(uid).collection("questions").document(safeId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordPracticeAttempt(
        mode: PracticeMode,
        major: Major,
        topic: String,
        cpElement: String,
        sourceType: String,
        totalQuestions: Int,
        correctCount: Int,
        durationSeconds: Int,
        profile: UserProfile?
    ): Result<Long> {
        var path = "users/attempts"
        return try {
            val uid = requireUserId()
            val safeTotal = totalQuestions.coerceIn(1, 100)
            val safeCorrect = correctCount.coerceIn(0, safeTotal)
            val earnedPoints = ((safeCorrect * 20L) + if (safeCorrect == safeTotal) 25L else 10L).coerceIn(0L, 10000L)
            val attemptRef = db.collection("users").document(uid).collection("attempts").document()
            path = attemptRef.path

            val attemptPayload = mapOf(
                "userId" to uid,
                "mode" to mode.name,
                "major" to major.name,
                "topic" to topic.trim().take(120).ifBlank { "Latihan Campuran" },
                "cpElement" to cpElement.trim().take(80).ifBlank { CpElement.BILANGAN.label },
                "sourceType" to if (sourceType in listOf("PDF", "BAWAAN", "CAMPURAN")) sourceType else "BAWAAN",
                "totalQuestions" to safeTotal.toLong(),
                "correctCount" to safeCorrect.toLong(),
                "durationSeconds" to durationSeconds.coerceIn(0, 86400).toLong(),
                "earnedPoints" to earnedPoints,
                "createdAt" to FieldValue.serverTimestamp()
            )

            // Read latest user profile from Firestore/cache to prevent wiping existing points/badges
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()

            val today = todayKey()
            val yesterday = yesterdayKey()
            val currentStreak = userSnap.getLong("streakDays") ?: profile?.streakDays ?: 0L
            val lastDate = userSnap.getString("lastPracticeDate") ?: profile?.lastPracticeDate
            val newStreak = when (lastDate) {
                today -> currentStreak.coerceAtLeast(1L)
                yesterday -> (currentStreak + 1L).coerceAtMost(10000L)
                else -> 1L
            }

            val serverBadges = (userSnap.get("badges") as? List<*>)?.filterIsInstance<String>()
                ?: profile?.badges ?: emptyList()
            val updatedBadges = serverBadges.toMutableSet()
            val accuracyPct = (safeCorrect * 100) / safeTotal
            if (accuracyPct >= 70) {
                when (major) {
                    Major.TKJ -> updatedBadges.add("ahli_subnetting")
                    Major.DKV -> updatedBadges.add("master_grid")
                    Major.PRODUKSI_FILM -> updatedBadges.add("sinematografer_angka")
                    Major.RPL -> updatedBadges.add("algoritma_logis")
                    Major.SMA -> if (accuracyPct >= 80) updatedBadges.add("penalar_snbt")
                }
            }
            if (newStreak >= 7L) {
                updatedBadges.add("streak_7")
            }

            val currentPoints = userSnap.getLong("points") ?: profile?.points ?: 0L
            val newPoints = (currentPoints + earnedPoints).coerceAtMost(10000000L)
            val batch = db.batch()
            batch.set(attemptRef, attemptPayload)
            batch.update(
                userRef,
                mapOf(
                    "points" to newPoints,
                    "streakDays" to newStreak,
                    "lastPracticeDate" to today,
                    "badges" to updatedBadges.take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val displayName = (userSnap.getString("name") ?: profile?.name ?: "").trim().ifBlank { "Pelajar SoloTryOut" }
            syncLeaderboard(
                uid = uid,
                displayName = displayName,
                major = major,
                points = newPoints,
                streakDays = newStreak,
                badgeCount = updatedBadges.size.toLong(),
                questionsSolved = safeTotal.toLong()
            )

            Result.success(earnedPoints)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboard(
        uid: String,
        displayName: String,
        major: Major,
        points: Long,
        streakDays: Long,
        badgeCount: Long,
        questionsSolved: Long
    ) {
        val lbRef = db.collection("leaderboard").document(uid)
        try {
            val snap = lbRef.get().await()
            val prevSolved = snap.getLong("questionsSolved") ?: 0L
            lbRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(80),
                    "major" to major.name,
                    "points" to points.coerceAtLeast(0L),
                    "streakDays" to streakDays.coerceAtLeast(0L),
                    "badgeCount" to badgeCount.coerceIn(0L, 20L),
                    "questionsSolved" to (prevSolved + questionsSolved).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, lbRef.path)
        }
    }
}
