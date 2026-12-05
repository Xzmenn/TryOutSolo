# SoloTryOut v2.3

**SoloTryOut** adalah aplikasi Android berbasis Kotlin dan Jetpack Compose yang dirancang khusus untuk latihan soal numerasi SMA/SMK sesuai dengan Capaian Pembelajaran Kurikulum Merdeka (Kemendikdasmen) dengan integrasi AI OpenRouter dan Firebase Firestore / Auth.

---

## 🚀 Fitur Utama

1. **AI Pembuat Soal & Pembahasan dari PDF**
   - Upload dokumen materi PDF (mendukung file besar hingga 50MB dan 1000 halaman).
   - Pra-cek numerasi lokal secara efisien tanpa boros kuota RPM.
   - Pembuatan soal pilihan ganda (4 opsi) lengkap dengan petunjuk bertingkat (*hints*) dan pembahasan (*explanations*) multi-metode.

2. **Integrasi OpenRouter Multi-Model & Routing Provider**
   - Menggunakan model utama **DeepSeek V4.1 Flash 1017** dengan pinning provider khusus `sail-research/fp4` (`reasoning: { enabled: true }`) untuk penalaran kuantitatif tingkat lanjut.
   - Model cadangan (*fallbacks*):
     - **NVIDIA Nemotron-3.5 Lightning Free** (`nvidia/nemotron-3.5-lightning:free`)
     - **NVIDIA Nemotron-3.5 Super VL Free** (`nvidia/nemotron-3.5-super-vl:free`)

3. **Manajemen Riwayat Upload PDF & FIFO Storage**
   - Batas maksimal riwayat tersimpan sebanyak **10 item** dengan mekanisme FIFO otomatis (riwayat terlama digantikan unggahan terbaru).
   - Tampilan default 5 riwayat teratas dengan tombol Expand (ikon V) animasi halus untuk melihat sisa riwayat.
   - Fitur *Swipe-to-Delete* dengan dialog konfirmasi dan ikon tempat sampah merah.
   - File PDF asli dibersihkan dari storage setelah soal masuk ke bank soal untuk optimasi penyimpanan.

4. **Siklus Hidup Status Riwayat & Sesi Review**
   - Status terperinci: `Proses` -> `Siap Review` -> `Selesai` / `Gagal`.
   - Data soal berstatus `Siap Review` tetap tersimpan dan dapat dikerjakan ulang kapan saja meskipun aplikasi ditutup.
   - Status otomatis berubah menjadi `Selesai` setelah kuis diselesaikan dan disimpan ke Bank Soal.

5. **Latihan Kilat, Petunjuk Bertingkat, & Rekomendasi Adaptif**
   - Umpan balik kilat 1-2 kalimat untuk setiap jawaban.
   - Petunjuk konseptual bertingkat tanpa membocorkan jawaban akhir.
   - Rekomendasi latihan adaptif berdasarkan topik kelemahan siswa.

6. **Autentikasi & Penyimpanan Cloud**
   - Google Sign-In aman menggunakan Jetpack Credential Manager.
   - Sinkronisasi data dan bank soal menggunakan Firebase Firestore dengan aturan keamanan tanpa-kepercayaan (*zero-trust security rules*).

---

## 🛠️ Struktur Teknologi

- **Bahasa**: Kotlin
- **UI Framework**: Jetpack Compose & Material Design 3 (M3)
- **Arsitektur**: MVVM dengan Kotlin Coroutines & Flow
- **AI Backend**: OpenRouter API (`Chat Completions` dengan SSE streaming & `reasoning_details`)
- **Database & Auth**: Firebase Firestore & Firebase Authentication (Credential Manager)
- **Testing**: JUnit & Robolectric for Local JVM Testing

---

## ⚙️ Konfigurasi & Build

1. Pastikan variabel `OPENROUTER_API_KEY` diatur melalui panel **Secrets** di AI Studio (atau `.env.example`).
2. Jalankan build atau unit test dengan Gradle:
   ```bash
   gradle :app:testDebugUnitTest
   ```
3. Kompilasi APK debug melalui build system Android Studio / Gradle.
