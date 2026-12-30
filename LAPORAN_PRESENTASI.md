# Laporan Presentasi Aplikasi Android: **Suara Masyarakat Kecil**

Dokumen ini disusun sebagai bahan presentasi proyek **Suara Masyarakat Kecil** (`Suara Masyarakat`), yaitu aplikasi Android pelaporan hambatan aksesibilitas dan fasilitas publik berbasis peta interaktif dengan dukungan penyimpanan lokal (*offline-first*) serta sinkronisasi backend **MongoDB Atlas** melalui **REST API di Railway**.

---

## 1. Ringkasan Proyek

| Aspek | Keterangan |
| :--- | :--- |
| **Nama Aplikasi** | Suara Masyarakat Kecil (label peluncur: `Suara Masyarakat`) |
| **Platform** | Android Native (Kotlin + Jetpack Compose) |
| **Application ID** | `com.aistudio.suaramasyarakat.vmqrtx` |
| **Namespace** | `com.example` |
| **Versi Aplikasi** | `1.0` (`versionCode = 1`) |
| **Kompatibilitas Android** | `minSdk 24` (Android 7.0) s.d. `targetSdk 36` / `compileSdk 36` |
| **Arsitektur** | **MVVM (Model–View–ViewModel)** + **Repository Pattern** (*Offline-First*) |
| **Backend API** | Node.js (Express) + MongoDB Atlas, di-host di **Railway** |
| **URL Server Bawaan** | `https://android-production-ea6f06b4.up.railway.app/` |
| **Desain UI** | Material Design 3 — tema *Crisp Civic Emerald* (hijau emerald `#00543D`, aksen amber `#904D00` / `#FE932C`) |

### Tujuan Utama
1. Memudahkan warga melaporkan hambatan aksesibilitas ruang publik (trotoar rusak, halte tanpa *ramp*, selokan terbuka, pintu gedung tanpa akses kursi roda, dll.).
2. Menyediakan pemetaan sebaran laporan secara visual dan interaktif (layer Peta Klasik & Satelit).
3. Memungkinkan warga melacak status tiket laporan yang dikirimkan dari perangkatnya.
4. Menyediakan panel khusus pengelola/admin untuk memverifikasi, memberi catatan tindak lanjut, menugaskan tim lapangan, dan menandai laporan selesai beserta foto sesudah perbaikan.

---

## 2. Struktur Template & Arsitektur Aplikasi

Aplikasi ini mengadopsi pola arsitektur **MVVM + Repository Pattern** yang memisahkan lapisan tampilan (UI), pengelolaan state, sumber data lokal, sumber data jarak jauh, serta utilitas perangkat.

```text
┌────────────────────────────────────────────────────────────────┐
│                        UI Layer (Compose)                      │
│  MainActivity + 6 Screen (InformasiAwal, Beranda, BuatLaporan, │
│  LacakLaporan, ReportDetail, AdminDashboard) + CivicComponents │
│                + LeafletMapView (Leaflet.js WebView)           │
└───────────────────────────────┬────────────────────────────────┘
                                │ StateFlow / Event
┌───────────────────────────────▼────────────────────────────────┐
│                     Presentation Layer                         │
│           MainViewModel (AndroidViewModel + Coroutines)        │
└───────────────────────────────┬────────────────────────────────┘
                                │ Suspend / Flow
┌───────────────────────────────▼────────────────────────────────┐
│                         Data Layer                             │
│                       ReportRepository                         │
│          ┌────────────────────┴────────────────────┐           │
│          ▼                                         ▼           │
│    Local Storage (Offline-First)          Remote API Layer     │
│  • Room Database (AppDatabase, v2)      • Retrofit 2 + Gson    │
│  • ReportDao & ReportEntity             • OkHttp Logging       │
│  • DataStore (UserPreferences)          • ApiService & DTO     │
└────────────────────────────────────────────────────┬───────────┘
                                                     │ HTTPS JSON
┌────────────────────────────────────────────────────▼───────────┐
│                Backend Server (Railway / Node.js)              │
│   Express REST API (backend/server.js) + Bearer Token Auth     │
│                         │                                      │
│                         ▼                                      │
│                    MongoDB Atlas                               │
└────────────────────────────────────────────────────────────────┘
```

### Struktur Alur Layar (Template Navigasi)
Navigasi dikelola secara *type-safe* menggunakan **Navigation Compose** dengan rute `@Serializable`:
1. **Informasi Awal (`InformasiAwalScreen`)** — Layar *onboarding* saat pertama kali aplikasi dibuka (disimpan di DataStore).
2. **Beranda (`BerandaScreen`)** — Peta sebaran laporan interaktif, filter tingkat keparahan (*Semua, Kritis, Berat, Sedang, Ringan*), ringkasan statistik, filter kategori ruang, daftar laporan terbaru, dan dialog peta layar penuh.
3. **Buat Laporan (`BuatLaporanScreen`)** — Formulir pelaporan 4 bagian:
   - Lokasi fasilitas (Deteksi GPS + *reverse geocoding* + pemilih titik peta layar penuh dengan target bidik, toggle Satelit, dan tombol GPS).
   - Klasifikasi hambatan dinamis (4 kategori ruang × 6 jenis hambatan = 24 pilihan + opsi *Pengaduan Lain*).
   - Tingkat keparahan & kelompok terdampak.
   - Dokumentasi foto (Kamera langsung atau Galeri via *Android Photo Picker* tanpa izin penyimpanan luas) & catatan tambahan.
4. **Lacak Laporan (`LacakLaporanScreen`)** — Riwayat dan pelacakan status tiket laporan milik perangkat pengguna.
5. **Detail Laporan (`ReportDetailScreen`)** — Informasi lengkap tiket, indikator progres 4 tahap (*Menunggu → Verifikasi → Pengerjaan → Selesai*), peta mini lokasi, foto sebelum/sesudah perbaikan, kelompok terdampak, dan catatan petugas.
6. **Dashboard Pengelola / Admin (`AdminDashboardScreen`)** — Dilindungi login admin ke server backend (`POST /api/admin/login` dengan Bearer token), terdiri dari 3 tab:
   - *Kotak Masuk* (pencarian, filter status, urutkan keparahan, verifikasi/tolak/selesai + foto sesudah).
   - *Peta Admin* (sebaran seluruh titik laporan + toggle Satelit).
   - *Rekapitulasi* (distribusi kategori ruang & sebaran tingkat keparahan).

---

## 3. Struktur Direktori & Daftar File Program

### A. Proyek Android (`/`)

#### File Konfigurasi Utama
| File | Fungsi |
| :--- | :--- |
| `settings.gradle.kts` | Mengatur nama proyek (`Suara Masyarakat`) dan modul `:app`. |
| `build.gradle.kts` | Konfigurasi plugin Gradle tingkat root. |
| `app/build.gradle.kts` | Konfigurasi Android SDK, `applicationId`, `BuildConfig.API_BASE_URL` (URL Railway), `signingConfigs`, dan daftar dependensi. |
| `gradle/libs.versions.toml` | *Version Catalog* untuk memusatkan versi AGP, Kotlin, KSP, dan semua pustaka pihak ketiga. |
| `gradle.properties` | Properti build Gradle dan memori JVM. |
| `app/proguard-rules.pro` | Aturan ProGuard/R8 untuk build rilis. |
| `metadata.json` | Metadata identitas aplikasi untuk platform AI Studio (`Suara Masyarakat`). |
| `product_requirements_document_suara_masyarakat_kecil.md` | Dokumen spesifikasi kebutuhan produk (PRD) awal proyek. |
| `README.md` | Dokumentasi ringkas proyek dan cara menjalankan aplikasi. |

#### Manifest & Sumber Daya Android (`app/src/main/`)
| File / Folder | Fungsi |
| :--- | :--- |
| `AndroidManifest.xml` | Deklarasi izin (`INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `CAMERA`), fitur opsional kamera/GPS, serta `FileProvider`. |
| `res/values/strings.xml` | Resource teks aplikasi termasuk `app_name`. |
| `res/values/themes.xml` | Tema dasar Android XML sebelum Compose dirender. |
| `res/xml/file_paths.xml` | Konfigurasi path `FileProvider` untuk hasil tangkapan kamera sementara. |
| `res/font/work_sans.ttf` | Font lokal **Work Sans** (tipografi isi & heading utama). |
| `res/font/manrope.ttf` | Font lokal **Manrope** (tipografi sekunder/UI). |
| `res/font/reddit_mono.ttf` | Font lokal **Reddit Mono** (kode tiket & koordinat GPS). |
| `res/drawable/ic_app_emblem.png` | Ilustrasi emblem utama ikon aplikasi. |
| `res/drawable/ic_launcher_background.xml` | Latar ikon adaptif aplikasi (`#015B3F`). |
| `res/drawable/ic_launcher_foreground.xml` | Lapisan depan ikon adaptif aplikasi. |
| `res/drawable/img_report_sidewalk.jpg` | Aset foto contoh laporan trotoar rusak. |
| `res/drawable/img_report_busstop.jpg` | Aset foto contoh laporan halte tanpa ramp. |
| `res/drawable/img_report_drain_fixed.jpg` | Aset foto contoh hasil perbaikan penutup selokan. |
| `res/mipmap-anydpi-v26/` & `res/mipmap-{mdpi..xxxhdpi}/` | Konfigurasi ikon peluncur adaptif dan PNG berbagai kepadatan layar. |

#### Kode Sumber Kotlin (`app/src/main/java/com/example/`) — Total 27 File `.kt`

**1. Entry Point & Aplikasi (2 file)**
| File | Tanggung Jawab |
| :--- | :--- |
| `SuaraApplication.kt` | Kelas `Application` untuk inisialisasi database Room, DataStore, dan `ReportRepository`. |
| `MainActivity.kt` | Activity utama Compose (`enableEdgeToEdge`), `NavHost` type-safe, top bar (termasuk tombol pengaturan server/ikon awan & toggle online/offline), bottom navigation bar, `ServerConfigDialog`, serta dialog login admin. |

**2. Lapisan Data — Model, Lokal, Jarak Jauh, Repository (9 file)**
| File | Tanggung Jawab |
| :--- | :--- |
| `data/model/ReportModels.kt` | Enum & konstanta domain: `SpaceCategory` (4 kategori × 6 hambatan), `SeverityLevel`, `ReportStatus`, dan `AffectedGroups`. |
| `data/local/ReportEntity.kt` | Entitas tabel SQLite Room (`reports`) untuk menyimpan seluruh atribut laporan dan status sinkronisasi. |
| `data/local/ReportDao.kt` | Antarmuka query Room (observasi `Flow`, insert, ambil laporan belum sinkron, pembaruan progres admin, koreksi koordinat laporan awal). |
| `data/local/AppDatabase.kt` | Konfigurasi singleton Room Database (`v2`). |
| `data/local/UserPreferencesRepository.kt` | Penyimpanan key-value **DataStore** untuk status onboarding, ID unik perangkat (`device_uid`), simulasi offline, dan URL API backend. |
| `data/remote/ReportDto.kt` | Model JSON request/response (`ReportDto`, `CreateReportRequest`, `UpdateReportRequest`, `AdminLoginRequest`, dll.). |
| `data/remote/ApiService.kt` | Definisi endpoint Retrofit REST API (`/api/health`, `/api/reports`, `/api/admin/login`, `PATCH /api/reports/:id`). |
| `data/remote/RetrofitClient.kt` | Validasi URL (`https://` atau lokal emulator `10.0.2.2`), klien OkHttp + logging, dan singleton Retrofit. |
| `data/repository/ReportRepository.kt` | Pusat logika sinkronisasi *offline-first* (Room ↔ Retrofit), pembuatan kode tiket (`SMK-YYYYMMDD-XXXX`), *seeding* 4 laporan contoh Jakarta Pusat dengan koordinat akurat, upload gambar Base64, dan login admin. |

**3. State Management (1 file)**
| File | Tanggung Jawab |
| :--- | :--- |
| `ui/viewmodel/MainViewModel.kt` | Mengelola `StateFlow` laporan, statistik, filter Beranda, layer peta, status koneksi jaringan (`ConnectivityManager`), sinkronisasi otomatis ke Railway saat dibuka, dan sesi token admin. |

**4. Komponen UI & Peta (2 file)**
| File | Tanggung Jawab |
| :--- | :--- |
| `ui/components/CivicComponents.kt` | Komponen UI pakai ulang: `ReportPreviewCard`, `StatSummaryCard`, `SeverityBadge`, `ReportThumbnail` (Coil), helper ikon kategori & warna status. |
| `ui/components/LeafletMapView.kt` | Wrapper Compose untuk **Leaflet.js 1.9.4** di dalam `WebView`: layer OpenStreetMap standar (dengan cadangan otomatis ke OSM Humanitarian & OpenTopoMap) serta Satelit (`Esri World Imagery`), pin SVG *teardrop* berbasis warna keparahan, *auto-fit* area laporan, bridge JavaScript–Kotlin aman, gestur mulus di dalam `LazyColumn`, dan label atribusi. |

**5. Layar / Screens (6 file)**
| File | Tanggung Jawab |
| :--- | :--- |
| `ui/screens/InformasiAwalScreen.kt` | Layar pengantar (*onboarding*) aplikasi. |
| `ui/screens/BerandaScreen.kt` | Peta interaktif utama, filter chip keparahan & kategori, ringkasan statistik, daftar laporan terbaru, dialog peta layar penuh, dan `AdminLoginDialog`. |
| `ui/screens/BuatLaporanScreen.kt` | Form laporan lengkap: GPS, pemilih titik peta layar penuh (dengan titik bidik presisi, toggle Satelit, & GPS), dropdown hambatan dinamis, kamera/galeri, dan dialog sukses tiket. |
| `ui/screens/LacakLaporanScreen.kt` | Daftar laporan perangkat sendiri beserta status pengerjaan. |
| `ui/screens/ReportDetailScreen.kt` | Tampilan detail tiket, progres 4 langkah, peta lokasi mini, dokumentasi foto sebelum/sesudah, dan catatan admin. |
| `ui/screens/AdminDashboardScreen.kt` | Panel pengelola laporan: Kotak Masuk, Peta Admin, dan Rekapitulasi grafik batang/distribusi. |

**6. Tema Desain (4 file)**
| File | Tanggung Jawab |
| :--- | :--- |
| `ui/theme/Color.kt` | Palet warna terang/gelap *Crisp Civic Emerald* dan warna semantik tingkat keparahan. |
| `ui/theme/Type.kt` | Skala tipografi Material 3 dengan font lokal Work Sans, Manrope, dan Reddit Mono. |
| `ui/theme/Shape.kt` | Konfigurasi sudut membulat (*border radius*) komponen. |
| `ui/theme/Theme.kt` | Komposabel `SuaraMasyarakatTheme` dan `CompositionLocal` warna kustom (`LocalCivicColors`). |

**7. Utilitas (3 file)**
| File | Tanggung Jawab |
| :--- | :--- |
| `util/LocationHelper.kt` | Pembacaan GPS (`FusedLocationProviderClient`), *reverse geocoding* Android `Geocoder`, dan cadangan **OpenStreetMap Nominatim** HTTPS. |
| `util/ImageUtils.kt` | Pembuatan URI kamera sementara (`FileProvider`), kompresi foto JPEG ke penyimpanan internal aplikasi, dan konversi gambar ke Base64 Data URL untuk upload API. |
| `util/TimeFormatter.kt` | Pemformatan waktu relatif bahasa Indonesia, tanggal/jam lengkap, serta string koordinat GPS. |

---

### B. Proyek Backend API (`/backend/`) — Siap Deploy ke Railway

| File | Fungsi |
| :--- | :--- |
| `backend/server.js` | Server **Express.js** yang menghubungkan aplikasi Android ke **MongoDB Atlas**, menyediakan endpoint publik & admin berproteksi token HMAC Bearer. |
| `backend/package.json` | Manifest Node.js (`>=20.0.0`), skrip `start`/`dev`, dan dependensi backend. |
| `backend/railway.json` | Konfigurasi build & start otomatis untuk deployment di **Railway**. |
| `backend/.env.example` | Contoh variabel lingkungan wajib (`MONGODB_URI`, `ADMIN_PASSCODE`, `TOKEN_SECRET`, dll.) tanpa kredensial asli. |
| `backend/README.md` | Panduan deployment backend ke Railway dan daftar endpoint REST API. |

---

## 4. Teknologi, Library & Layanan yang Digunakan

### A. Android Frontend & Build Tools
| Kategori | Teknologi / Library | Versi | Kegunaan |
| :--- | :--- | :--- | :--- |
| **Bahasa** | Kotlin | `2.2.21` | Bahasa pemrograman utama aplikasi Android |
| **Build System** | Android Gradle Plugin (AGP) + Gradle Kotlin DSL | `9.1.1` | Otomasi kompilasi, `BuildConfig`, dan *packaging* APK |
| **Codegen** | KSP (*Kotlin Symbol Processing*) | `2.3.5` | Pemrosesan anotasi compile-time untuk Room |
| **UI Toolkit** | Jetpack Compose + Material 3 (BOM) | `2025.09.00` | Pembuatan antarmuka deklaratif modern & adaptif |
| **Ikon** | Material Icons Extended | ikut BOM | Ikon fungsional & navigasi yang konsisten |
| **Activity & Core** | AndroidX Core KTX / Activity Compose | `1.17.0` / `1.11.0` | Dukungan *edge-to-edge*, *Photo Picker*, permission launcher |
| **Lifecycle** | Lifecycle Runtime KTX / Compose / ViewModel | `2.9.4` | State management reaktif (`collectAsStateWithLifecycle`) |
| **Navigasi** | Navigation Compose | `2.9.5` | Perpindahan layar *type-safe* berbasis `@Serializable` |
| **Serialisasi** | Kotlinx Serialization JSON | `1.9.0` | Definisi rute navigasi type-safe |
| **Database Lokal** | Room (`runtime`, `ktx`, `compiler`) | `2.8.1` | Cache SQLite terstruktur untuk mode *offline-first* |
| **Preferensi Lokal** | DataStore Preferences | `1.1.7` | Menyimpan status onboarding, ID perangkat, dan URL server |
| **Networking** | Retrofit 2 + Converter Gson | `2.11.0` | Komunikasi REST API JSON ke server Railway |
| **HTTP Client** | OkHttp Logging Interceptor | `4.12.0` | Timeout, validasi URL, dan logging dasar HTTP |
| **Gambar** | Coil Compose | `2.7.0` | Pemuatan dan tampilan foto bukti laporan dari lokal/URL |
| **Peta** | Leaflet.js (`WebView`) | `1.9.4` | Peta interaktif OpenStreetMap (cadangan HOT/OpenTopoMap) & layer Satelit Esri |
| **Lokasi** | Google Play Services Location | `21.3.0` | Deteksi koordinat GPS akurasi tinggi (`FusedLocationProviderClient`) |
| **Tipografi Lokal** | Work Sans, Manrope, Reddit Mono (`.ttf`) | Bundled | Konsistensi font tanpa ketergantungan jaringan |

### B. Layanan Peta & Geocoding Eksternal (Tanpa API Key Berbayar)
- **OpenStreetMap Standard Tiles** (`https://tile.openstreetmap.org/{z}/{x}/{y}.png`) — layer peta klasik gratis tanpa API key, disertai *User-Agent* khusus aplikasi dan atribusi `© OpenStreetMap contributors`.
- **Esri World Imagery** (`https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}`) — layer peta satelit untuk memverifikasi posisi fisik bangunan/trotoar.
- **Android Geocoder** + cadangan **OpenStreetMap Nominatim** (`https://nominatim.openstreetmap.org/reverse`) — mengubah koordinat GPS menjadi nama jalan dan kecamatan berbahasa Indonesia.

### C. Backend, Database & Hosting Cloud
| Kategori | Teknologi / Library | Versi | Kegunaan |
| :--- | :--- | :--- | :--- |
| **Runtime** | Node.js | `>=20.0.0` | Lingkungan eksekusi server API |
| **Framework API** | Express.js | `^4.21.2` | Routing REST API (`/api/health`, `/api/reports`, `/api/admin/login`) |
| **Database Cloud** | MongoDB Atlas (driver `mongodb`) | `^6.13.0` | Penyimpanan cloud terpusat untuk seluruh laporan warga |
| **Keamanan HTTP** | Helmet | `^8.1.0` | Header keamanan HTTP otomatis |
| **Akses Lintas Origin** | CORS | `^2.8.5` | Pengaturan izin akses API |
| **Environment** | dotenv | `^16.4.7` | Pengelolaan variabel rahasia (`MONGODB_URI`, `ADMIN_PASSCODE`) di server |
| **Hosting Server** | Railway | Cloud | Deployment HTTPS publik (`android-production-ea6f06b4.up.railway.app`) |

---

## 5. Struktur Database

Aplikasi **Suara Masyarakat Kecil** menggunakan arsitektur penyimpanan ganda (*Offline-First*): database lokal di perangkat Android untuk kecepatan serta ketersediaan saat luring (*offline*), dan database cloud **MongoDB Atlas** sebagai sumber data terpusat lintas perangkat.

### A. Database Lokal Relasional — Room SQLite (`suara_masyarakat_db`, v2)
- **File sumber:** `app/src/main/java/com/example/data/local/AppDatabase.kt` & `ReportEntity.kt`
- **Nama tabel:** `reports`
- **Konfigurasi:** `version = 2`, `exportSchema = false`, `fallbackToDestructiveMigration(dropAllTables = true)`

| Kolom | Tipe Kotlin / SQLite | Keterangan |
| :--- | :--- | :--- |
| `id` | `String` (**PK**) | ID unik laporan (contoh: `"rep-0142"`, `"rep-xxxxxxxx"`, atau `_id` dari MongoDB). |
| `ticketCode` | `String` | Kode tiket laporan, format `SMK-YYYYMMDD-XXXX` (data awal `SR-...`). |
| `deviceUid` | `String` | UUID unik perangkat pelapor yang dibuat dari DataStore. |
| `isOwnedByThisDevice` | `Boolean` | Penanda apakah laporan dikirim dari perangkat ini (filter layar *Lacak Laporan*). |
| `placeName` | `String` | Nama tempat atau patokan lokasi kejadian. |
| `district` | `String` | Nama kecamatan atau wilayah. |
| `address` | `String` | Alamat lengkap hasil *reverse geocoding* atau input pengguna. |
| `latitude` | `Double` | Koordinat lintang GPS (`-90` s.d. `90`). |
| `longitude` | `Double` | Koordinat bujur GPS (`-180` s.d. `180`). |
| `spaceCategory` | `String` | Kunci kategori ruang: `public_space`, `public_service`, `transit`, `residential`. |
| `barrierType` | `String` | Jenis hambatan / judul laporan yang dipilih atau ditulis pengguna. |
| `severity` | `String` | Tingkat keparahan: `mild`, `moderate`, `severe`, `critical`. |
| `affectedGroupsCsv` | `String` | Daftar kelompok terdampak dipisah tanda `|` (dibaca sebagai `List<String>` lewat getter `affectedGroups`). |
| `description` | `String` | Deskripsi atau catatan tambahan pelapor. |
| `photoBeforePath` | `String?` | Path file JPEG internal, `drawable:...`, URL `https://`, atau Data URL Base64. |
| `photoAfterPath` | `String?` | Foto hasil perbaikan dari admin (opsional). |
| `status` | `String` | Status tiket: `pending`, `verified`, `in_progress`, `resolved`, `rejected`. |
| `adminNote` | `String` | Catatan tindak lanjut dari pengelola/admin. |
| `assignedTeam` | `String` | Nama tim petugas lapangan yang ditugaskan. |
| `createdAtMillis` | `Long` | Waktu pembuatan laporan (epoch milidetik). |
| `updatedAtMillis` | `Long` | Waktu pembaruan terakhir (epoch milidetik). |
| `isSynced` | `Boolean` | Status sinkronisasi ke MongoDB Atlas (default: `false`). |

### B. Penyimpanan Preferensi Lokal — DataStore (`suara_prefs`)
- **File sumber:** `app/src/main/java/com/example/data/local/UserPreferencesRepository.kt`

| Key | Tipe Data | Nilai Default | Kegunaan |
| :--- | :--- | :--- | :--- |
| `is_first_launch` | `Boolean` | `true` | Menentukan apakah layar *onboarding* ditampilkan. |
| `device_uid` | `String` | UUID acak otomatis | Identitas anonim perangkat pelapor. |
| `is_simulated_offline` | `Boolean` | `false` | Status tombol simulasi mode Online/Offline. |
| `api_base_url` | `String` | `BuildConfig.API_BASE_URL` | Alamat URL HTTPS server backend Railway. |

### C. Database Cloud NoSQL — MongoDB Atlas (`suara_masyarakat_kecil`)
- **File sumber:** `backend/server.js` (dikonfigurasi melalui `MONGODB_DB_NAME`, default `suara_masyarakat_kecil`)
- **Koleksi utama:** `reports`
- **Indeks koleksi:**
  - `{ createdAt: -1 }` — mempercepat pengurutan laporan terbaru (batas ambil `200` dokumen per permintaan).
  - `{ ticketCode: 1 }` (**unique**) — mencegah duplikasi kode tiket laporan.
- **Nilai enum yang diizinkan (validasi server):**
  - `ALLOWED_CATEGORIES`: `public_space`, `public_service`, `transit`, `residential`
  - `ALLOWED_SEVERITIES`: `mild`, `moderate`, `severe`, `critical`
  - `ALLOWED_STATUSES`: `pending`, `verified`, `in_progress`, `resolved`, `rejected`

| Field Dokumen | Tipe MongoDB / JSON | Validasi & Default | Keterangan |
| :--- | :--- | :--- | :--- |
| `_id` | `ObjectId` | Otomatis | Kunci utama unik dokumen di MongoDB. |
| `ticketCode` | `String` | Unik, regex `/^(SMK\|SR)-\d{8}-\d{4}$/` | Kode tiket resmi laporan. |
| `deviceUid` | `String` | Wajib, maks. 128 karakter | ID perangkat pelapor. |
| `placeName` | `String` | Wajib, maks. 200 karakter | Nama lokasi atau patokan. |
| `district` | `String` | Maks. 120, default `'Pusat Kota'` | Kecamatan/wilayah. |
| `address` | `String` | Maks. 300, default `placeName` | Alamat lengkap lokasi. |
| `latitude` | `Number` | Wajib, `-90` s.d. `90` | Koordinat lintang GPS. |
| `longitude` | `Number` | Wajib, `-180` s.d. `180` | Koordinat bujur GPS. |
| `spaceCategory` | `String` | Wajib, maks. 40, enum kategori | Jenis ruang publik. |
| `barrierType` | `String` | Wajib, maks. 200 karakter | Jenis hambatan / judul laporan. |
| `severity` | `String` | Wajib, maks. 32, enum keparahan | Tingkat keparahan hambatan. |
| `affectedGroups` | `Array<String>` | Maks. 8 item (tiap item maks. 60 karakter) | Daftar kelompok terdampak. |
| `description` | `String` | Maks. 1500 karakter | Catatan detail tambahan. |
| `photoBeforeUrl` | `String \| null` | Data URL JPEG/PNG Base64 atau `https://`, maks. `4.000.000` karakter | Foto kondisi awal. |
| `photoAfterUrl` | `String \| null` | Default `null`, diisi admin saat `PATCH` | Foto sesudah perbaikan. |
| `status` | `String` | Default `'pending'`, enum status | Status verifikasi/pengerjaan. |
| `adminNote` | `String` | Maks. 1000, default `''` | Catatan petugas pengelola. |
| `assignedTeam` | `String` | Maks. 100, default `''` | Tim lapangan yang bertugas. |
| `createdAt` | `String` | Format ISO-8601 UTC | Waktu dokumen dibuat. |
| `updatedAt` | `String` | Format ISO-8601 UTC | Waktu dokumen diperbarui. |

#### Contoh Struktur Dokumen JSON (`reports`)
```json
{
  "_id": "ObjectId(...)",
  "ticketCode": "SMK-20261229-4821",
  "deviceUid": "550e8400-e29b-41d4-a716-446655440000",
  "placeName": "Halte Bus Cikini",
  "district": "Menteng",
  "address": "Jl. Pegangsaan Timur, Menteng, Jakarta Pusat",
  "latitude": -6.1985,
  "longitude": 106.8413,
  "spaceCategory": "transit",
  "barrierType": "Halte tanpa ramp kursi roda",
  "severity": "severe",
  "affectedGroups": ["Pengguna kursi roda", "Lansia"],
  "description": "Akses naik ke peron terlalu tinggi tanpa bidang miring.",
  "photoBeforeUrl": "data:image/jpeg;base64,...",
  "photoAfterUrl": null,
  "status": "pending",
  "adminNote": "",
  "assignedTeam": "",
  "createdAt": "2026-12-29T08:30:00.000Z",
  "updatedAt": "2026-12-29T08:30:00.000Z"
}
```

### D. Pemetaan Field Room SQLite ↔ MongoDB Atlas
| Room (`ReportEntity`) | MongoDB (`reports`) | Transformasi Saat Sinkronisasi |
| :--- | :--- | :--- |
| `id` | `_id` | Menggunakan string `ObjectId` dari server setelah tersinkronisasi. |
| `affectedGroupsCsv` | `affectedGroups` | String dipisah `\|` (`"A\|B"`) dikonversi ke array JSON (`["A", "B"]`). |
| `photoBeforePath` / `photoAfterPath` | `photoBeforeUrl` / `photoAfterUrl` | File JPEG lokal dikonversi menjadi Base64 Data URL saat diunggah. |
| `createdAtMillis` / `updatedAtMillis` | `createdAt` / `updatedAt` | Epoch milidetik (`Long`) dikonversi ke string tanggal ISO-8601 UTC. |
| `isOwnedByThisDevice`, `isSynced` | *(tidak dikirim)* | Atribut khusus internal di perangkat Android. |

---

## 6. Class Diagram (Mermaid)

Diagram kelas berikut menggambarkan relasi antar komponen utama aplikasi Android **Suara Masyarakat Kecil** beserta kontrak endpoint **REST API Backend** menggunakan pola **MVVM + Repository Pattern**.

```mermaid
classDiagram
    direction TB

    %% ===== ENTRY POINT & VIEWMODEL =====
    class SuaraApplication {
        +AppDatabase database
        +UserPreferencesRepository preferencesRepository
        +ReportRepository reportRepository
        +onCreate() Unit
    }

    class MainActivity {
        +onCreate(savedInstanceState) Unit
    }

    class MainViewModel {
        -ReportRepository repository
        -UserPreferencesRepository prefs
        -String adminBearerToken
        +StateFlow isOnline
        +StateFlow isFirstLaunch
        +StateFlow apiBaseUrl
        +StateFlow allReports
        +StateFlow myDeviceReports
        +StateFlow stats
        +StateFlow isSatelliteMap
        +StateFlow berandaSeverityFilter
        +StateFlow berandaCategoryFilter
        +StateFlow isSyncing
        +StateFlow isServerConnected
        +StateFlow isAdminAuthenticated
        +StateFlow statusBannerMessage
        +completeOnboarding() Unit
        +toggleNetworkSimulation() Unit
        +toggleMapLayer() Unit
        +setBerandaSeverityFilter(filter) Unit
        +toggleBerandaCategoryFilter(categoryKey) Unit
        +syncReports() Unit
        +saveAndTestServerUrl(rawUrl) Pair
        +loginAdmin(username, password) String
        +logoutAdmin() Unit
        +submitReport(...) ReportEntity
        +updateAdminReport(...) Unit
    }

    class ReportStats {
        +Int total
        +Int pending
        +Int inProgress
        +Int resolved
    }

    %% ===== REPOSITORY LAYER =====
    class ReportRepository {
        -ReportDao reportDao
        -UserPreferencesRepository prefs
        +Flow allReports
        +Flow myDeviceReports
        +observeReport(reportId) Flow
        +ensureSeeded() Unit
        +checkServerHealth(baseUrl) Boolean
        +syncWithServer(baseUrl) SyncOutcome
        +createReport(...) ReportEntity
        +loginAdminOnServer(baseUrl, username, password) Result~String~
        +updateAdminStatus(...) Unit
        -reconcileSeededCoordinates() Unit
        -parseIsoTimestamp(iso) Long
    }

    class SyncOutcome {
        +Boolean connected
        +String message
    }

    %% ===== LOCAL DATA LAYER (ROOM & DATASTORE) =====
    class AppDatabase {
        <<abstract>>
        -AppDatabase INSTANCE
        +reportDao() ReportDao
        +getInstance(context) AppDatabase
    }

    class ReportDao {
        <<interface>>
        +observeAllReports() Flow
        +observeMyDeviceReports() Flow
        +observeReportById(reportId) Flow
        +getReportById(reportId) ReportEntity
        +countReports() Int
        +insertAll(reports) Unit
        +insert(report) Unit
        +getUnsyncedReports() List~ReportEntity~
        +deleteById(reportId) Unit
        +updateAdminProgress(...) Unit
        +updateCoordinates(reportId, lat, lon, address) Unit
    }

    class ReportEntity {
        +String id
        +String ticketCode
        +String deviceUid
        +Boolean isOwnedByThisDevice
        +String placeName
        +String district
        +String address
        +Double latitude
        +Double longitude
        +String spaceCategory
        +String barrierType
        +String severity
        +String affectedGroupsCsv
        +String description
        +String photoBeforePath
        +String photoAfterPath
        +String status
        +String adminNote
        +String assignedTeam
        +Long createdAtMillis
        +Long updatedAtMillis
        +Boolean isSynced
        +SpaceCategory categoryEnum
        +SeverityLevel severityEnum
        +ReportStatus statusEnum
        +List~String~ affectedGroups
    }

    class UserPreferencesRepository {
        -Context context
        +Flow isFirstLaunch
        +Flow isSimulatedOffline
        +Flow apiBaseUrl
        +completeOnboarding() Unit
        +setSimulatedOffline(offline) Unit
        +setApiBaseUrl(url) Unit
        +getOrCreateDeviceUid() String
    }

    %% ===== DOMAIN MODELS (ENUMS) =====
    class SpaceCategory {
        <<enumeration>>
        PUBLIC_SPACE
        PUBLIC_SERVICE
        TRANSIT
        RESIDENTIAL
        +String key
        +String shortLabel
        +String fullLabel
        +List~String~ barriers
        +fromKey(key) SpaceCategory
    }

    class SeverityLevel {
        <<enumeration>>
        MILD
        MODERATE
        SEVERE
        CRITICAL
        +String key
        +String label
        +String chipLabel
        +Int rank
        +fromKey(key) SeverityLevel
    }

    class ReportStatus {
        <<enumeration>>
        PENDING
        VERIFIED
        IN_PROGRESS
        RESOLVED
        REJECTED
        +String key
        +String label
        +Int step
        +fromKey(key) ReportStatus
    }

    class AffectedGroups {
        <<object>>
        +List~String~ all
    }

    %% ===== REMOTE API LAYER (RETROFIT) =====
    class RetrofitClient {
        <<object>>
        -String cachedBaseUrl
        -ApiService cachedService
        +normalizeAndValidateBaseUrl(rawUrl) String
        +getService(rawBaseUrl) ApiService
    }

    class ApiService {
        <<interface>>
        +checkHealth() HealthResponse
        +getReports() List~ReportDto~
        +createReport(request) ReportDto
        +adminLogin(request) AdminLoginResponse
        +updateReport(bearerToken, reportId, request) ReportDto
    }

    class HealthResponse {
        +Boolean ok
        +String database
        +String timestamp
    }

    class ReportDto {
        +String id
        +String ticketCode
        +String deviceUid
        +String placeName
        +String district
        +String address
        +Double latitude
        +Double longitude
        +String spaceCategory
        +String barrierType
        +String severity
        +List~String~ affectedGroups
        +String description
        +String photoBeforeUrl
        +String photoAfterUrl
        +String status
        +String adminNote
        +String assignedTeam
        +String createdAt
        +String updatedAt
    }

    class CreateReportRequest {
        +String ticketCode
        +String deviceUid
        +String placeName
        +String district
        +String address
        +Double latitude
        +Double longitude
        +String spaceCategory
        +String barrierType
        +String severity
        +List~String~ affectedGroups
        +String description
        +String photoBeforeUrl
    }

    class UpdateReportRequest {
        +String status
        +String adminNote
        +String assignedTeam
        +String photoAfterUrl
    }

    class AdminLoginRequest {
        +String username
        +String password
    }

    class AdminLoginResponse {
        +String token
        +Int expiresInHours
    }

    %% ===== UTILITIES =====
    class LocationHelper {
        <<object>>
        +hasLocationPermission(context) Boolean
        +isLocationServiceEnabled(context) Boolean
        +isValidCoordinate(lat, lon) Boolean
        +isLikelyIndonesia(lat, lon) Boolean
        +openLocationSettings(context) Unit
        +getCurrentLocationDetailed(context) LocationFetchResult
        +reverseGeocode(context, lat, lon) LocationResultData
    }

    class LocationFetchResult {
        <<sealed>>
        Success
        PermissionMissing
        LocationDisabled
        Unavailable
    }

    class LocationResultData {
        +Double latitude
        +Double longitude
        +String placeName
        +String district
        +String address
        +Boolean isFallback
    }

    class ImageUtils {
        <<object>>
        +createTempCameraUri(context) Uri
        +compressAndSaveToAppStorage(context, sourceUri) String
        +fileToBase64DataUrl(path) String
        +decodeDataUrlBytes(dataUrl) ByteArray
    }

    class TimeFormatter {
        <<object>>
        +relativeTime(timestampMillis) String
        +formatDateTime(timestampMillis) String
        +formatCoordinates(lat, lon) String
    }

    %% ===== RELASI =====
    SuaraApplication *-- AppDatabase : inisialisasi
    SuaraApplication *-- UserPreferencesRepository : inisialisasi
    SuaraApplication *-- ReportRepository : inisialisasi
    MainActivity --> MainViewModel : mengobservasi state
    MainViewModel --> SuaraApplication : akses dependensi
    MainViewModel --> ReportRepository : panggil logika data
    MainViewModel --> UserPreferencesRepository : baca preferensi
    MainViewModel --> ReportStats : menghasilkan statistik
    MainViewModel ..> RetrofitClient : validasi URL server

    ReportRepository --> ReportDao : baca/tulis cache
    ReportRepository --> UserPreferencesRepository : ambil deviceUid & URL
    ReportRepository ..> RetrofitClient : ambil klien API
    ReportRepository ..> SyncOutcome : mengembalikan hasil
    ReportRepository ..> ImageUtils : konversi foto Base64
    ReportRepository ..> ReportDto : pemetaan ke entitas

    AppDatabase *-- ReportDao : menyediakan
    ReportDao ..> ReportEntity : CRUD
    ReportEntity --> SpaceCategory : categoryEnum
    ReportEntity --> SeverityLevel : severityEnum
    ReportEntity --> ReportStatus : statusEnum
    MainViewModel ..> AffectedGroups : opsi kelompok

    RetrofitClient --> ApiService : membuat
    ApiService ..> HealthResponse : response
    ApiService ..> ReportDto : response
    ApiService ..> CreateReportRequest : request
    ApiService ..> UpdateReportRequest : request
    ApiService ..> AdminLoginRequest : request
    ApiService ..> AdminLoginResponse : response

    LocationHelper ..> LocationFetchResult : mengembalikan
    LocationHelper ..> LocationResultData : mengembalikan
    MainActivity ..> LocationHelper : deteksi GPS & geocoding
    MainActivity ..> ImageUtils : kamera & kompresi foto
    MainActivity ..> TimeFormatter : format waktu & koordinat
```

> **Keterangan Relasi:**
> - `*--` (**Komposisi**): kepemilikan siklus hidup langsung (mis. `SuaraApplication` menginisialisasi `AppDatabase`, `ReportRepository`, dan `UserPreferencesRepository`).
> - `-->` (**Asosiasi**): referensi atau ketergantungan utama antar lapisan (mis. `MainViewModel` ke `ReportRepository`).
> - `..>` (**Dependensi**): penggunaan sementara sebagai parameter, *return type*, atau utilitas (mis. `ReportRepository` memanggil `RetrofitClient` dan `ImageUtils`).

---

## 7. Keamanan & Privasi Data

1. **Pemisahan Kredensial:** URI koneksi **MongoDB Atlas** dan kata sandi admin **tidak disimpan** di dalam source code maupun APK Android; keduanya disimpan sebagai *environment variable* di Railway.
2. **Autentikasi Pengelola:** Perubahan status laporan (`PATCH /api/reports/:id`) di server wajib menggunakan **Bearer token** yang dihasilkan dari `POST /api/admin/login`.
3. **Prinsip *Least-Privilege Permissions*:** Aplikasi hanya meminta izin **Lokasi** (saat pengguna menekan Deteksi GPS), **Kamera** (saat mengambil foto langsung), dan **Internet**. Untuk memilih foto galeri digunakan **Android Photo Picker** bawaan sistem tanpa meminta izin baca penyimpanan luas.
4. **Enkripsi Jalur Data:** Komunikasi bawaan Android ke backend menggunakan protokol **HTTPS**.

---

## 8. Alur Poin Presentasi yang Disarankan

1. **Latar Belakang & Masalah** — Pentingnya saluran pelaporan hambatan aksesibilitas publik yang mudah diakses warga.
2. **Demo Fitur Utama** — Onboarding → Peta sebaran Beranda (filter keparahan, kategori, toggle Satelit) → Buat Laporan (GPS + pin peta + foto) → Lacak tiket → Panel Admin (verifikasi & penyelesaian).
3. **Arsitektur Teknis, Database & Class Diagram** — Jelaskan pola **MVVM + Offline-First**, skema penyimpanan ganda (Room SQLite, DataStore, MongoDB Atlas), serta relasi antar kelas lewat **Class Diagram Mermaid**.
4. **Keunggulan Teknis** — Peta gratis tanpa API key berbayar, pencarian alamat ganda (Geocoder + Nominatim), kompresi gambar otomatis, serta keamanan kredensial terpusat di backend.
5. **Penutup & Pengembangan Lanjutan** — Integrasi notifikasi *push* untuk perubahan status tiket, kompresi/penyimpanan foto berbasis cloud object storage (S3/Cloudinary), dan pengujian pengguna di lapangan.
