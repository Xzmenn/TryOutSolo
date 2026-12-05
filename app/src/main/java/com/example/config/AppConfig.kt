package com.example.config

/**
 * Konfigurasi Publik & Non-Sensitif Aplikasi SoloTryOut.
 *
 * Mengikuti pedoman PROMPT UPDATE v2.1:
 * - Seluruh data dan konstanta non-sensitif (nama app, URL publik, versi, limit kuota)
 *   wajib dipisahkan dari modul kriptografi dan master key enkripsi.
 * - Modul ini TIDAK PERNAH menyimpan master key atau secret token apapun.
 */
object AppConfig {
    const val APP_NAME: String = "SoloTryOut"
    const val APP_TAGLINE: String = "Latihan Mandiri, Hasil Maksimal."
    const val VERSION_NAME: String = "1.0.0"
    const val VERSION_CODE: Int = 1

    // Portal Referensi Resmi & Publik
    const val KEMENDIKDASMEN_CP_URL: String =
        "https://guru.kemendikdasmen.go.id/kurikulum/referensi-penerapan/capaian-pembelajaran/"
    const val PANDUAN_MAPEL_URL: String =
        "https://kurikulum.kemendikdasmen.go.id/panduan-mapel"
    const val SNPMB_PORTAL_URL: String =
        "https://snpmb.bppp.kemdikbud.go.id/"

    // Batasan Operasional
    const val DAILY_PDF_FREE_QUOTA: Int = 5
    const val MAX_PDF_PAGES: Int = 1000
    const val MAX_PDF_SIZE_BYTES: Long = 50L * 1024L * 1024L // 50 MB
    const val MAX_PDF_HISTORY_STORED: Int = 10
    const val MAX_PDF_HISTORY_PREVIEW: Int = 5
    const val MAX_QUESTIONS_PER_BATCH: Int = 50

    // Konfigurasi Animasi UI Standar (PROMPT UPDATE v2.1)
    const val DURATION_MICRO_INTERACTION_MS: Int = 150
    const val DURATION_PAGE_TRANSITION_MS: Int = 240
    const val DURATION_DIALOG_MS: Int = 280
    const val DURATION_SKELETON_MS: Int = 450
}
