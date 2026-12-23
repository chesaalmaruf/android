# Penjelasan Program & Cuplikan Kode Fitur Utama — **Suara Masyarakat Kecil**

Dokumen ini menjelaskan cara kerja program lengkap dengan **cuplikan kode asli** dari proyek untuk **3 fitur utama** aplikasi **Suara Masyarakat Kecil**:
1. **Membuat Laporan & Nama Laporan** (*Nama tempat, kategori ruang, jenis hambatan, keparahan, catatan, dan pengiriman ke Room/MongoDB*).
2. **Menentukan Lokasi & Upload Gambar** (*GPS, pemilih titik peta Leaflet.js, reverse geocoding, kamera/galeri, kompresi JPEG, dan konversi Base64*).
3. **Membuka & Mengelola Mode Admin** (*Tombol akses admin, login autentikasi Bearer token HMAC-SHA256, navigasi ke dashboard pengelola, serta verifikasi & tindak lanjut laporan*).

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
| `backend/server.js` | Endpoint `POST /api/reports` untuk memvalidasi input dan menyimpan dokumen laporan ke **MongoDB Atlas**. |

### A. Cuplikan Kode Model Kategori & Jenis Hambatan (`ReportModels.kt`)
`barrierType` menjadi judul/nama utama laporan, dan opsinya berubah dinamis mengikuti `SpaceCategory` yang dipilih:

```kotlin
enum class SpaceCategory(
    val key: String,
    val shortLabel: String,
    val fullLabel: String,
    val barriers: List<String>
) {
    PUBLIC_SPACE(
        key = "public_space",
        shortLabel = "Ruang Publik",
        fullLabel = "Ruang Publik & Terbuka",
        barriers = listOf(
            "Trotoar rusak, berlubang, atau amblas",
            "Guiding block terputus / mengelupas",
            "Ramp trotoar tidak ada atau terlalu curam",
            "Lubang drainase / penutup selokan terbuka",
            "Jalur terhalang bollard sempit atau parkir liar",
            "Akses taman berundak tanpa jalur kursi roda"
        )
    ),
    // ... PUBLIC_SERVICE, TRANSIT, RESIDENTIAL (masing-masing 6 hambatan)
    ;

    companion object {
        const val OTHER_BARRIER_OPTION = "Pengaduan Lain"

        fun fromKey(key: String): SpaceCategory =
            entries.firstOrNull { it.key == key } ?: PUBLIC_SPACE
    }
}
```

### B. Cuplikan Kode Validasi & Tombol Kirim (`BuatLaporanScreen.kt`)
Sebelum dikirim, aplikasi memvalidasi `placeName` dan `finalBarrier` (mendukung input bebas bila pengguna memilih `"Pengaduan Lain"`):

```kotlin
Button(
    onClick = {
        val finalBarrier = if (selectedBarrier == SpaceCategory.OTHER_BARRIER_OPTION) {
            customBarrierText.trim()
        } else {
            selectedBarrier
        }
        if (placeName.isBlank()) {
            onShowMessage("Mohon isi nama tempat atau patokan lokasi.")
            return@Button
        }
        if (finalBarrier.isBlank()) {
            onShowMessage("Mohon tuliskan jenis hambatan.")
            return@Button
        }
        scope.launch {
            isSubmitting = true
            val saved = onSubmitReport(
                placeName,
                district.ifBlank { "Pusat Kota" },
                address.ifBlank { placeName },
                latitude,
                longitude,
                selectedCategory,
                finalBarrier,
                selectedSeverity,
                selectedGroups.toList(),
                notes,
                capturedPhotoPath
            )
            isSubmitting = false
            createdTicket = saved
        }
    },
    enabled = !isSubmitting,
    // ...
)
```

### C. Cuplikan Kode Pembuatan Tiket & Sinkronisasi (`ReportRepository.kt`)
Laporan dibuat dengan kode tiket `SMK-YYYYMMDD-XXXX`, dikirim ke server Railway jika online (beserta foto Base64), lalu selalu disimpan ke Room agar tidak hilang saat offline:

```kotlin
suspend fun createReport(
    placeName: String,
    district: String,
    address: String,
    latitude: Double,
    longitude: Double,
    spaceCategory: SpaceCategory,
    barrierType: String,
    severity: SeverityLevel,
    affectedGroups: List<String>,
    description: String,
    photoBeforePath: String?,
    allowRemote: Boolean
): ReportEntity {
    val now = System.currentTimeMillis()
    val deviceUid = prefs.getOrCreateDeviceUid()
    val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
    val randomNum = Random.nextInt(1000, 9999)
    val ticketCode = "SMK-$datePart-$randomNum"

    var entity = ReportEntity(
        id = "rep-${UUID.randomUUID().toString().take(8)}",
        ticketCode = ticketCode,
        deviceUid = deviceUid,
        isOwnedByThisDevice = true,
        placeName = placeName.trim(),
        district = district.trim().ifEmpty { "Pusat Kota" },
        address = address.trim().ifEmpty { placeName.trim() },
        latitude = latitude,
        longitude = longitude,
        spaceCategory = spaceCategory.key,
        barrierType = barrierType.trim(),
        severity = severity.key,
        affectedGroupsCsv = affectedGroups.joinToString("|"),
        description = description.trim(),
        photoBeforePath = photoBeforePath,
        photoAfterPath = null,
        status = ReportStatus.PENDING.key,
        adminNote = "",
        assignedTeam = "",
        createdAtMillis = now,
        updatedAtMillis = now,
        isSynced = false
    )

    if (allowRemote) {
        val baseUrl = prefs.apiBaseUrl.first()
        val service = RetrofitClient.getService(baseUrl)
        if (service != null) {
            try {
                val photoDataUrl = ImageUtils.fileToBase64DataUrl(photoBeforePath)
                val resp = service.createReport(
                    CreateReportRequest(
                        ticketCode = entity.ticketCode,
                        deviceUid = entity.deviceUid,
                        placeName = entity.placeName,
                        district = entity.district,
                        address = entity.address,
                        latitude = entity.latitude,
                        longitude = entity.longitude,
                        spaceCategory = entity.spaceCategory,
                        barrierType = entity.barrierType,
                        severity = entity.severity,
                        affectedGroups = affectedGroups,
                        description = entity.description,
                        photoBeforeUrl = photoDataUrl
                    )
                )
                if (resp.isSuccessful) {
                    val remote = resp.body()
                    if (remote != null && !remote.id.isNullOrBlank()) {
                        entity = remote.toEntity(deviceUid).copy(
                            photoBeforePath = photoBeforePath ?: remote.photoBeforeUrl
                        )
                    } else {
                        entity = entity.copy(isSynced = true)
                    }
                }
            } catch (_: Exception) {
                // Keep isSynced = false in Room for retry on next sync
            }
        }
    }

    reportDao.insert(entity)
    return entity
}
```

---

## Fitur Utama 2: Menentukan Lokasi & Upload Gambar

### A. Menentukan Lokasi (GPS, Peta Leaflet.js & Reverse Geocoding)

#### File Program yang Terlibat
| File | Peran dalam Fitur |
| :--- | :--- |
| `app/src/main/java/com/example/util/LocationHelper.kt` | Cek izin & status GPS, pengambilan koordinat berlapis (*FusedLocation* + *LocationManager*), validasi koordinat, serta *reverse geocoding* ganda. |
| `app/src/main/java/com/example/ui/components/LeafletMapView.kt` | Komponen Compose berbasis **Leaflet.js 1.9.4** di dalam `WebView` dengan bridge `@JavascriptInterface`, pin SVG, titik biru + lingkaran akurasi, dan fallback layer tile. |
| `app/src/main/java/com/example/ui/screens/BuatLaporanScreen.kt` | Tombol **Deteksi GPS**, mini-map pratinjau, dialog **Pilih di Peta** layar penuh, toggle Satelit, dan dialog aktifkan GPS. |

#### Cuplikan Kode Validasi & Pembacaan GPS (`LocationHelper.kt`)
```kotlin
fun isValidCoordinate(lat: Double, lon: Double): Boolean {
    if (!lat.isFinite() || !lon.isFinite()) return false
    if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return false
    // Reject Null Island (0, 0) returned by uninitialized GPS chips
    if (abs(lat) < 0.001 && abs(lon) < 0.001) return false
    return true
}

fun isLikelyIndonesia(lat: Double, lon: Double): Boolean {
    return lat in -11.5..6.5 && lon in 94.5..141.5
}

suspend fun getCurrentLocationDetailed(context: Context): LocationFetchResult {
    if (!hasLocationPermission(context)) {
        return LocationFetchResult.PermissionMissing
    }
    if (!isLocationServiceEnabled(context)) {
        return LocationFetchResult.LocationDisabled
    }

    val hasFine = hasFineLocationPermission(context)
    val now = System.currentTimeMillis()

    // 1) FusedLocationProviderClient (Play Services)
    val primaryPriority = if (hasFine) {
        Priority.PRIORITY_HIGH_ACCURACY
    } else {
        Priority.PRIORITY_BALANCED_POWER_ACCURACY
    }
    val fusedPrimary = tryFusedCurrentLocation(context, primaryPriority, timeoutMs = 8000L)
    if (isUsableLocation(fusedPrimary)) {
        val acc = if (fusedPrimary!!.hasAccuracy()) fusedPrimary.accuracy else 0f
        return LocationFetchResult.Success(fusedPrimary.latitude, fusedPrimary.longitude, acc, isStale = false)
    }

    // 2) Retry balanced priority if high accuracy timed out indoors
    if (hasFine) {
        val fusedBalanced = tryFusedCurrentLocation(
            context, Priority.PRIORITY_BALANCED_POWER_ACCURACY, timeoutMs = 5000L
        )
        if (isUsableLocation(fusedBalanced)) {
            val acc = if (fusedBalanced!!.hasAccuracy()) fusedBalanced.accuracy else 0f
            return LocationFetchResult.Success(fusedBalanced.latitude, fusedBalanced.longitude, acc, isStale = false)
        }
    }

    // 3) Fallback to Android platform LocationManager
    val lmCurrent = tryLocationManagerCurrent(context, hasFine, timeoutMs = 6000L)
    if (isUsableLocation(lmCurrent)) {
        val acc = if (lmCurrent!!.hasAccuracy()) lmCurrent.accuracy else 0f
        return LocationFetchResult.Success(lmCurrent.latitude, lmCurrent.longitude, acc, isStale = false)
    }

    // 4) Pick freshest & most accurate cached fix
    val cachedCandidates = buildList {
        tryFusedLastLocation(context)?.let { add(it) }
        addAll(getAllLocationManagerLastKnown(context, hasFine))
    }
    val bestCached = pickBestLocation(cachedCandidates)
    if (bestCached != null) {
        val acc = if (bestCached.hasAccuracy()) bestCached.accuracy else 0f
        val isStale = (now - bestCached.time) > MAX_FRESH_AGE_MILLIS
        return LocationFetchResult.Success(bestCached.latitude, bestCached.longitude, acc, isStale = isStale)
    }

    return LocationFetchResult.Unavailable(
        "Koordinat GPS valid belum ditemukan. Pastikan GPS aktif dan coba lagi di area terbuka, atau geser peta secara manual."
    )
}
```

#### Cuplikan Kode Bridge JavaScript–Kotlin Peta Leaflet (`LeafletMapView.kt`)
Ketika pengguna menggeser peta di dialog pemilih lokasi, Leaflet mengirim titik tengah ke Kotlin (di-*throttle* 120 ms agar tidak membebani renderer WebView):

```kotlin
// Sisi Kotlin (WebView JavascriptInterface)
val bridge = remember {
    object {
        @JavascriptInterface
        fun onMarkerClick(reportId: String) {
            if (syncState.isDisposed) return
            mainHandler.post {
                if (syncState.isDisposed) return@post
                val found = currentReports.firstOrNull { it.id == reportId }
                if (found != null) {
                    currentOnMarkerClick?.invoke(found)
                }
            }
        }

        @JavascriptInterface
        fun onCenterChanged(lat: Double, lon: Double) {
            if (syncState.isDisposed) return
            mainHandler.post {
                if (syncState.isDisposed) return@post
                currentOnCenterChanged?.invoke(lat, lon)
            }
        }
    }
}
```

```javascript
// Sisi JavaScript di dalam Leaflet HTML
var lastEmitTime = 0;
function emitCenter(force) {
  if (!interactive) return;
  var now = Date.now();
  if (!force && now - lastEmitTime < 120) return;
  lastEmitTime = now;
  if (window.AndroidBridge && window.AndroidBridge.onCenterChanged) {
    var c = map.getCenter();
    window.AndroidBridge.onCenterChanged(c.lat, c.lng);
  }
}

map.on('move', function() { emitCenter(false); });
map.on('moveend', function() { emitCenter(true); });
map.on('zoomend', function() { emitCenter(true); });
```

#### Cuplikan Kode Reverse Geocoding (`LocationHelper.kt`)
Mencoba `Geocoder` bawaan Android terlebih dahulu (menangani `onError` agar tidak macet di Android 13+), lalu jatuh ke cadangan **OpenStreetMap Nominatim**:

```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    suspendCancellableCoroutine<List<Address>> { cont ->
        try {
            geocoder.getFromLocation(
                latitude, longitude, 1,
                object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) {
                        if (cont.isActive) cont.resume(addresses)
                    }
                    override fun onError(errorMessage: String?) {
                        if (cont.isActive) cont.resume(emptyList())
                    }
                }
            )
        } catch (_: Exception) {
            if (cont.isActive) cont.resume(emptyList())
        }
    }
}
// Jika hasil Geocoder kosong/error → panggil Nominatim:
reverseGeocodeNominatim(context, latitude, longitude) ?: fallbackLocation(latitude, longitude)
```

---

### B. Upload Gambar (Kamera, Galeri, Kompresi & Base64)

#### Cuplikan Kode Launcher Kamera & Galeri (`BuatLaporanScreen.kt`)
```kotlin
// 1) Kamera langsung (memakai URI aman dari FileProvider)
val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture()
) { success ->
    val uri = pendingCameraUri
    if (success && uri != null) {
        scope.launch {
            val compressed = ImageUtils.compressAndSaveToAppStorage(context, uri)
            if (compressed != null) {
                capturedPhotoPath = compressed
                onShowMessage("Foto berhasil diambil & dikompresi")
            }
        }
    }
}

val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
) { granted ->
    if (granted) {
        val uri = ImageUtils.createTempCameraUri(context)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    } else {
        onShowMessage("Izin kamera diperlukan untuk mengambil foto langsung")
    }
}

// 2) Galeri via Android Photo Picker (tanpa izin baca penyimpanan luas)
val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
) { uri ->
    if (uri != null) {
        scope.launch {
            val compressed = ImageUtils.compressAndSaveToAppStorage(context, uri)
            if (compressed != null) {
                capturedPhotoPath = compressed
                onShowMessage("Foto dari galeri siap dilampirkan")
            }
        }
    }
}
```

#### Cuplikan Kode Kompresi JPEG & Konversi Base64 (`ImageUtils.kt`)
```kotlin
object ImageUtils {
    private const val MAX_WIDTH_PX = 1024
    private const val JPEG_QUALITY = 75

    fun createTempCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun compressAndSaveToAppStorage(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext null
                val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null

                val scaled = if (original.width > MAX_WIDTH_PX) {
                    val ratio = MAX_WIDTH_PX.toFloat() / original.width.toFloat()
                    val targetHeight = (original.height * ratio).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(original, MAX_WIDTH_PX, targetHeight, true)
                } else {
                    original
                }

                val reportsDir = File(context.filesDir, "reports").apply { mkdirs() }
                val destFile = File(reportsDir, "photo_${UUID.randomUUID().toString().take(8)}.jpg")
                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                }
                if (scaled !== original) scaled.recycle()
                original.recycle()
                destFile.absolutePath
            } catch (_: Exception) {
                null
            }
        }

    suspend fun fileToBase64DataUrl(path: String?): String? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        if (path.startsWith("data:image/") || path.startsWith("https://")) return@withContext path
        if (path.startsWith("drawable:")) return@withContext null
        val file = File(path)
        if (!file.exists() || !file.isFile) return@withContext null
        try {
            val bytes = file.readBytes()
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$encoded"
        } catch (_: Exception) {
            null
        }
    }
}
```

#### Cuplikan Kode Validasi Foto di Backend (`backend/server.js`)
```javascript
function asCleanPhotoDataUrl(value) {
  if (value === null || value === undefined || value === '') return null;
  if (typeof value !== 'string') return null;
  const trimmed = value.trim();
  if (
    trimmed.startsWith('data:image/jpeg;base64,') ||
    trimmed.startsWith('data:image/png;base64,') ||
    trimmed.startsWith('https://')
  ) {
    return trimmed.slice(0, 4_000_000);
  }
  return null;
}
```

---

## Fitur Utama 3: Membuka & Mengelola Mode Admin

### File Program yang Terlibat
| File | Peran dalam Fitur |
| :--- | :--- |
| `app/src/main/java/com/example/ui/components/CivicComponents.kt` | Tombol ikon perisai admin (`Icons.Default.AdminPanelSettings`) di `CivicTopAppBar`. |
| `app/src/main/java/com/example/MainActivity.kt` | Logika klik tombol admin, dialog `AdminLoginDialog`, dan navigasi ke `AdminRoute` (3 tab: `INBOX`, `MAP`, `RECAP`). |
| `app/src/main/java/com/example/ui/viewmodel/MainViewModel.kt` | `loginAdmin(...)`, penyimpanan `adminBearerToken`, `logoutAdmin()`, dan `updateAdminReport(...)`. |
| `app/src/main/java/com/example/data/repository/ReportRepository.kt` | `loginAdminOnServer(...)` & `updateAdminStatus(...)` dengan header `Authorization: Bearer <token>`. |
| `backend/server.js` | `POST /api/admin/login` (tanda tangan HMAC-SHA256), middleware `requireAdmin`, dan `PATCH /api/reports/:id`. |

### A. Cuplikan Kode Tombol Akses Admin (`MainActivity.kt`)
```kotlin
onAdminClick = if (isDetail) {
    null
} else {
    {
        if (isAdminScreen) {
            viewModel.logoutAdmin()
            navController.navigate(BerandaRoute) {
                popUpTo(navController.graph.findStartDestination().id) {
                    inclusive = false
                }
                launchSingleTop = true
            }
        } else if (isAdminAuthenticated) {
            navController.navigate(AdminRoute) {
                launchSingleTop = true
            }
        } else {
            showAdminLoginDialog = true
        }
    }
}
```

### B. Cuplikan Kode Dialog Login & Navigasi ke `AdminRoute` (`MainActivity.kt`)
```kotlin
if (showAdminLoginDialog) {
    AdminLoginDialog(
        hasRemoteServer = apiBaseUrl.isNotBlank() && isOnline,
        onDismiss = { showAdminLoginDialog = false },
        onLogin = { user, pass ->
            val err = viewModel.loginAdmin(user, pass)
            if (err == null) {
                showAdminLoginDialog = false
                activeAdminTab = AdminTab.INBOX
                navController.navigate(AdminRoute) {
                    launchSingleTop = true
                }
            }
            err
        }
    )
}
```

### C. Cuplikan Kode Autentikasi Admin di `ReportRepository.kt`
```kotlin
suspend fun loginAdminOnServer(
    baseUrl: String,
    username: String,
    password: String
): Result<String> {
    val service = RetrofitClient.getService(baseUrl)
        ?: return Result.failure(IllegalStateException("URL server tidak valid"))
    return try {
        val resp = service.adminLogin(AdminLoginRequest(username = username, password = password))
        val token = resp.body()?.token
        if (resp.isSuccessful && !token.isNullOrBlank()) {
            Result.success(token)
        } else {
            Result.failure(IllegalArgumentException("Login ditolak (${resp.code()})"))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}
```

### D. Cuplikan Kode Pembaruan Status Admin dengan Bearer Token (`ReportRepository.kt`)
```kotlin
suspend fun updateAdminStatus(
    reportId: String,
    newStatus: ReportStatus,
    adminNote: String,
    assignedTeam: String,
    photoAfterPath: String? = null,
    adminToken: String? = null,
    allowRemote: Boolean = false
) {
    reportDao.updateAdminProgress(
        reportId = reportId,
        status = newStatus.key,
        adminNote = adminNote.trim(),
        assignedTeam = assignedTeam.trim(),
        photoAfterPath = photoAfterPath,
        updatedAtMillis = System.currentTimeMillis()
    )

    if (allowRemote && !adminToken.isNullOrBlank()) {
        val baseUrl = prefs.apiBaseUrl.first()
        val service = RetrofitClient.getService(baseUrl) ?: return
        try {
            val afterDataUrl = ImageUtils.fileToBase64DataUrl(photoAfterPath)
            service.updateReport(
                bearerToken = "Bearer $adminToken",
                reportId = reportId,
                request = UpdateReportRequest(
                    status = newStatus.key,
                    adminNote = adminNote.trim(),
                    assignedTeam = assignedTeam.trim(),
                    photoAfterUrl = afterDataUrl
                )
            )
        } catch (_: Exception) {
        }
    }
}
```

### E. Cuplikan Kode Verifikasi Login & Token HMAC di Server (`backend/server.js`)
```javascript
app.post('/api/admin/login', (req, res) => {
  if (!ADMIN_PASSCODE) {
    return res.status(503).json({
      error: 'ADMIN_PASSCODE is not configured on the server',
    });
  }
  const username = asCleanString(req.body?.username, 64);
  const password = typeof req.body?.password === 'string' ? req.body.password : '';
  if (username.toLowerCase() !== 'admin' || !safeTimingEqual(password, ADMIN_PASSCODE)) {
    return res.status(401).json({ error: 'Invalid admin credentials' });
  }
  const token = signAdminToken('admin');
  return res.json({ token, expiresInHours: 12 });
});

function requireAdmin(req, res, next) {
  const authHeader = req.headers.authorization || '';
  if (!authHeader.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Admin authorization token required' });
  }
  const token = authHeader.slice('Bearer '.length).trim();
  const decoded = verifyAdminToken(token);
  if (!decoded) {
    return res.status(401).json({ error: 'Invalid or expired admin token' });
  }
  req.admin = decoded;
  return next();
}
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
