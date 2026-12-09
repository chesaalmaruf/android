# PRODUCT REQUIREMENTS DOCUMENT (PRD)

**Nama Aplikasi:** Suara Masyarakat Kecil (Platform Pelaporan & Pemetaan Aksesibilitas Ruang Publik)  
**Konteks Pengembangan:** Tugas Mata Kuliah Mobile Programming (Proyek Independen / Non-Instansi Pemerintah)  
**Platform & Stack:** Android Native (Java, XML Layout, Android Studio — *New Empty Activity*)  
**Backend & Database:** REST API (`/api/reports`, `/api/health`) terhubung ke **MongoDB Atlas**  
**Sistem Desain UI:** *Crisp Civic Emerald* (Palet `#00543D` / `#0D6E52` & Aksen `#D97707`)

---

## 1. Ringkasan Eksekutif & Tujuan Produk

**Suara Masyarakat Kecil** adalah aplikasi seluler berbasis lokasi (*geospatial*) yang menjembatani masyarakat luas—termasuk kelompok rentan seperti penyandang disabilitas, lansia, anak-anak, dan pejalan kaki—dalam melaporkan kerusakan fasilitas umum serta hambatan aksesibilitas ruang publik di sekitar mereka secara cepat, transparan, dan terstruktur.

Aplikasi ini dirancang khusus sebagai **proyek mandiri tugas Mobile Programming** (tanpa mengatasnamakan instansi atau dinas pemerintahan tertentu) dengan menitikberatkan pada pemanfaatan fitur perangkat keras smartphone Android (GPS, Kamera/Galeri, Penyimpanan Lokal `SharedPreferences`, dan Peta Interaktif OpenStreetMap) yang tersinkronisasi secara *real-time* dengan database cloud **MongoDB Atlas** melalui arsitektur REST API.

### Tujuan Utama (Objectives)
1. **Pelaporan Tanpa Hambatan (*Zero-Friction Reporting*):** Memungkinkan warga mengirim laporan langsung tanpa wajib membuat akun/login terlebih dahulu.
2. **Pemetaan Geospasial Akurat:** Memanfaatkan sensor GPS perangkat (`FusedLocationProviderClient`), pencarian alamat (*Geocoding*), dan pemilihan titik koordinat di peta interaktif (`osmdroid`).
3. **Klasifikasi Adaptif & Terstruktur:** Menyediakan formulir pelaporan dengan daftar 24 jenis hambatan dinamis sesuai kategori ruang dan bukti foto lapangan terkompresi.
4. **Privasi Riwayat Perangkat:** Mengisolasi riwayat laporan pribadi pada setiap perangkat Android menggunakan `SharedPreferences` yang disinkronkan statusnya dengan database MongoDB.
5. **Pengelolaan Laporan Sederhana (Tanpa SAW):** Menyediakan panel moderator/pengelola berbasis filter status, tingkat keparahan, dan urutan waktu terbaru tanpa menggunakan perhitungan pembobotan multikriteria (SAW).

---

## 2. Spesifikasi Teknis, Arsitektur & Database MongoDB

| Komponen | Spesifikasi Teknis |
| :--- | :--- |
| **IDE & Template** | Android Studio — **New Empty Activity** (Views / XML Layout, *bukan* Jetpack Compose) |
| **Bahasa Pemrograman** | **Java** (JDK 17, Android SDK Min API 24 / Target API 34) |
| **Networking Client** | **Retrofit 2** + **Gson Converter** + **OkHttp Logging Interceptor** |
| **Peta & Layanan Lokasi** | **osmdroid** (OpenStreetMap Native Android) + **Google Play Services Location** |
| **Manajemen Gambar** | **Glide** + `ActivityResultLauncher` (Kamera & Galeri) + Kompresi `Bitmap` JPEG |
| **Penyimpanan Lokal** | `SharedPreferences` (menyimpan *Device UID*, daftar tiket pribadi, dan *cache* offline) |
| **Backend & Database** | REST API (`/api/health`, `/api/reports`, `/api/reports/{id}`) + **MongoDB Atlas** |

### Arsitektur Aliran Data (Android $\leftrightarrow$ REST API $\leftrightarrow$ MongoDB)

```text
+-------------------------------------------------------------------+
|               APLIKASI ANDROID: SUARA MASYARAKAT KECIL            |
|  (Java + XML Empty Activity + osmdroid Map + SharedPreferences)   |
+-------------------------------------------------------------------+
        |                                                   ^
        | HTTP POST / PATCH (JSON Payload + Foto)           | HTTP GET (JSON Array)
        v                                                   |
+-------------------------------------------------------------------+
|                   BACKEND SERVER / REST API                       |
|      Endpoint: /api/health, /api/reports, /api/reports/:id        |
+-------------------------------------------------------------------+
        |                                                   ^
        | MongoDB Node.js / Serverless Driver               | Query & Filter
        v                                                   |
+-------------------------------------------------------------------+
|                 CLOUD DATABASE: MONGODB ATLAS                     |
|     Database: suara_masyarakat_kecil | Collection: reports        |
+-------------------------------------------------------------------+
```

### Struktur Koleksi Database MongoDB (`reports`)
Setiap laporan yang dikirim dari aplikasi Android disimpan sebagai dokumen JSON/BSON di dalam koleksi `reports` pada MongoDB Atlas (dengan mengabaikan/tidak menggunakan field skor algoritma SAW):

```json
{
  "_id": "ObjectId('6756a8f1c9b2e4001f8a1234')",
  "ticketCode": "SMK-20261209-4821",
  "deviceUid": "550e8400-e29b-41d4-a716-446655440000",
  "placeName": "Halte Depan Stasiun",
  "district": "Kecamatan Pejagoan",
  "address": "Jl. Pahlawan No. 12, Pejagoan, Jawa Tengah",
  "latitude": -7.674512,
  "longitude": 109.651234,
  "spaceCategory": "transit",
  "barrierType": "Halte / peron terlalu tinggi tanpa ramp naik-turun kursi roda",
  "severity": "severe",
  "affectedGroups": ["Penyandang Disabilitas", "Lansia"],
  "description": "Ramp akses kursi roda rusak parah dan licin saat hujan.",
  "photoBeforeUrl": "data:image/jpeg;base64,/9j/4AAQSkZJRg...",
  "photoAfterUrl": null,
  "status": "pending",
  "adminNote": "",
  "createdAt": "2026-12-09T08:15:30.000Z",
  "updatedAt": "2026-12-09T08:15:30.000Z"
}
```

---

## 3. Sistem Desain & Identitas Visual (*Crisp Civic Emerald*)

Seluruh antarmuka XML pada Android mengacu pada rancangan visual final:
* **Warna Utama (*Primary*):** `#00543D` (Civic Emerald Gelap) & `#0D6E52` (Civic Emerald Terang) untuk bilah aplikasi (*TopAppBar*), tombol aksi utama, dan status aktif.
* **Warna Aksen (*Secondary / Accent*):** `#D97707` (Warm Amber) untuk tombol sorotan dan indikator perhatian.
* **Latar Belakang (*Surface*):** `#F7FAF9` (Latar belakang layar) & `#FFFFFF` (Kartu konten dengan sudut membulat `12dp–16dp` dan garis tepi halus `#DCE5E2`).
* **Token Warna Tingkat Keparahan & Status:**
  * **Sangat Berat / Kritis (`critical`):** Latar `#FEE2E2`, Teks/Pin `#DC2626` (Merah).
  * **Berat (`severe`):** Latar `#FFEDD5`, Teks/Pin `#EA580C` (Oranye).
  * **Sedang (`moderate`):** Latar `#FEF3C7`, Teks/Pin `#D97706` (Kuning Amber).
  * **Ringan (`mild`) / Selesai (`resolved`):** Latar `#DCFCE7`, Teks/Pin `#16A34A` (Hijau).
* **Tipografi:** *Work Sans* (Judul), *Manrope* (Teks isi & formulir), dan *Reddit Mono* (Kode tiket & koordinat GPS).

---

## 4. Rincian Fitur & Alur 5 Layar Utama (Android Activities)

Berdasarkan rancangan antarmuka final, aplikasi terdiri dari 5 alur layar utama yang dibangun menggunakan template **Empty Activity**:

### 1. Layar Informasi Awal & Edukasi (`OnboardingActivity` / `activity_onboarding.xml`)
* **Tujuan:** Memberikan pengenalan singkat mengenai fungsi aplikasi **Suara Masyarakat Kecil** saat pertama kali dibuka, edukasi cara melapor dalam 3 langkah mudah, serta prinsip pelaporan tanpa login.
* **Komponen Utama:** Ilustrasi/ikon aplikasi, kartu panduan singkat (Foto Lokasi $\rightarrow$ Isi Detail $\rightarrow$ Pantau Progres), indikator koneksi server `/api/health`, dan tombol **"Mulai Melapor Sekarang"** yang mengarahkan ke `MainActivity` (dan menyimpan flag `is_first_launch = false` di `SharedPreferences`).

### 2. Beranda & Peta Sebaran Publik (`MainActivity` / `activity_main.xml`)
* **Tujuan:** Menjadi pusat navigasi utama bagi warga untuk melihat kondisi aksesibilitas fasilitas umum di sekitar mereka.
* **Komponen Utama:**
  * **Header Aplikasi:** Menampilkan judul **Suara Masyarakat Kecil**, indikator status koneksi database MongoDB, dan tombol akses cepat menuju **Mode Pengelola** (ikon gembok/admin di pojok kanan atas).
  * **Kartu Ringkasan Statistik:** Menampilkan jumlah *Total Laporan*, *Dalam Penanganan*, dan *Selesai Diperbaiki* yang dihitung langsung dari data `GET /api/reports`.
  * **Peta Sebaran Interaktif (`org.osmdroid.views.MapView`):** Menampilkan titik pin seluruh laporan warga dengan warna marker sesuai tingkat keparahan, dilengkapi tombol pengalih layer peta (Standar / Satelit) dan tombol pusatkan ke lokasi GPS pengguna.
  * **Filter Kategori Ruang (`HorizontalScrollView` + `ChipGroup`):** Menyaring pin peta dan daftar laporan berdasarkan kategori (*Semua*, *Ruang Publik*, *Fasilitas Umum*, *Transportasi*, *Permukiman*).
  * **Daftar Laporan Terbaru (`RecyclerView`):** Menampilkan pratinjau laporan warga lain. Mengetuk item akan membuka `ReportDetailActivity` dalam mode baca saja (*Read-Only*).
  * **Navigasi Bawah (`BottomNavigationView`):** Berpindah cepat antara **Beranda**, **Buat Laporan**, dan **Lacak Laporan**.

### 3. Formulir Buat Laporan Baru (`CreateReportActivity` / `activity_create_report.xml`)
* **Tujuan:** Memfasilitasi pengiriman laporan kerusakan fasilitas secara terstruktur dalam 4 bagian yang mudah diisi di perangkat mobile:
  * **Langkah 1 — Titik Lokasi & Alamat:**
    * Tombol **"Gunakan GPS Saat Ini"** untuk mengambil koordinat lintang/bujur akurat.
    * Kolom pencarian nama tempat/patokan dan tombol **"Pilih di Peta Layar Penuh"** (`MapPickerActivity`) yang dilengkapi pin tengah layar dan *Reverse Geocoding* otomatis.
  * **Langkah 2 — Kategori Ruang & Jenis Hambatan (Adaptif):**
    * `Spinner` **Kategori Ruang** (4 pilihan utama).
    * `Spinner` **Jenis Hambatan** yang otomatis memuat 6 opsi spesifik sesuai kategori ruang yang dipilih (total 24 jenis hambatan + opsi **"Pengaduan Lain"** yang memunculkan `EditText` input manual).
  * **Langkah 3 — Tingkat Keparahan & Kelompok Terdampak:**
    * `RadioGroup` pilihan tunggal: *Ringan*, *Sedang*, *Berat*, atau *Sangat Berat / Membahayakan*.
    * `CheckBox` multi-pilihan dampak warga: *Penyandang Disabilitas*, *Lansia*, *Anak-anak*, dan *Masyarakat Umum*.
  * **Langkah 4 — Bukti Foto & Catatan Tambahan:**
    * Tombol ambil foto langsung dari **Kamera** atau pilih dari **Galeri**, pratinjau gambar, kompresi otomatis JPEG sebelum diunggah, kolom deskripsi singkat, dan tombol **"Kirim Laporan Sekarang"** (`POST /api/reports`).
    * Setelah berhasil tersimpan di MongoDB, sistem menampilkan dialog **Kode Tiket** (contoh: `SMK-20261209-4821`) dan otomatis menyimpan kode tersebut ke riwayat perangkat lokal.

### 4. Lacak Laporan Pribadi (`MyReportsActivity` / `activity_my_reports.xml`)
* **Tujuan:** Memantau perkembangan penanganan laporan yang dikirim khusus dari perangkat smartphone pengguna tersebut.
* **Mekanisme Privasi Perangkat:**
  * Membaca daftar `ticketCode` milik perangkat dari `SharedPreferences` (`PREF_MY_TICKETS`), lalu mencocokkannya dengan data terbaru dari MongoDB (`GET /api/reports`). Laporan dari perangkat lain tidak akan muncul di daftar ini.
* **Komponen Utama:**
  * `SwipeRefreshLayout` untuk menyegarkan status terbaru dari server.
  * Kartu tiket yang menampilkan kode tiket, lokasi, tingkat keparahan, lencana status terkini (*Menunggu Verifikasi*, *Terverifikasi*, *Dalam Pengerjaan*, *Selesai*), serta akses ke halaman detail lini masa (`ReportDetailActivity`) yang menampilkan perbandingan foto **Sebelum** dan **Sesudah** perbaikan.

### 5. Panel Pengelola / Penerima Laporan (`AdminDashboardActivity` / `activity_admin_dashboard.xml`)
* **Tujuan:** Mensimulasikan alur kerja moderator/pengelola dalam memverifikasi laporan masuk dan memperbarui progres penanganan lapangan **tanpa menggunakan algoritma SAW**.
* **Autentikasi Akses:** Dialog login sederhana menggunakan kredensial demo (contoh: `admin` / `admin123`) saat menekan ikon Mode Pengelola di Beranda.
* **Fitur Utama:**
  * **Filter & Pengurutan Standar (Non-SAW):**
    * Filter tab status: *Semua*, *Menunggu*, *Diproses*, *Selesai*.
    * Pengurutan daftar: **Keparahan Tertinggi** (*Sangat Berat* $\rightarrow$ *Berat* $\rightarrow$ *Sedang* $\rightarrow$ *Ringan*) atau **Laporan Terbaru**.
  * **Aksi Tindak Lanjut (`PATCH /api/reports/{id}`):**
    * Membuka modal/bottom-sheet pembaruan tiket untuk mengubah status laporan, mengisi catatan tindak lanjut lapangan, dan mengunggah foto bukti setelah fasilitas selesai diperbaiki.

---

## 5. Daftar Dinamis 24 Jenis Hambatan Berdasarkan Kategori Ruang

Setiap pilihan pada **Kategori Ruang** akan memuat 6 opsi jenis hambatan yang relevan padaformulir pelaporan:

1. **Ruang Publik & Terbuka (`public_space`)**
   * Trotoar rusak, berlubang, atau amblas
   * *Guiding block* (jalur pemandu tunanetra) terputus atau mengelupas
   * Ramp trotoar tidak tersedia atau terlalu curam
   * Lubang drainase / penutup selokan terbuka di jalur pejalan kaki
   * Jalur pejalan kaki terhalang tiang, bollard sempit, atau parkir liar
   * Akses taman / lapangan berundak tanpa jalur kursi roda
2. **Fasilitas Umum & Pelayanan Dasar (`public_service`)**
   * Pintu masuk gedung tanpa ramp kursi roda / hanya tangga tinggi
   * Toilet khusus disabilitas tidak tersedia, terkunci, atau rusak
   * Loket pelayanan / koridor gedung terlalu sempit bagi kursi roda
   * Tangga / selasar gedung tanpa pegangan rambat (*handrail*) pengaman
   * Lantai selasar licin, berundak tajam, atau tanpa penanda tunanetra
   * Area parkir khusus disabilitas tidak ada atau terhalang kendaraan lain
3. **Transportasi & Konektivitas (`transit`)**
   * Halte / peron terlalu tinggi tanpa ramp naik-turun kursi roda
   * Penyeberangan jalan (*zebra cross*) tanpa ramp trotoar atau sinyal suara
   * Jembatan penyeberangan / akses stasiun terlalu curam bagi difabel & lansia
   * Jalur pemandu (*guiding block*) menuju halte / stasiun / terminal terputus
   * Titik turun-naik penumpang terhalang parkir liar atau hambatan fisik
   * Minim penerangan & rambu informasi rute tidak ramah *low-vision*
4. **Kawasan Permukiman (`residential`)**
   * Jalan lingkungan / gang permukiman berlubang parah atau amblas
   * Saluran air / gorong-gorong permukiman terbuka tanpa penutup aman
   * Tanjakan jalan gang terlalu curam atau licin tanpa pengaman tepi
   * Akses kursi roda & lansia di gang terhalang portal sempit / material
   * Permukaan paving / beton jalan warga pecah & bergelombang
   * Jalur warga minim penerangan & tanpa pembatas pada tepi rawan jatuh

*(Setiap kategori juga memiliki opsi ke-7 berupa **"Pengaduan Lain"** yang menampilkan kolom input teks bebas).*

---

## 6. Spesifikasi Endpoint REST API & Model Data Java

### Daftar Endpoint Backend
| Method | Endpoint | Fungsi pada Aplikasi Android |
| :--- | :--- | :--- |
| `GET` | `/api/health` | Memeriksa status koneksi REST API & database MongoDB Atlas saat aplikasi dibuka. |
| `GET` | `/api/reports` | Mengambil seluruh dokumen laporan dari MongoDB untuk peta Beranda, Lacak Laporan, dan Panel Pengelola. |
| `POST` | `/api/reports` | Menyimpan dokumen laporan baru beserta foto terkompresi ke koleksi `reports` MongoDB. |
| `PATCH` | `/api/reports/{id}` | Memperbarui `status`, `adminNote`, dan `photoAfterUrl` pada dokumen laporan di MongoDB. |

### Struktur Kelas Model Java (`ReportModel.java`)
```java
package com.example.suaramasyarakatkecil.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class ReportModel {
    @SerializedName("_id")
    private String id;
    private String ticketCode;
    private String deviceUid;
    private String placeName;
    private String district;
    private String address;
    private double latitude;
    private double longitude;
    private String spaceCategory;
    private String barrierType;
    private String severity;
    private List<String> affectedGroups;
    private String description;
    private String photoBeforeUrl;
    private String photoAfterUrl;
    private String status;
    private String adminNote;
    private String createdAt;

    // Getter dan Setter lengkap...
}
```

---

## 7. Kebutuhan Non-Fungsional & Perizinan Android (`AndroidManifest.xml`)

1. **Perizinan Perangkat (*Permissions*):**
   * `android.permission.INTERNET` & `ACCESS_NETWORK_STATE` — Koneksi REST API MongoDB dan mengunduh *tile* peta OpenStreetMap.
   * `android.permission.ACCESS_FINE_LOCATION` & `ACCESS_COARSE_LOCATION` — Pelacakan koordinat GPS saat membuat laporan.
   * `android.permission.CAMERA` & `READ_MEDIA_IMAGES` (serta `READ_EXTERNAL_STORAGE` untuk API $\le$ 32) — Mengambil foto bukti kerusakan.
2. **Optimasi Ukuran Gambar:**
   * Sebelum diubah menjadi string Base64 atau dikirim melalui `POST /api/reports`, foto kamera wajib di-*resize* ke lebar maksimal `1024px` dan dikompresi dengan format JPEG kualitas `75%` agar hemat kuota, cepat diunggah, dan aman dari batas ukuran dokumen BSON MongoDB (16 MB).
3. **Dukungan Cache Offline:**
   * Respons JSON terakhir dari `GET /api/reports` disimpan ke `SharedPreferences` sehingga pengguna tetap dapat melihat daftar laporan dan riwayat tiket terakhir meskipun koneksi internet terputus sementara.

---

## 8. Rencana Tahapan Implementasi (Milestones Proyek)

1. **Tahap 1 — Setup Proyek & Sistem Desain:** Membuat proyek Android Studio (**Empty Activity**, bahasa **Java**), menambahkan dependensi (`Retrofit`, `Gson`, `Glide`, `osmdroid`, `Play Services Location`), serta menerapkan palet warna *Crisp Civic Emerald* pada `colors.xml` dan `themes.xml`.
2. **Tahap 2 — Koneksi REST API & Penyimpanan Lokal:** Membangun `ReportModel`, `ApiService`, `RetrofitClient` yang terhubung ke backend MongoDB, serta `DeviceStorageHelper` (`SharedPreferences`) untuk isolasi tiket per perangkat.
3. **Tahap 3 — Implementasi Layar Warga:** Membangun `OnboardingActivity`, `MainActivity` (Peta sebaran + filter kategori), `CreateReportActivity` (formulir adaptif 24 hambatan + GPS + Kamera), `MapPickerActivity`, dan `MyReportsActivity`.
4. **Tahap 4 — Implementasi Panel Pengelola & Detail Laporan:** Membangun `ReportDetailActivity` (lini masa & foto sebelum-sesudah) serta `AdminDashboardActivity` (filter status, pengurutan tingkat keparahan/waktu, dan pembaruan status ke MongoDB).
5. **Tahap 5 — Pengujian End-to-End:** Pengujian pengiriman laporan dari perangkat/emulator Android, verifikasi penyimpanan dokumen di MongoDB Atlas, pembaruan status dari mode pengelola, serta sinkronisasi status pada menu Lacak Laporan.