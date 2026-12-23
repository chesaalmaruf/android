# Penjelasan Program Fitur Utama — **Suara Masyarakat Kecil**

Dokumen ini menjelaskan cara kerja program (beserta file, kelas, fungsi, dan alur data) untuk **3 fitur utama** aplikasi **Suara Masyarakat Kecil**:
1. **Membuat Laporan** (*Nama laporan/tempat, klasifikasi hambatan, keparahan, catatan, dan pengiriman ke Room/MongoDB*).
2. **Menentukan Lokasi & Upload Gambar** (*GPS, pemilih titik peta Leaflet.js, reverse geocoding, kamera/galeri, kompresi JPEG, dan konversi Base64*).
3. **Membuka & Mengelola Mode Admin** (*Tombol akses admin, login autentikasi Bearer token HMAC, navigasi ke dashboard pengelola, serta verifikasi & tindak lanjut laporan*).

> **Catatan keamanan:** Kredensial MongoDB Atlas dan kata sandi admin server **tidak** ditulis di dalam kode Android maupun dokumen ini; semuanya disimpan sebagai variabel lingkungan di server Railway.

---

## Fitur Utama 1: Membuat Laporan & Nama Laporan

### File Program yang Terlibat
| File | Peran dalam Fitur |
| :--- | :--- |
| `app/src/main/java/com/example/ui/screens/BuatLaporanScreen.kt` | Antarmuka formulir 4 bagian, state input, validasi sebelum kirim, dan dialog sukses tiket. |
| `app/src/main/java/com/example/data/model/ReportModels.kt` | Daftar master `SpaceCategory` (4 kategori × 6 hambatan = 24 opsi + `Pengaduan Lain`), `SeverityLevel`, `ReportStatus`, dan `AffectedGroups`. |
| `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt` | Jembatan `submitReport(...)` dari UI menuju `ReportRepository` sambil meneruskan status koneksi (`isOnline`). |
| `app/src/main/java/com/example/data/repository/ReportRepository.kt` | Membuat kode tiket (`SMK-YYYYMMDD-XXXX`), mengirim ke REST API (`POST /api/reports`), dan menyimpan ke database lokal Room (`ReportDao.insert`). |
| `app/src/main/java/com/example/data/local/ReportEntity.kt` & `ReportDao.kt` | Struktur tabel `reports` di SQLite Room untuk penyimpanan lokal (*offline-first*). |
| `app/src/main/java/com/example/data/remote/ApiService.kt` & `ReportDto.kt` | Definisi kontrak Retrofit `CreateReportRequest` dan `ReportDto`. |
| `backend/server.js` | Endpoint `POST /api/reports` untuk memvalidasi input dan menyimpan dokumen laporan ke **MongoDB Atlas**. |

### Penjelasan Nama Laporan, Tempat & Klasifikasi
Pada aplikasi ini, identitas laporan dibentuk dari gabungan beberapa field di `BuatLaporanScreen.kt`:
- **Nama Tempat / Patokan (`placeName`)** — input wajib yang menjelaskan lokasi spesifik (contoh: *"Trotoar depan Stasiun Sudirman"*). Dapat diisi otomatis oleh hasil *reverse geocoding* GPS/peta atau diedit manual oleh warga.
- **Kecamatan / Wilayah (`district`)** — nama kecamatan/area (jika kosong saat dikirim, otomatis diisi default `"Pusat Kota"`).
- **Kategori Ruang (`SpaceCategory`)** — dropdown 4 kategori utama:
  1. `PUBLIC_SPACE` — Ruang Publik & Terbuka
  2. `PUBLIC_SERVICE` — Fasilitas Umum & Pelayanan
  3. `TRANSIT` — Transportasi & Konektivitas
  4. `RESIDENTIAL` — Kawasan Permukiman
- **Jenis Hambatan / Judul Masalah (`barrierType`)** — bertindak sebagai **nama/judul utama laporan** di kartu Beranda, Lacak, dan Admin. Pilihan dropdown berubah dinamis mengikuti `SpaceCategory` yang dipilih (6 opsi per kategori) ditambah opsi `"Pengaduan Lain"` yang membuka input teks bebas (`customBarrierText`).
- **Tingkat Keparahan (`SeverityLevel`)** — `Ringan` (`mild`), `Sedang` (`moderate`), `Berat` (`severe`), atau `Sangat Berat` (`critical`).
- **Kelompok Terdampak (`AffectedGroups`)** — pilihan ganda *FilterChip*: `Penyandang Disabilitas`, `Lansia`, `Anak-anak`, `Masyarakat Umum`.
- **Catatan Tambahan (`notes` → `description`)** — deskripsi kondisi detail di lapangan.

### Alur Program Saat Menekan **"Kirim Laporan"**
```text
Pengguna isi form → tekan "Kirim Laporan"
  ↓
1. Validasi di BuatLaporanScreen.kt:
   - Jika placeName kosong → tampilkan snackbar peringatan.
   - Jika jenis hambatan (atau customBarrierText) kosong → tampilkan peringatan.
  ↓
2. MainViewModel.submitReport(...) memanggil ReportRepository.createReport(...)
  ↓
3. ReportRepository membuat objek ReportEntity:
   - id unik ("rep-xxxxxxxx")
   - ticketCode acak terformat ("SMK-YYYYMMDD-XXXX")
   - deviceUid dari DataStore (untuk fitur Lacak Laporan milik perangkat ini)
   - status awal = "pending" (Menunggu Verifikasi)
   - isSynced = false
  ↓
4. Jika perangkat online (allowRemote = true):
   - Konversi file foto lokal ke Base64 Data URL (ImageUtils.fileToBase64DataUrl).
   - Kirim HTTP POST ke https://android-production-ea6f06b4.up.railway.app/api/reports.
   - backend/server.js memvalidasi field & menyimpan ke koleksi MongoDB "reports".
   - Jika sukses → entity ditandai isSynced = true memakai ID & data resmi dari server.
   - Jika gagal / offline → tetap tersimpan dengan isSynced = false (akan dikirim ulang saat sinkronisasi).
  ↓
5. Simpan ke Room via reportDao.insert(entity)
  ↓
6. UI menampilkan dialog sukses berisi Kode Tiket + tombol "Lacak Laporan".
```

---

## Fitur Utama 2: Menentukan Lokasi & Upload Gambar

### A. Menentukan Lokasi (GPS, Peta Leaflet.js & Reverse Geocoding)

#### File Program yang Terlibat
| File | Peran dalam Fitur |
| :--- | :--- |
| `app/src/main/java/com/example/util/LocationHelper.kt` | Pengecekan izin & status GPS, pengambilan koordinat berlapis (*FusedLocation* + *LocationManager*), validasi koordinat, serta *reverse geocoding* ganda. |
| `app/src/main/java/com/example/ui/components/LeafletMapView.kt` | Komponen Compose berbasis **Leaflet.js 1.9.4** di dalam `WebView` dengan bridge `@JavascriptInterface`, pin SVG, titik biru + lingkaran akurasi, dan fallback layer tile. |
| `app/src/main/java/com/example/ui/screens/BuatLaporanScreen.kt` | Tombol **Deteksi GPS**, mini-map pratinjau, dialog **Pilih di Peta** layar penuh dengan titik bidik tengah, tombol Satelit & GPS, serta dialog aktifkan GPS. |
| `app/src/main/AndroidManifest.xml` | Deklarasi izin `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, dan `INTERNET`. |

#### Cara Kerja Deteksi Lokasi (`LocationHelper.getCurrentLocationDetailed`)
1. **Cek izin runtime (`hasLocationPermission`)** — jika belum diizinkan, launcher Compose `ActivityResultContracts.RequestMultiplePermissions()` meminta izin lokasi.
2. **Cek status layanan GPS (`isLocationServiceEnabled`)** — jika lokasi perangkat mati, mengembalikan `LocationFetchResult.LocationDisabled` dan UI menampilkan dialog dengan tombol **Buka Pengaturan** (`Settings.ACTION_LOCATION_SOURCE_SETTINGS`).
3. **Pengambilan koordinat bertahap dengan batas waktu (*timeout*):**
   - Prioritas 1: `FusedLocationProviderClient.getCurrentLocation(...)` (`PRIORITY_HIGH_ACCURACY` untuk izin presisi, atau `PRIORITY_BALANCED_POWER_ACCURACY` untuk izin perkiraan), timeout **8 detik**.
   - Prioritas 2: Jika mode presisi gagal (misalnya di dalam ruangan), coba ulang dengan `PRIORITY_BALANCED_POWER_ACCURACY`, timeout **5 detik**.
   - Prioritas 3: Fallback ke API bawaan Android `LocationManager.getCurrentLocation(...)` (Android 11+), timeout **6 detik**.
   - Prioritas 4: Mengambil kandidat cache (`lastLocation` / `getLastKnownLocation`) lalu memilih titik terbaik dengan `pickBestLocation(...)` berdasarkan **umur (< 10 menit)** dan **radius akurasi terkecil (< 500 m)**.
4. **Validasi koordinat (`isValidCoordinate` & `isLikelyIndonesia`):**
   - Menolak nilai `NaN`, `Infinite`, di luar rentang bumi, atau titik `(0.0, 0.0)` (*Null Island*).
   - Mengembalikan `accuracyMeters` untuk digambar sebagai **lingkaran akurasi biru** di peta dan ditampilkan ke pengguna (contoh: `(±12 m)`).
   - Memberi peringatan otomatis jika koordinat terdeteksi di luar wilayah Indonesia (misalnya GPS bawaan emulator).

#### Cara Kerja Pemilih Titik Peta (`LeafletMapView.kt`)
- Menggunakan **Leaflet.js 1.9.4** di dalam `WebView` dengan layer **OpenStreetMap standar** (fallback otomatis ke OSM Humanitarian & OpenTopoMap bila tile gagal dimuat) serta tombol switch **Satelit (Esri World Imagery)**.
- Di dialog **Pilih di Peta**, pin bidik tetap di tengah layar (`Alignment.Center` + titik target tepat di bawah ujung pin), sementara pengguna menggeser peta di bawahnya.
- JavaScript memanggil `window.AndroidBridge.onCenterChanged(lat, lon)` (di-*throttle* setiap 120 ms + event `moveend`/`zoomend`) untuk memperbarui koordinat `pickerLat` & `pickerLon` secara real-time.
- Untuk mencegah crash renderer WebView, `LeafletWebViewHost` hanya mengirim pembaruan JS ketika nilai berubah (*deduplicated state*), melepas `WebView` sementara ketika dialog layar penuh terbuka, membersihkan view secara aman di `onDispose`, serta menyediakan pemulihan otomatis di `onRenderProcessGone`.

#### Cara Kerja Konversi Koordinat ke Alamat (`LocationHelper.reverseGeocode`)
1. Mencoba **Android `Geocoder`** (`Locale("id-ID")`) dengan timeout 5 detik dan menangani kedua callback `onGeocode` dan `onError` (mencegah loading menggantung di Android 13+).
2. Jika kosong atau gagal (sering terjadi di emulator), otomatis beralih ke **OpenStreetMap Nominatim** (`https://nominatim.openstreetmap.org/reverse?format=jsonv2&accept-language=id`) dengan header `User-Agent` khusus aplikasi.
3. Hasil `placeName`, `district`, dan `address` otomatis mengisi field form (hanya mengganti teks dengan fallback koordinat bila input masih kosong).

---

### B. Upload Gambar (Kamera, Galeri, Kompresi & Base64)

#### File Program yang Terlibat
| File | Peran dalam Fitur |
| :--- | :--- |
| `app/src/main/java/com/example/util/ImageUtils.kt` | Membuat URI kamera (`FileProvider`), mengompresi gambar ke JPEG internal, dan mengubah file gambar ke string **Base64 Data URL**. |
| `app/src/main/res/xml/file_paths.xml` | Mendefinisikan direktori cache aman untuk `FileProvider`. |
| `app/src/main/AndroidManifest.xml` | Deklarasi izin `CAMERA` dan `<provider>` `androidx.core.content.FileProvider`. |
| `app/src/main/java/com/example/ui/screens/BuatLaporanScreen.kt` | Tombol **Ambil Foto** (kamera) dan **Pilih Galeri** (*Android Photo Picker*), plus pratinjau thumbnail. |
| `app/src/main/java/com/example/data/repository/ReportRepository.kt` | Mengonversi path foto lokal ke `photoBeforeUrl` (Base64) saat mengirim ke server. |
| `backend/server.js` | Fungsi `asCleanPhotoDataUrl(...)` untuk memvalidasi tipe MIME (`jpeg`/`png`/`https`) dan membatasi ukuran payload. |

#### Alur Program Pengambilan & Upload Foto
1. **Ambil Foto (Kamera Langsung):**
   - Mengecek izin `Manifest.permission.CAMERA` (jika belum ada, diminta lewat `RequestPermission()`).
   - `ImageUtils.createTempCameraUri(context)` membuat file sementara `capture_<timestamp>.jpg` di `cacheDir/images/` dan membungkusnya dengan `FileProvider.getUriForFile(...)`.
   - `ActivityResultContracts.TakePicture()` membuka aplikasi kamera dan menyimpan hasil ke URI tersebut.
2. **Pilih dari Galeri (Tanpa Izin Penyimpanan Luas):**
   - Menggunakan **Android Photo Picker** bawaan sistem (`ActivityResultContracts.PickVisualMedia` dengan filter `ImageOnly`) sehingga patuh kebijakan privasi Android modern tanpa perlu izin `READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE`.
3. **Kompresi & Penyimpanan Lokal (`ImageUtils.compressAndSaveToAppStorage`):**
   - Dijalankan di thread `Dispatchers.IO`.
   - Membuka gambar via `ContentResolver.openInputStream(sourceUri)` dan men-*decode* dengan `BitmapFactory`.
   - Jika lebar gambar > `1024 px`, diperkecil secara proporsional (*aspect ratio* tetap).
   - Disimpan sebagai file JPEG berkualitas **`75%`** di penyimpanan internal aplikasi (`filesDir/reports/photo_xxxxxxxx.jpg`), lalu `Bitmap` di-*recycle* untuk menghemat memori.
   - Path file disimpan di state `capturedPhotoPath` dan langsung ditampilkan di `ReportThumbnail`.
4. **Pengiriman ke Backend MongoDB (`ImageUtils.fileToBase64DataUrl`):**
   - Saat laporan dikirim dalam kondisi online, file JPEG lokal dibaca menjadi byte array lalu di-encode menjadi `data:image/jpeg;base64,<data>`.
   - Dikirim bersama JSON `CreateReportRequest` ke `POST /api/reports` (batas JSON server `6mb`, batas URL foto `4_000_000` karakter).
   - Di server (`backend/server.js`), `asCleanPhotoDataUrl(...)` hanya menerima string yang diawali `data:image/jpeg;base64,`, `data:image/png;base64,`, atau `https://`, lalu menyimpannya di field `photoBeforeUrl` pada MongoDB Atlas.

---

## Fitur Utama 3: Membuka & Mengelola Mode Admin

### File Program yang Terlibat
| File | Peran dalam Fitur |
| :--- | :--- |
| `app/src/main/java/com/example/ui/components/CivicComponents.kt` | Tombol ikon perisai admin (`Icons.Default.AdminPanelSettings`, `testTag = "admin_mode_button"`) di `CivicTopAppBar`. |
| `app/src/main/java/com/example/MainActivity.kt` | Pengaturan klik tombol admin, state `showAdminLoginDialog`, pemanggilan `AdminLoginDialog`, rute `AdminRoute`, dan navigasi 3 tab admin (`INBOX`, `MAP`, `RECAP`). |
| `app/src/main/java/com/example/ui/screens/BerandaScreen.kt` | Implementasi UI komposabel `AdminLoginDialog` (input username, password tersembunyi, indikator loading, pesan error, dan tombol *Isi Demo* khusus mode offline/lokal). |
| `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt` | Fungsi `loginAdmin(...)`, penyimpanan token `adminBearerToken` di memori, state `isAdminAuthenticated`, `logoutAdmin()`, dan `updateAdminReport(...)`. |
| `app/src/main/java/com/example/data/repository/ReportRepository.kt` | `loginAdminOnServer(...)` (POST login) dan `updateAdminStatus(...)` (update Room + `PATCH /api/reports/:id` dengan header `Authorization: Bearer <token>`). |
| `app/src/main/java/com/example/ui/screens/AdminDashboardScreen.kt` | Tampilan dashboard admin: `AdminInboxView` (pencarian, filter status, urutkan keparahan, verifikasi/tolak/selesai + foto sesudah), `AdminMapView` (peta semua titik laporan), dan `AdminRecapView` (ringkasan statistik). |
| `backend/server.js` | `POST /api/admin/login` (verifikasi password dengan `crypto.timingSafeEqual`, tanda tangan token **HMAC-SHA256** berlaku 12 jam), middleware `requireAdmin`, dan `PATCH /api/reports/:id`. |

### Alur Program Membuka Mode Admin
```text
1. Pengguna menekan ikon Perisai Admin (kanan atas CivicTopAppBar)
  ↓
2. MainActivity.kt mengecek 3 kondisi:
   - Jika sedang di layar Admin (isAdminScreen) → panggil viewModel.logoutAdmin() & kembali ke Beranda.
   - Else jika sudah terautentikasi (isAdminAuthenticated) → langsung buka AdminRoute.
   - Else → set showAdminLoginDialog = true.
  ↓
3. Pengguna mengisi Nama Pengguna & Kata Sandi di AdminLoginDialog
   → menekan tombol "Masuk"
  ↓
4. MainViewModel.loginAdmin(username, password) memilih jalur autentikasi:
   - [Online & ada URL Server Railway]:
       Kirim POST /api/admin/login ke server backend.
       Server memeriksa ADMIN_PASSCODE dengan timing-safe comparison.
       Jika cocok → server mengembalikan token HMAC-SHA256 (exp 12 jam).
       Token disimpan di memori (adminBearerToken), isAdminAuthenticated = true.
   - [Offline / tanpa server]:
       Memeriksa kredensial lokal demo untuk pengujian offline.
  ↓
5. Jika berhasil (err == null):
   - Tutup AdminLoginDialog.
   - Set activeAdminTab = AdminTab.INBOX.
   - Navigasi ke AdminRoute (NavHost).
  ↓
6. BottomNavigationBar otomatis berubah menjadi 3 tab Admin:
   - Kotak Masuk (INBOX)  : cari, filter, urut keparahan, Verifikasi / Tolak / Selesai (+ foto sesudah).
   - Peta (MAP)           : sebaran semua laporan di peta Leaflet + toggle Satelit.
   - Rekap (RECAP)        : grafik progres distribusi kategori ruang & keparahan.
  ↓
7. Saat admin mengubah status laporan (Verifikasi / Tolak / Catatan / Selesai):
   - MainViewModel.updateAdminReport(...) memperbarui SQLite Room langsung (UI instan).
   - Jika online & memiliki adminBearerToken → mengirim PATCH /api/reports/:id
     dengan header "Authorization: Bearer <token>" ke MongoDB Atlas (termasuk foto sesudah Base64 jika ada).
```

---

## Ringkasan Alur Data End-to-End

| Aksi Pengguna | Fungsi UI | ViewModel | Repository | Lokal (Room) | Remote (Railway + MongoDB) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Deteksi GPS** | `BuatLaporanScreen` / `BerandaScreen` | — | — | — | Play Services / `LocationManager` + `Geocoder` / Nominatim |
| **Upload Foto** | `BuatLaporanScreen` | — | — | JPEG di `filesDir/reports/` | Base64 di `photoBeforeUrl` saat kirim |
| **Kirim Laporan** | `BuatLaporanScreen` | `submitReport()` | `createReport()` | `reportDao.insert()` | `POST /api/reports` |
| **Login Admin** | `AdminLoginDialog` | `loginAdmin()` | `loginAdminOnServer()` | — | `POST /api/admin/login` (token Bearer) |
| **Ubah Status Admin** | `AdminDashboardScreen` | `updateAdminReport()` | `updateAdminStatus()` | `reportDao.updateAdminProgress()` | `PATCH /api/reports/:id` (Bearer token) |
