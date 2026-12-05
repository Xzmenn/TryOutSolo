# SoloTryOut

**SoloTryOut** — *Latihan Mandiri, Hasil Maksimal.*

**SoloTryOut** adalah aplikasi Android berbasis **Kotlin** dan **Jetpack Compose (Material Design 3)** untuk latihan numerasi dan penalaran kuantitatif adaptif bagi siswa **SMA** dan **SMK** (**RPL**, **TKJ**, **DKV**, dan **Produksi Film**) sesuai **Capaian Pembelajaran Matematika Kemendikdasmen (Fase E & F)**, dengan dukungan pembuatan soal otomatis dari PDF melalui **BazaarLink AI** serta sinkronisasi cloud menggunakan **Firebase Firestore** dan **Firebase Authentication**.

---

## Fitur Utama

1. **Generator Soal & Pembahasan dari PDF (AI)**
   - Mendukung unggah dokumen PDF hingga **50 MB** dan **1.000 halaman** menggunakan `PdfBox-Android` dengan batas kuota harian (`5` unggahan/hari).
   - Pra-cek konten numerasi dan deteksi mata pelajaran secara lokal sebelum memanggil API agar hemat kuota.
   - Menghasilkan soal pilihan ganda (4 opsi) lengkap dengan **3 petunjuk bertingkat** (*hints*), **pembahasan multi-metode** (*explanations*), nomor halaman sumber (`sourcePage`), topik, dan elemen Capaian Pembelajaran (*Bilangan*, *Aljabar & Fungsi*, *Geometri & Pengukuran*, *Analisis Data & Peluang*).

2. **Integrasi BazaarLink AI (100% Free-Tier Multi-Model & Fallback)**
   - Endpoint: `https://api.bazaarlink.ai/v1/chat/completions` (OpenAI-compatible dengan SSE streaming & pemisahan tag `<thought>`/`<answer>` agar proses berpikir internal tidak bocor ke UI).
   - Model utama: **`auto:free`** untuk respons cepat tanpa biaya kredit.
   - Model cadangan otomatis (*fallback* berurutan):
     1. `qwen/qwen3.7-flash:free`
     2. `deepseek/deepseek-flash-free:free` (dengan konfigurasi `reasoning: { enabled: true }` khusus model ini)
     3. `nvidia/nemotron-3.5-lightning-free:free`
   - Dilengkapi batas timeout per-model (`perAttemptTimeoutMs` via OkHttp `callTimeout`), sehingga apabila satu model gratis melambat atau kehabisan kuota, permintaan otomatis beralih ke model cadangan berikutnya tanpa langsung gagal.

3. **Empat Mode Latihan & Tutor Adaptif**
   - **Fokus Topik (`FOKUS`)**: latihan mendalam per topik & elemen CP sesuai jurusan/kelas (10, 11, 12).
   - **Simulasi (`SIMULASI`)**: latihan try-out berwaktu untuk membiasakan ritme ujian.
   - **Latihan Kilat (`KILAT`)**: kuis cepat 5 soal dengan *micro-feedback* AI 1–2 kalimat setiap menjawab.
   - **PDF Saya (`PDF_SAYA`)**: latihan langsung dari soal hasil ekstraksi PDF pengguna.
   - **Rekomendasi Soal Adaptif & Info TKA/SNBT**: menyusun 3 soal target topik terlemah siswa serta rangkuman persiapan TKA/SNBT & CP Kemendikdasmen.

4. **Manajemen Riwayat Upload PDF & Bank Soal Pribadi**
   - Penyimpanan riwayat unggahan PDF berbasis **FIFO maksimal 10 item** (menampilkan 5 item teratas di dasbor dengan tombol *Expand*), dukungan *swipe-to-delete*, dan siklus status `processing` → `review_ready` → `completed` / `failed`.
   - File PDF sementara di perangkat langsung dibersihkan dengan penimpaan byte nol setelah ekstraksi selesai.
   - **Bank Soal Pribadi** mendukung filter, penanda soal favorit, pembuatan sesi kuis ulang, dan **ekspor ke file PDF** melalui `PdfExporter` (`FileProvider`).

5. **Peta Materi, Analitik, & Papan Peringkat**
   - **Peta Materi**: melacak penguasaan setiap topik Kurikulum Merdeka per jurusan & kelas.
   - **Analitik & Leaderboard**: menampilkan poin XP, *streak* harian, lencana pencapaian, akurasi per elemen CP, serta papan peringkat publik non-PII.
   - **Navigasi Adaptif**: `NavigationBar` dengan animasi sembunyi otomatis saat gulir untuk layar ponsel dan `NavigationRail` untuk layar lebar (`>= 600.dp`).

6. **Keamanan & Enkripsi Berlapis**
   - **Autentikasi**: Google Sign-In melalui **Jetpack Credential Manager** (`GetSignInWithGoogleOption`) yang terhubung ke Firebase Auth.
   - **Zero-Trust Firestore Rules**: pengguna hanya dapat membaca/menulis data miliknya sendiri pada `/users/{userId}/...`, sedangkan papan peringkat `/leaderboard/{userId}` hanya menyimpan data non-PII.
   - **Enkripsi Sesi Lokal (`AES-GCM`)**: `KeyLoader`, `CryptoManager`, dan `SecureLocalStore` memisahkan master key 256-bit di luar folder internal aplikasi sebelum menyimpan snapshot sesi lokal.

---

## Arsitektur & Struktur Proyek

Proyek mengikuti arsitektur **MVVM** dengan Kotlin Coroutines & `StateFlow` dan *lazy tab data loading*:

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Entry point, master key gate, adaptive scaffold & tab routing
├── config/
│   └── AppConfig.kt                 # Konstanta non-sensitif (limit PDF, durasi animasi, URL resmi)
├── data/
│   ├── AiService.kt                 # Klien BazaarLink AI (SSE parser, JSON extractor, multi-model fallback)
│   ├── CurriculumCatalog.kt         # Katalog topik CP Matematika SMA & SMK (RPL, TKJ, DKV, Produksi Film)
│   ├── FirestoreErrorHandler.kt     # Pemetaan error Firestore ke pesan ramah pengguna
│   └── SoloTryOutRepository.kt      # Operasi CRUD & listener real-time Firebase Firestore
├── model/
│   └── Models.kt                    # Model domain (UserProfile, PdfUpload, QuestionItem, PracticeAttempt, dll.)
├── secure/
│   ├── CryptoManager.kt             # Enkripsi/dekripsi lokal AES-GCM
│   ├── KeyLoader.kt                 # Provisioning & pemuatan master key 256-bit eksternal
│   └── SecureLocalStore.kt          # Penyimpanan snapshot sesi terenkripsi
├── ui/
│   ├── analytics/                   # Layar analitik & papan peringkat
│   ├── auth/                        # Layar masuk Google (Credential Manager)
│   ├── bank/                        # Bank Soal Pribadi & aksi ekspor PDF
│   ├── curriculum/                  # Peta Materi Kurikulum Merdeka
│   ├── dashboard/                   # Dasbor utama, riwayat PDF, rekomendasi adaptif, & info TKA/SNBT
│   ├── onboarding/                  # Splash screen & pemilihan jurusan/kelas awal
│   ├── pdf/                         # Modal unggah PDF & konfigurasi pembuatan soal AI
│   ├── practice/                    # Layar pemilihan topik & sesi latihan soal
│   └── theme/                       # Tema dinamis per jurusan (Color, Theme, Type + font lokal)
├── util/
│   ├── MotionHelper.kt              # Dukungan preferensi Reduce Motion
│   ├── PdfExporter.kt               # Ekspor Bank Soal ke PDF via Android PdfDocument & FileProvider
│   └── PdfHelper.kt                 # Validasi & ekstraksi teks PDF streaming (PdfBox-Android)
└── viewmodel/
    └── SoloTryOutViewModel.kt       # Manajemen UI state, sesi kuis, riwayat FIFO, & pemanggilan AI
```

---

## Skema Cloud Firestore

Skema database didefinisikan di `firebase-blueprint.json` dan diamankan oleh `firestore.rules`:

| Koleksi / Path | Deskripsi |
| --- | --- |
| `/users/{userId}` | Profil privat pengguna (`UserProfile`), jurusan, kelas, XP, streak, kuota PDF harian |
| `/users/{userId}/pdf_uploads/{uploadId}` | Riwayat unggahan PDF beserta status pemrosesan (`PdfUpload`) |
| `/users/{userId}/questions/{questionId}` | Bank Soal Pribadi hasil generate PDF maupun soal favorit (`QuestionItem`) |
| `/users/{userId}/attempts/{attemptId}` | Riwayat hasil sesi latihan untuk analitik (`PracticeAttempt`) |
| `/leaderboard/{userId}` | Papan peringkat publik non-PII (`LeaderboardEntry`) |

---

## Konfigurasi Secrets, Pengujian, & Build

1. **Konfigurasi API Key BazaarLink**
   - Jangan menaruh API key secara hardcoded di kode sumber atau `local.properties`.
   - Atur **`BAZAARLINK_API_KEY`** melalui panel **Secrets** di Google AI Studio (template tersedia di `.env.example`).
   - `Secrets Gradle Plugin` menyuntikkan nilai secret ke `BuildConfig` saat proses build. `AiService.resolveBazaarLinkApiKey()` secara otomatis melewati nilai placeholder `MY_*` dan menolak key lama OpenRouter (`sk-or-*`).

2. **Menjalankan Unit Test Lokal (JVM + Robolectric)**
   ```bash
   gradle :app:testDebugUnitTest
   ```
   Cakupan pengujian meliputi:
   - `AiServiceSseTest.kt`: parsing SSE streaming, pemisahan `<thought>`/`<answer>`, ekstraksi JSON terpotong, validasi resolver `BAZAARLINK_API_KEY`, dan konfigurasi model `:free`.
   - `SecurityAndCryptoUnitTest.kt`: validasi `CryptoManager`, `KeyLoader`, dan `SecureLocalStore`.
   - `ExampleRobolectricTest.kt` & `ExampleUnitTest.kt`: verifikasi komponen aplikasi dasar.

3. **Build APK Debug**
   ```bash
   gradle :app:assembleDebug
   ```
   Output APK debug dihasilkan di `app/build/outputs/apk/debug/app-debug.apk`.
