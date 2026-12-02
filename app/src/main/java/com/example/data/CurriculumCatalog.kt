package com.example.data

import com.example.model.BadgeDefinition
import com.example.model.CpElement
import com.example.model.CurriculumTopic
import com.example.model.DifficultyLevel
import com.example.model.Major
import com.example.model.QuestionItem
import com.example.model.QuestionType

object CurriculumCatalog {

    val allBadges: List<BadgeDefinition> = listOf(
        BadgeDefinition(
            id = "pembuat_soal",
            title = "Pembuat Soal",
            description = "Berhasil membuat 10+ soal numerasi dari materi PDF di SoloTryOut."
        ),
        BadgeDefinition(
            id = "ahli_subnetting",
            title = "Ahli Subnetting",
            description = "Menyelesaikan latihan numerasi TKJ CIDR/VLSM dengan akurasi tinggi.",
            requiredMajor = Major.TKJ
        ),
        BadgeDefinition(
            id = "master_grid",
            title = "Master Grid",
            description = "Menguasai perhitungan rasio, proporsi grid, dan skala desain DKV.",
            requiredMajor = Major.DKV
        ),
        BadgeDefinition(
            id = "sinematografer_angka",
            title = "Sinematografer Angka",
            description = "Menguasai aspect ratio, FOV lensa, dan konversi fps Produksi Film.",
            requiredMajor = Major.PRODUKSI_FILM
        ),
        BadgeDefinition(
            id = "algoritma_logis",
            title = "Arsitek Logika",
            description = "Menaklukkan logika boolean, modulo, dan kompleksitas matriks RPL.",
            requiredMajor = Major.RPL
        ),
        BadgeDefinition(
            id = "penalar_snbt",
            title = "Penalar SNBT",
            description = "Menyelesaikan simulasi penalaran kuantitatif SMA dengan skor >= 80%.",
            requiredMajor = Major.SMA
        ),
        BadgeDefinition(
            id = "streak_7",
            title = "Konsisten 7 Hari",
            description = "Menjaga streak latihan numerasi mandiri selama 7 hari berturut-turut."
        )
    )

    /**
     * Urutan materi diselaraskan langsung dengan Capaian Pembelajaran (CP) Matematika
     * Fase E (Kelas 10) & Fase F (Kelas 11-12) Kemendikdasmen serta Panduan Mata Pelajaran
     * Kurikulum Merdeka (guru.kemendikdasmen.go.id & kurikulum.kemendikdasmen.go.id/panduan-mapel).
     */
    val curriculumTopics: List<CurriculumTopic> = listOf(
        // === FASE E (Kelas 10 - Semua Jurusan: Fondasi CP Kemendikdasmen + Konteks Kejuruan) ===
        CurriculumTopic(
            id = "e_bilangan_eksponen",
            title = "Eksponen, Logaritma & Sistem Bilangan",
            phaseLabel = "Fase E • Kelas 10",
            grade = 10,
            cpElement = CpElement.BILANGAN,
            cpSummary = "Menggeneralisasi sifat bilangan berpangkat (termasuk pecahan), logaritma, dan konversi basis bilangan.",
            vocationalContext = "RPL: Biner/Hex • TKJ: Konversi IP & Skala dB • DKV: DPI/PPI • Film: Exposure stop",
            applicableMajors = Major.entries.toSet(),
            orderIndex = 1,
            recommendedCount = 10,
            recommendedMinutes = 15
        ),
        CurriculumTopic(
            id = "e_bilangan_barisan",
            title = "Barisan, Deret & Bunga Tunggal/Majemuk",
            phaseLabel = "Fase E • Kelas 10",
            grade = 10,
            cpElement = CpElement.BILANGAN,
            cpSummary = "Menerapkan barisan & deret aritmetika/geometri dalam pertumbuhan nilai, rasio, dan bunga.",
            vocationalContext = "SMA: Pertumbuhan & bunga • RPL: Iterasi loop • DKV/Film: Skala bertingkat & frame rate",
            applicableMajors = Major.entries.toSet(),
            orderIndex = 2,
            recommendedCount = 10,
            recommendedMinutes = 15
        ),
        CurriculumTopic(
            id = "e_aljabar_spl",
            title = "SPLTV, SPtLDV & Aritmatika Terapan",
            phaseLabel = "Fase E • Kelas 10",
            grade = 10,
            cpElement = CpElement.ALJABAR_FUNGSI,
            cpSummary = "Memodelkan sistem persamaan & pertidaksamaan linear untuk optimasi kendala.",
            vocationalContext = "TKJ: Subnetting CIDR/VLSM • RPL: Modulo & Boolean • DKV: Layout Grid • Film: Aspect Ratio 16:9 / 2.35:1",
            applicableMajors = Major.entries.toSet(),
            orderIndex = 3,
            recommendedCount = 12,
            recommendedMinutes = 15
        ),
        CurriculumTopic(
            id = "e_aljabar_kuadrat",
            title = "Persamaan, Fungsi Kuadrat & Eksponensial",
            phaseLabel = "Fase E • Kelas 10",
            grade = 10,
            cpElement = CpElement.ALJABAR_FUNGSI,
            cpSummary = "Menganalisis titik optimum fungsi kuadrat dan laju perubahan eksponensial.",
            vocationalContext = "SMA: Optimasi parabola • RPL: Pertumbuhan O(2^n) • DKV: Proporsi Golden Ratio • Film: Konversi durasi fps",
            applicableMajors = Major.entries.toSet(),
            orderIndex = 4,
            recommendedCount = 12,
            recommendedMinutes = 18
        ),
        CurriculumTopic(
            id = "e_geometri_trigonometri",
            title = "Trigonometri Segitiga Siku-siku & Pengukuran",
            phaseLabel = "Fase E • Kelas 10",
            grade = 10,
            cpElement = CpElement.GEOMETRI,
            cpSummary = "Menentukan perbandingan trigonometri dan memecahkan masalah jarak/sudut kontekstual.",
            vocationalContext = "TKJ: Sudut elevasi antena • DKV: Konversi px/mm & simetri • Film: FOV lensa & sudut kamera",
            applicableMajors = Major.entries.toSet(),
            orderIndex = 5,
            recommendedCount = 10,
            recommendedMinutes = 15
        ),
        CurriculumTopic(
            id = "e_statistika_peluang",
            title = "Distribusi Data, Diagram Pencar & Peluang Majemuk",
            phaseLabel = "Fase E • Kelas 10",
            grade = 10,
            cpElement = CpElement.ANALISIS_DATA_PELUANG,
            cpSummary = "Membandingkan distribusi data (kuartil, jangkauan), diagram pencar, dan frekuensi harapan kejadian majemuk.",
            vocationalContext = "SMA: AKM Tabel/Grafik • RPL: Probabilitas bug • TKJ: Packet loss • DKV: Survei audiens",
            applicableMajors = Major.entries.toSet(),
            orderIndex = 6,
            recommendedCount = 10,
            recommendedMinutes = 15
        ),

        // === FASE F (Kelas 11 & 12 - Pendalaman Jurusan & Prasyarat SNBT) ===
        CurriculumTopic(
            id = "f_aljabar_fungsi",
            title = "Aljabar & Fungsi",
            phaseLabel = "Fase F • Kelas 11–12",
            grade = 11,
            cpElement = CpElement.ALJABAR_FUNGSI,
            cpSummary = "Mengoperasikan komposisi, invers fungsi, matematika finansial, serta pemodelan fungsi lanjutan.",
            vocationalContext = "RPL: Transformasi data & fungsi • TKJ: Optimasi bandwidth • DKV/Film: Budgeting & scaling • SMA: Komposisi SNBT",
            applicableMajors = Major.entries.toSet(),
            orderIndex = 7,
            recommendedCount = 15,
            recommendedMinutes = 20
        ),
        CurriculumTopic(
            id = "f_matriks_vektor",
            title = "Matriks & Vektor",
            phaseLabel = "Fase F • Kelas 11–12",
            grade = 11,
            cpElement = CpElement.GEOMETRI,
            cpSummary = "Mengoperasikan matriks 2D/3D, determinan, transformasi geometri, serta vektor posisi & arah.",
            vocationalContext = "RPL: Array 2D & grafika • DKV: Transformasi kanvas • TKJ: Vektor sinyal • Film: Lighting cone",
            applicableMajors = Major.entries.toSet(),
            orderIndex = 8,
            recommendedCount = 10,
            recommendedMinutes = 15
        ),
        CurriculumTopic(
            id = "f_statistika_peluang",
            title = "Statistika & Peluang",
            phaseLabel = "Fase F • Kelas 11–12",
            grade = 12,
            cpElement = CpElement.ANALISIS_DATA_PELUANG,
            cpSummary = "Menyelidiki korelasi bivariat, regresi linear, dan peluang kejadian bersyarat.",
            vocationalContext = "TKJ: Throughput vs Latency • RPL: Error rate • Film: Proyeksi audiens • SMA: Data Bivariat SNBT",
            applicableMajors = Major.entries.toSet(),
            orderIndex = 9,
            recommendedCount = 12,
            recommendedMinutes = 15
        ),
        CurriculumTopic(
            id = "f_kombinatorik",
            title = "Kombinatorik",
            phaseLabel = "Fase F • Kelas 11–12",
            grade = 12,
            cpElement = CpElement.ANALISIS_DATA_PELUANG,
            cpSummary = "Menerapkan kaidah pencacahan, permutasi, dan kombinasi pada pemodelan keputusan kuantitatif.",
            vocationalContext = "RPL: Kompleksitas password/routing • TKJ: Redundansi link • SMA: Penalaran Kuantitatif SNBT",
            applicableMajors = Major.entries.toSet(),
            orderIndex = 10,
            recommendedCount = 8,
            recommendedMinutes = 10
        )
    )

    fun topicsFor(major: Major, gradeFilter: Int? = null): List<CurriculumTopic> {
        return curriculumTopics
            .filter { major in it.applicableMajors }
            .filter { gradeFilter == null || (gradeFilter == 10 && it.grade == 10) || (gradeFilter >= 11 && it.grade >= 11) }
            .sortedBy { it.orderIndex }
    }

    val builtInQuestions: List<QuestionItem> = listOf(
        // === SMA ===
        QuestionItem(
            id = "bawaan_sma_1",
            questionText = "Sebuah kultur bakteri di laboratorium biologi SMA berkembang biak menjadi dua kali lipat setiap 20 menit. Jika pada pukul 08.00 terdapat 150 bakteri, berapa banyak bakteri pada pukul 10.00?",
            options = listOf("4.800", "9.600", "12.800", "19.200"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Rumus Eksponensial): Rentang waktu 08.00 ke 10.00 = 120 menit. Jumlah pembelahan n = 120 / 20 = 6 kali. N = 150 × 2^6 = 150 × 64 = 9.600 bakteri.",
                "Metode 2 (Iterasi Barisan Geometri): Menit 20 -> 300, Menit 40 -> 600, Menit 60 -> 1.200, Menit 80 -> 2.400, Menit 100 -> 4.800, Menit 120 -> 9.600 bakteri."
            ),
            hints = listOf(
                "Ubah selisih waktu 2 jam menjadi menit terlebih dahulu.",
                "Hitung berapa kali pembelahan terjadi setiap 20 menit.",
                "Gunakan rumus pertumbuhan eksponensial N(t) = N0 × 2^n dengan n = 6."
            ),
            topic = "Eksponen, Logaritma & Sistem Bilangan",
            cpElement = CpElement.BILANGAN.label,
            major = Major.SMA.name,
            grade = 10L,
            difficulty = DifficultyLevel.MUDAH.label,
            questionType = QuestionType.NUMERASI_MURNI.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_sma_2",
            questionText = "Dalam simulasi Penalaran Kuantitatif SNBT, fungsi kuadrat f(x) = -2x² + 16x - 14 memodelkan keuntungan bersih (dalam juta rupiah) dari produksi x ribu unit barang. Berapa keuntungan maksimum yang dapat dicapai?",
            options = listOf("Rp14 juta", "Rp18 juta", "Rp24 juta", "Rp32 juta"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Sumbu Simetri): x_puncak = -b / (2a) = -16 / (2 × -2) = 4. Substitusi x = 4: f(4) = -2(16) + 16(4) - 14 = -32 + 64 - 14 = 18 juta.",
                "Metode 2 (Melengkapkan Kuadrat): f(x) = -2(x² - 8x) - 14 = -2(x - 4)² + 32 - 14 = -2(x - 4)² + 18. Nilai maksimumnya adalah konstanta +18 juta."
            ),
            hints = listOf(
                "Koefisien x² bernilai negatif, berarti grafik terbuka ke bawah dan punya nilai maksimum di titik puncak.",
                "Cari nilai x puncak dengan rumus -b / (2a).",
                "Substitusikan x = 4 ke dalam persamaan f(x)."
            ),
            topic = "Persamaan, Fungsi Kuadrat & Eksponensial",
            cpElement = CpElement.ALJABAR_FUNGSI.label,
            major = Major.SMA.name,
            grade = 10L,
            difficulty = DifficultyLevel.SEDANG.label,
            questionType = QuestionType.PENALARAN_KUANTITATIF.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_sma_3",
            questionText = "Dari 6 siswa putra dan 4 siswa putri di kelas 12 SMA, akan dibentuk tim olimpiade numerasi beranggotakan 3 orang yang terdiri dari paling sedikit 2 siswa putri. Berapa banyak cara memilih tim tersebut?",
            options = listOf("36 cara", "40 cara", "46 cara", "60 cara"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Kombinasi Kasus per Kasus): Kasus (2 putri, 1 putra) = C(4,2) × C(6,1) = 6 × 6 = 36. Kasus (3 putri, 0 putra) = C(4,3) × C(6,0) = 4 × 1 = 4. Total = 36 + 4 = 40 cara.",
                "Metode 2 (Komplemen): Total cara memilih 3 dari 10 siswa = C(10,3) = 120. Kurangi kasus (0 putri, 3 putra) = C(6,3) = 20 dan (1 putri, 2 putra) = C(4,1) × C(6,2) = 4 × 15 = 60. Sisa = 120 - (20 + 60) = 40 cara."
            ),
            hints = listOf(
                "Frasa 'paling sedikit 2 siswa putri' berarti boleh 2 putri atau 3 putri.",
                "Urutan pemilihan tidak diperhatikan, jadi gunakan Kombinasi C(n, r).",
                "Jumlahkan hasil C(4,2)×C(6,1) dan C(4,3)."
            ),
            topic = "Kombinatorik",
            cpElement = CpElement.ANALISIS_DATA_PELUANG.label,
            major = Major.SMA.name,
            grade = 12L,
            difficulty = DifficultyLevel.SULIT.label,
            questionType = QuestionType.PENALARAN_KUANTITATIF.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_sma_4",
            questionText = "Diketahui fungsi f(x) = 3x - 2 dan g(x) = x + 4. Nilai dari (f ∘ g)⁻¹(19) adalah...",
            options = listOf("3", "5", "7", "9"),
            correctAnswer = "A",
            explanations = listOf(
                "Metode 1 (Cari Invers Komposisi): (f ∘ g)(x) = f(x + 4) = 3(x + 4) - 2 = 3x + 10. Maka (f ∘ g)⁻¹(y) = (y - 10) / 3. Untuk y = 19, hasilnya (19 - 10) / 3 = 3.",
                "Metode 2 (Sifat Persamaan Balik): Misalkan (f ∘ g)⁻¹(19) = a, artinya f(g(a)) = 19. 3(a + 4) - 2 = 19 -> 3(a + 4) = 21 -> a + 4 = 7 -> a = 3."
            ),
            hints = listOf(
                "Ingat bahwa jika h⁻¹(19) = a, maka h(a) = 19.",
                "Susun dahulu komposisi f(g(x)) = 3(x + 4) - 2.",
                "Selesaikan persamaan 3x + 10 = 19."
            ),
            topic = "Aljabar & Fungsi",
            cpElement = CpElement.ALJABAR_FUNGSI.label,
            major = Major.SMA.name,
            grade = 11L,
            difficulty = DifficultyLevel.SEDANG.label,
            questionType = QuestionType.PENALARAN_KUANTITATIF.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_matriks_1",
            questionText = "Dalam engine grafis 2D/transformasi kanvas, titik P(4, -2) ditranslasikan oleh vektor T = (3, 5) lalu didilatasi dengan pusat O(0,0) faktor skala k = 2. Di koordinat manakah titik P'' berada?",
            options = listOf("(7, 3)", "(14, 6)", "(11, 8)", "(14, -6)"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Transformasi Bertahap): Translasi P'(4+3, -2+5) = (7, 3). Dilatasi skala 2 dari pusat O: P''(2×7, 2×3) = (14, 6).",
                "Metode 2 (Komposisi Matriks & Vektor): P'' = 2 · ([4, -2] + [3, 5]) = 2 · [7, 3] = [14, 6]."
            ),
            hints = listOf(
                "Lakukan translasi terlebih dahulu dengan menjumlahkan vektor T ke titik P.",
                "Titik hasil translasi adalah (4 + 3, -2 + 5).",
                "Kalikan kedua koordinat hasil translasi dengan faktor skala k = 2."
            ),
            topic = "Matriks & Vektor",
            cpElement = CpElement.GEOMETRI.label,
            major = Major.RPL.name,
            grade = 11L,
            difficulty = DifficultyLevel.SEDANG.label,
            questionType = QuestionType.NUMERASI_MURNI.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_statistika_1",
            questionText = "Data latensi server (dalam ms) dari 5 pengujian adalah: 18, 22, 20, 25, dan 35. Jika satu pengujian tambahan mencatat 24 ms, berapakah perubahan rata-rata (mean) latensi tersebut?",
            options = listOf("Tetap 24 ms", "Turun 1 ms", "Naik 1 ms", "Turun 2 ms"),
            correctAnswer = "A",
            explanations = listOf(
                "Metode 1 (Hitung Mean Sebelum & Sesudah): Jumlah awal = 18+22+20+25+35 = 120, mean awal = 120/5 = 24 ms. Karena nilai baru tepat sama dengan mean awal (24 ms), mean baru = (120+24)/6 = 24 ms.",
                "Metode 2 (Sifat Keseimbangan Mean): Menambahkan data yang nilainya tepat sama dengan rata-rata lama tidak mengubah rata-rata himpunan data."
            ),
            hints = listOf(
                "Hitung rata-rata dari 5 data pertama terlebih dahulu.",
                "Jumlah 18 + 22 + 20 + 25 + 35 = 120.",
                "Bandingkan nilai data ke-6 (24 ms) dengan rata-rata 5 data pertama."
            ),
            topic = "Statistika & Peluang",
            cpElement = CpElement.ANALISIS_DATA_PELUANG.label,
            major = Major.TKJ.name,
            grade = 12L,
            difficulty = DifficultyLevel.MUDAH.label,
            questionType = QuestionType.PENALARAN_KUANTITATIF.label,
            sourceType = "BAWAAN"
        ),

        // === SMK RPL ===
        QuestionItem(
            id = "bawaan_rpl_1",
            questionText = "Dalam debugging memory address di aplikasi Android, developer menemukan alamat warna heksadesimal 0x2F. Berapakah nilai desimal dan representasi biner 8-bit dari nilai tersebut?",
            options = listOf("47 dan 00101111", "45 dan 00101101", "47 dan 00110111", "49 dan 00110001"),
            correctAnswer = "A",
            explanations = listOf(
                "Metode 1 (Konversi Posisioner): 2F₁₆ = (2 × 16¹) + (15 × 16⁰) = 32 + 15 = 47₁₀. Kemudian 47 = 32 + 8 + 4 + 2 + 1 = 00101111₂.",
                "Metode 2 (Nibble Langsung Hex ke Biner): 2₁₆ = 0010₂ dan F₁₆ = 1111₂. Digabungkan menjadi 00101111₂, yang bernilai 32 + 8 + 4 + 2 + 1 = 47₁₀."
            ),
            hints = listOf(
                "Huruf F pada sistem heksadesimal bernilai 15 dalam desimal.",
                "Setiap 1 digit heksadesimal setara dengan tepat 4 bit biner.",
                "Ubah 2 menjadi 0010 dan F menjadi 1111."
            ),
            topic = "Eksponen, Logaritma & Sistem Bilangan",
            cpElement = CpElement.BILANGAN.label,
            major = Major.RPL.name,
            grade = 10L,
            difficulty = DifficultyLevel.MUDAH.label,
            questionType = QuestionType.NUMERASI_MURNI.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_rpl_2",
            questionText = "Sebuah fungsi hash menggunakan aritmatika modulo: index = (id * 7 + 5) % 13. Jika user memiliki id = 24, di indeks array ke berapa data tersebut disimpan?",
            options = listOf("3", "4", "6", "9"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Hitung Langsung): 24 × 7 + 5 = 168 + 5 = 173. Bagi 173 dengan 13: 13 × 13 = 169, sehingga sisa baginya 173 - 169 = 4.",
                "Metode 2 (Sifat Aritmatika Modular): 24 ≡ 11 (mod 13). Maka (11 × 7 + 5) % 13 = (77 + 5) % 13 = 82 % 13. Karena 13 × 6 = 78, sisanya 82 - 78 = 4."
            ),
            hints = listOf(
                "Operator % (modulo) menghasilkan sisa pembagian bulat.",
                "Hitung dulu nilai 24 × 7 + 5.",
                "Cari kelipatan 13 terdekat yang tidak melebihi 173."
            ),
            topic = "SPLTV, SPtLDV & Aritmatika Terapan",
            cpElement = CpElement.ALJABAR_FUNGSI.label,
            major = Major.RPL.name,
            grade = 10L,
            difficulty = DifficultyLevel.SEDANG.label,
            questionType = QuestionType.NUMERASI_MURNI.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_rpl_3",
            questionText = "Sebuah algoritma sorting memiliki kompleksitas waktu T(n) = 2n² + 10n milidetik untuk mengurutkan n data. Jika n = 50 membutuhkan waktu 5.500 ms, berapa detik waktu yang dibutuhkan saat n digandakan menjadi 100?",
            options = listOf("11 detik", "20 detik", "21 detik", "22 detik"),
            correctAnswer = "C",
            explanations = listOf(
                "Metode 1 (Substitusi Langsung): T(100) = 2(100)² + 10(100) = 20.000 + 1.000 = 21.000 ms = 21 detik.",
                "Metode 2 (Perbandingan Suku Kuadratik): Saat n menjadi 2 kali lipat, suku kuadratik 2n² naik 4× (4 × 5.000 = 20.000 ms) dan suku linear 10n naik 2× (2 × 500 = 1.000 ms). Total = 21.000 ms = 21 detik."
            ),
            hints = listOf(
                "Substitusikan n = 100 ke dalam fungsi T(n) = 2n² + 10n.",
                "Jangan lupa konversi hasil akhir dari milidetik (ms) ke detik (dibagi 1.000).",
                "2(10.000) + 1.000 = 21.000 ms."
            ),
            topic = "Persamaan, Fungsi Kuadrat & Eksponensial",
            cpElement = CpElement.ALJABAR_FUNGSI.label,
            major = Major.RPL.name,
            grade = 10L,
            difficulty = DifficultyLevel.SEDANG.label,
            questionType = QuestionType.PENALARAN_KUANTITATIF.label,
            sourceType = "BAWAAN"
        ),

        // === SMK TKJ ===
        QuestionItem(
            id = "bawaan_tkj_1",
            questionText = "Seorang teknisi TKJ mengonfigurasi jaringan lab sekolah dengan prefix CIDR 192.168.10.0/26. Berapa jumlah maksimum host usable yang dapat diberikan ke komputer klien dalam satu subnet tersebut?",
            options = listOf("30 host", "62 host", "64 host", "126 host"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Rumus Bit Host): Alamat IPv4 memiliki 32 bit. Sisa bit host = 32 - 26 = 6 bit. Jumlah host usable = 2⁶ - 2 = 64 - 2 = 62 host (dikurangi network & broadcast).",
                "Metode 2 (Subnet Mask Desimal): Prefix /26 sama dengan mask 255.255.255.192. Magic number pada oktet ke-4 adalah 256 - 192 = 64 IP total. Kurangi 2 alamat khusus = 62 host usable."
            ),
            hints = listOf(
                "Total bit pada IPv4 adalah 32 bit.",
                "Hitung sisa bit untuk bagian host: 32 dikurangi angka prefix /26.",
                "Gunakan rumus 2^h - 2, dengan h adalah jumlah bit host."
            ),
            topic = "SPLTV, SPtLDV & Aritmatika Terapan",
            cpElement = CpElement.ALJABAR_FUNGSI.label,
            major = Major.TKJ.name,
            grade = 10L,
            difficulty = DifficultyLevel.MUDAH.label,
            questionType = QuestionType.NUMERASI_MURNI.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_tkj_2",
            questionText = "Sebuah link wireless point-to-point memiliki daya pancar 20 dBm, redaman kabel & konektor 3 dB, dan penguatan antena sebesar 12 dBi. Berapakah total EIRP (Effective Isotropic Radiated Power) sistem tersebut dalam dBm?",
            options = listOf("25 dBm", "29 dBm", "32 dBm", "35 dBm"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Link Budget Penjumlahan dB): EIRP = Tx Power - Cable Loss + Antenna Gain = 20 - 3 + 12 = 29 dBm.",
                "Metode 2 (Konversi Linear mW): 20 dBm = 100 mW. Loss 3 dB membagi daya jadi setengahnya (50 mW). Gain +12 dBi (~15,85×) menghasilkan ~792 mW ≈ 10^(2,9) mW = 29 dBm."
            ),
            hints = listOf(
                "Skala desibel (dB) mengubah perkalian/pembagian daya menjadi penjumlahan/pengurangan.",
                "Loss (redaman) bernilai negatif, sedangkan Gain (penguatan) bernilai positif.",
                "Hitung: 20 - 3 + 12."
            ),
            topic = "Eksponen, Logaritma & Sistem Bilangan",
            cpElement = CpElement.BILANGAN.label,
            major = Major.TKJ.name,
            grade = 10L,
            difficulty = DifficultyLevel.SEDANG.label,
            questionType = QuestionType.NUMERASI_MURNI.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_tkj_3",
            questionText = "Antena pemancar Wi-Fi dipasang pada puncak menara setinggi 18 meter di atas tanah datar. Jika sudut depresi sinyal menuju gedung penerima adalah 30°, berapa jarak mendatar antara menara dan gedung tersebut? (√3 ≈ 1,73)",
            options = listOf("18,0 meter", "24,5 meter", "31,14 meter", "36,0 meter"),
            correctAnswer = "C",
            explanations = listOf(
                "Metode 1 (Tangen Segitiga Siku-siku): tan(30°) = tinggi / jarak -> jarak = 18 / tan(30°) = 18 / (1/√3) = 18√3 ≈ 18 × 1,73 = 31,14 meter.",
                "Metode 2 (Rasio Segitiga Istimewa 30°-60°-90°): Sisi depan 30° : samping 30° : miring = 1 : √3 : 2. Karena sisi depan = 18 m, maka sisi samping = 18√3 ≈ 31,14 meter."
            ),
            hints = listOf(
                "Gambarkan segitiga siku-siku dengan sisi tegak 18 m dan sudut di bagian atas/bawah 30°.",
                "Hubungan sisi depan (tinggi) dan sisi samping (jarak mendatar) menggunakan fungsi tan(θ).",
                "tan(30°) = 1/√3, sehingga jarak = 18 × √3."
            ),
            topic = "Trigonometri Segitiga Siku-siku & Pengukuran",
            cpElement = CpElement.GEOMETRI.label,
            major = Major.TKJ.name,
            grade = 10L,
            difficulty = DifficultyLevel.SEDANG.label,
            questionType = QuestionType.PENALARAN_KUANTITATIF.label,
            sourceType = "BAWAAN"
        ),

        // === SMK DKV ===
        QuestionItem(
            id = "bawaan_dkv_1",
            questionText = "Desainer DKV membuat poster cetak berukuran 30 cm × 40 cm dengan resolusi standar cetak 300 PPI (pixels per inch). Jika 1 inci = 2,5 cm, berapa dimensi piksel kanvas yang harus disiapkan?",
            options = listOf("3.000 × 4.000 px", "3.600 × 4.800 px", "4.200 × 5.600 px", "9.000 × 12.000 px"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Konversi ke Inci dahulu): Lebar = 30 / 2,5 = 12 inci; Tinggi = 40 / 2,5 = 16 inci. Kalikan 300 PPI: 12 × 300 = 3.600 px dan 16 × 300 = 4.800 px.",
                "Metode 2 (Faktor Skala per cm): 300 PPI pada 1 inci (2,5 cm) berarti 300 / 2,5 = 120 px/cm. Maka 30 × 120 = 3.600 px dan 40 × 120 = 4.800 px."
            ),
            hints = listOf(
                "Ubah satuan centimeter (cm) ke inci terlebih dahulu dengan membagi 2,5.",
                "PPI adalah jumlah piksel per 1 inci.",
                "Lebar dalam inci = 12, lalu kalikan dengan 300."
            ),
            topic = "Trigonometri Segitiga Siku-siku & Pengukuran",
            cpElement = CpElement.GEOMETRI.label,
            major = Major.DKV.name,
            grade = 10L,
            difficulty = DifficultyLevel.MUDAH.label,
            questionType = QuestionType.NUMERASI_MURNI.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_dkv_2",
            questionText = "Sebuah layout UI/poster menggunakan sistem grid selebar 1.200 px dengan 12 kolom, margin kiri-kanan masing-masing 40 px, dan jarak antar kolom (gutter) sebesar 20 px. Berapa lebar 1 kolomnya?",
            options = listOf("70 px", "75 px", "80 px", "85 px"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Persamaan Linear): Untuk 12 kolom terdapat 11 gutter. Total margin = 2 × 40 = 80 px. Total gutter = 11 × 20 = 220 px. Sisa lebar untuk 12 kolom = 1.200 - 80 - 220 = 900 px. Lebar 1 kolom = 900 / 12 = 75 px.",
                "Metode 2 (Model Persamaan Aljabar): 12w + 2(40) + 11(20) = 1.200 -> 12w + 300 = 1.200 -> 12w = 900 -> w = 75 px."
            ),
            hints = listOf(
                "Jika ada 12 kolom berjajar, jumlah celah di antaranya (gutter) adalah 12 - 1 = 11.",
                "Kurangi lebar total 1.200 px dengan total margin kiri-kanan dan total gutter.",
                "Bagi sisa piksel tersebut dengan 12 kolom."
            ),
            topic = "SPLTV, SPtLDV & Aritmatika Terapan",
            cpElement = CpElement.ALJABAR_FUNGSI.label,
            major = Major.DKV.name,
            grade = 10L,
            difficulty = DifficultyLevel.SEDANG.label,
            questionType = QuestionType.PENALARAN_KUANTITATIF.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_dkv_3",
            questionText = "Sebuah percetakan DKV mematok biaya cetak brosur Rp150.000 untuk biaya setup awal ditambah Rp1.500 per lembar. Jika anggaran maksimal klien Rp600.000, berapa jumlah lembar maksimal yang dapat dicetak?",
            options = listOf("250 lembar", "300 lembar", "350 lembar", "400 lembar"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Pertidaksamaan Linear): 150.000 + 1.500x ≤ 600.000 -> 1.500x ≤ 450.000 -> x ≤ 300 lembar.",
                "Metode 2 (Sisa Anggaran): Setelah membayar setup awal 150.000, sisa dana adalah 450.000. Banyak lembar = 450.000 / 1.500 = 300 lembar."
            ),
            hints = listOf(
                "Pisahkan biaya tetap (setup) dengan biaya variabel per lembar.",
                "Kurangi anggaran total Rp600.000 dengan biaya tetap Rp150.000.",
                "Bagi sisa anggaran dengan harga per lembar Rp1.500."
            ),
            topic = "Matematika Finansial, Bunga Majemuk & Budgeting",
            cpElement = CpElement.BILANGAN.label,
            major = Major.DKV.name,
            grade = 11L,
            difficulty = DifficultyLevel.MUDAH.label,
            questionType = QuestionType.NUMERASI_MURNI.label,
            sourceType = "BAWAAN"
        ),

        // === SMK PRODUKSI FILM ===
        QuestionItem(
            id = "bawaan_film_1",
            questionText = "Sebuah proyek film pendek direkam dengan resolusi lebar 3.840 px menggunakan rasio aspek sinematik anamorphic 2,35 : 1 (dibulatkan ke kelipatan 2 terdekat). Berapakah tinggi piksel frame gambar tersebut?",
            options = listOf("1.600 px", "1.634 px", "1.920 px", "2.160 px"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Proporsi Rasio Aspek): Lebar / Tinggi = 2,35 / 1 -> Tinggi = 3.840 / 2,35 ≈ 1.634,04 px. Dibulatkan ke kelipatan 2 terdekat menjadi 1.634 px.",
                "Metode 2 (Perkalian Pecahan): 2,35 = 235/100 = 47/20. Tinggi = 3.840 × 20 / 47 = 76.800 / 47 ≈ 1.634 px."
            ),
            hints = listOf(
                "Rasio aspek 2,35 : 1 berarti lebar dibagi tinggi sama dengan 2,35.",
                "Untuk mencari tinggi, bagi lebar (3.840) dengan 2,35.",
                "Hasil 3.840 / 2,35 mendekati 1.634."
            ),
            topic = "SPLTV, SPtLDV & Aritmatika Terapan",
            cpElement = CpElement.ALJABAR_FUNGSI.label,
            major = Major.PRODUKSI_FILM.name,
            grade = 10L,
            difficulty = DifficultyLevel.MUDAH.label,
            questionType = QuestionType.NUMERASI_MURNI.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_film_2",
            questionText = "Untuk adegan slow-motion, kamerawan merekam aksi selama 5 detik nyata pada frame rate 120 fps. Saat diedit di timeline proyek standar 24 fps tanpa membuang frame, berapa detik durasi klip tersebut di layar?",
            options = listOf("15 detik", "20 detik", "25 detik", "30 detik"),
            correctAnswer = "C",
            explanations = listOf(
                "Metode 1 (Total Frame): Total frame terekam = 5 detik × 120 fps = 600 frame. Saat diputar pada 24 fps, durasinya = 600 / 24 = 25 detik.",
                "Metode 2 (Rasio Kecepatan): Faktor perlambatan = 120 fps / 24 fps = 5× lebih lambat. Jadi 5 detik nyata menjadi 5 × 5 = 25 detik."
            ),
            hints = listOf(
                "Hitung terlebih dahulu jumlah total gambar (frame) yang terekam selama 5 detik pada 120 fps.",
                "Setiap 1 detik pemutaran di timeline membutuhkan 24 frame.",
                "Bagi total frame (600) dengan 24 fps."
            ),
            topic = "Persamaan, Fungsi Kuadrat & Eksponensial",
            cpElement = CpElement.ALJABAR_FUNGSI.label,
            major = Major.PRODUKSI_FILM.name,
            grade = 10L,
            difficulty = DifficultyLevel.SEDANG.label,
            questionType = QuestionType.NUMERASI_MURNI.label,
            sourceType = "BAWAAN"
        ),
        QuestionItem(
            id = "bawaan_film_3",
            questionText = "Produksi film pendek membutuhkan 6 scene dengan total anggaran Rp18.000.000. Scene 1–2 bertipe indoor dengan biaya rata-rata Rp2.000.000/scene, sedangkan sisanya outdoor yang biayanya seragam. Berapa biaya per scene outdoor?",
            options = listOf("Rp3.000.000", "Rp3.500.000", "Rp4.000.000", "Rp4.500.000"),
            correctAnswer = "B",
            explanations = listOf(
                "Metode 1 (Persamaan Linear Budgeting): 2(2.000.000) + 4x = 18.000.000 -> 4.000.000 + 4x = 18.000.000 -> 4x = 14.000.000 -> x = Rp3.500.000/scene.",
                "Metode 2 (Sisa Anggaran): Biaya 2 scene indoor = 4 juta. Sisa anggaran untuk 4 scene outdoor = 18 - 4 = 14 juta. Biaya per scene = 14 / 4 = Rp3,5 juta."
            ),
            hints = listOf(
                "Total ada 6 scene; 2 indoor berarti sisanya ada 4 scene outdoor.",
                "Kurangi total anggaran Rp18 juta dengan total biaya 2 scene indoor.",
                "Bagi sisa anggaran dengan 4 scene outdoor."
            ),
            topic = "Matematika Finansial, Bunga Majemuk & Budgeting",
            cpElement = CpElement.BILANGAN.label,
            major = Major.PRODUKSI_FILM.name,
            grade = 11L,
            difficulty = DifficultyLevel.SEDANG.label,
            questionType = QuestionType.PENALARAN_KUANTITATIF.label,
            sourceType = "BAWAAN"
        )
    )

    fun questionsForMode(
        major: Major,
        topicTitle: String? = null,
        count: Int = 5
    ): List<QuestionItem> {
        val majorPool = builtInQuestions.filter { it.major == major.name }
        val allTopicMatching = if (!topicTitle.isNullOrBlank()) {
            val exactAll = builtInQuestions.filter {
                it.topic.equals(topicTitle, ignoreCase = true) ||
                    it.topic.contains(topicTitle, ignoreCase = true) ||
                    topicTitle.contains(it.cpElement, ignoreCase = true)
            }
            val exactMajor = exactAll.filter { it.major == major.name }
            (exactMajor + exactAll + majorPool).distinctBy { it.id }
        } else {
            majorPool
        }
        val combined = (allTopicMatching + builtInQuestions.filter { it.major != major.name }).distinctBy { it.id }
        return combined.take(count)
    }
}
