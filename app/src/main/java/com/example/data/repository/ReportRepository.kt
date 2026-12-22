package com.example.data.repository

import com.example.data.local.ReportDao
import com.example.data.local.ReportEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.ReportStatus
import com.example.data.model.SeverityLevel
import com.example.data.model.SpaceCategory
import com.example.data.remote.AdminLoginRequest
import com.example.data.remote.CreateReportRequest
import com.example.data.remote.ReportDto
import com.example.data.remote.RetrofitClient
import com.example.data.remote.UpdateReportRequest
import com.example.util.ImageUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.random.Random

data class SyncOutcome(
    val connected: Boolean,
    val message: String
)

class ReportRepository(
    private val reportDao: ReportDao,
    private val prefs: UserPreferencesRepository
) {
    val allReports: Flow<List<ReportEntity>> = reportDao.observeAllReports()
    val myDeviceReports: Flow<List<ReportEntity>> = reportDao.observeMyDeviceReports()

    fun observeReport(reportId: String): Flow<ReportEntity?> = reportDao.observeReportById(reportId)

    suspend fun ensureSeeded() {
        if (reportDao.countReports() > 0) {
            reconcileSeededCoordinates()
            return
        }
        val deviceUid = prefs.getOrCreateDeviceUid()
        val now = System.currentTimeMillis()
        val minute = 60_000L
        val hour = 3_600_000L
        val day = 86_400_000L

        val initialReports = listOf(
            ReportEntity(
                id = "rep-0142",
                ticketCode = "SR-20261208-0142",
                deviceUid = deviceUid,
                isOwnedByThisDevice = true,
                placeName = "Trotoar Jl. Jend. Sudirman Kav. 24",
                district = "Kec. Tanah Abang",
                address = "Jl. Jend. Sudirman Kav. 24, Kec. Setiabudi, Jakarta Selatan",
                latitude = -6.2146,
                longitude = 106.8198,
                spaceCategory = SpaceCategory.PUBLIC_SPACE.key,
                barrierType = "Trotoar Amblas & Guiding Block Terputus",
                severity = SeverityLevel.CRITICAL.key,
                affectedGroupsCsv = "Penyandang Disabilitas|Lansia|Masyarakat Umum",
                description = "Permukaan trotoar beton retak dan amblas sekitar 15 cm, ubin pemandu kuning terputus sehingga membahayakan pejalan kaki tunanetra.",
                photoBeforePath = "drawable:img_report_sidewalk",
                photoAfterPath = null,
                status = ReportStatus.PENDING.key,
                adminNote = "",
                assignedTeam = "",
                createdAtMillis = now - 12 * minute,
                updatedAtMillis = now - 12 * minute,
                isSynced = true
            ),
            ReportEntity(
                id = "rep-0139",
                ticketCode = "SR-20261208-0139",
                deviceUid = deviceUid,
                isOwnedByThisDevice = true,
                placeName = "Halte Cikini",
                district = "Kec. Menteng",
                address = "Jl. Pegangsaan Timur, Kec. Menteng, Jakarta Pusat",
                latitude = -6.1985,
                longitude = 106.8413,
                spaceCategory = SpaceCategory.TRANSIT.key,
                barrierType = "Halte Tanpa Ramp Kursi Roda",
                severity = SeverityLevel.MODERATE.key,
                affectedGroupsCsv = "Penyandang Disabilitas|Lansia",
                description = "Peron halte hanya memiliki anak tangga beton tinggi tanpa ramp landai untuk pengguna kursi roda dan lansia.",
                photoBeforePath = "drawable:img_report_busstop",
                photoAfterPath = null,
                status = ReportStatus.IN_PROGRESS.key,
                adminNote = "Tim perbaikan ramp dijadwalkan pukul 09.00 WIB.",
                assignedTeam = "Tim B",
                createdAtMillis = now - 2 * hour,
                updatedAtMillis = now - 45 * minute,
                isSynced = true
            ),
            ReportEntity(
                id = "rep-0131",
                ticketCode = "SR-20261207-0131",
                deviceUid = deviceUid,
                isOwnedByThisDevice = true,
                placeName = "Gg. Kelinci Pasar Baru",
                district = "Kec. Sawah Besar",
                address = "Gg. Kelinci Raya, Pasar Baru, Kec. Sawah Besar, Jakarta Pusat",
                latitude = -6.1631,
                longitude = 106.8354,
                spaceCategory = SpaceCategory.RESIDENTIAL.key,
                barrierType = "Penutup Selokan Pasar Baru Diperbaiki",
                severity = SeverityLevel.MILD.key,
                affectedGroupsCsv = "Anak-anak|Masyarakat Umum",
                description = "Tutup besi drainase yang sebelumnya hilang sudah diganti dan diratakan kembali bersama trotoar warga.",
                photoBeforePath = "drawable:img_report_sidewalk",
                photoAfterPath = "drawable:img_report_drain_fixed",
                status = ReportStatus.RESOLVED.key,
                adminNote = "Penutup grill baja terpasang permanen dan aman dilalui.",
                assignedTeam = "Tim A",
                createdAtMillis = now - day,
                updatedAtMillis = now - 6 * hour,
                isSynced = true
            ),
            ReportEntity(
                id = "rep-0128",
                ticketCode = "SR-20261207-0128",
                deviceUid = "other-device-01",
                isOwnedByThisDevice = false,
                placeName = "Puskesmas Kecamatan Gambir",
                district = "Kec. Gambir",
                address = "Jl. Tanah Abang I No. 10, Kec. Gambir, Jakarta Pusat",
                latitude = -6.1708,
                longitude = 106.8197,
                spaceCategory = SpaceCategory.PUBLIC_SERVICE.key,
                barrierType = "Pintu masuk gedung tanpa ramp kursi roda",
                severity = SeverityLevel.SEVERE.key,
                affectedGroupsCsv = "Penyandang Disabilitas|Lansia",
                description = "Akses selasar samping terkunci dan pintu utama hanya memiliki tangga tinggi.",
                photoBeforePath = "drawable:img_report_busstop",
                photoAfterPath = null,
                status = ReportStatus.VERIFIED.key,
                adminNote = "Terverifikasi oleh petugas lapangan, menunggu jadwal pemasangan ramp portabel.",
                assignedTeam = "Tim C",
                createdAtMillis = now - 2 * day,
                updatedAtMillis = now - day,
                isSynced = true
            )
        )
        reportDao.insertAll(initialReports)
    }

    private suspend fun reconcileSeededCoordinates() {
        val updates = listOf(
            Triple("rep-0142", -6.2146 to 106.8198, "Jl. Jend. Sudirman Kav. 24, Kec. Setiabudi, Jakarta Selatan"),
            Triple("rep-0139", -6.1985 to 106.8413, "Jl. Pegangsaan Timur, Kec. Menteng, Jakarta Pusat"),
            Triple("rep-0131", -6.1631 to 106.8354, "Gg. Kelinci Raya, Pasar Baru, Kec. Sawah Besar, Jakarta Pusat"),
            Triple("rep-0128", -6.1708 to 106.8197, "Jl. Tanah Abang I No. 10, Kec. Gambir, Jakarta Pusat")
        )
        for ((id, coords, addr) in updates) {
            val existing = reportDao.getReportById(id) ?: continue
            if (kotlin.math.abs(existing.latitude - coords.first) > 0.0002 ||
                kotlin.math.abs(existing.longitude - coords.second) > 0.0002
            ) {
                reportDao.updateCoordinates(id, coords.first, coords.second, addr)
            }
        }
    }

    suspend fun checkServerHealth(baseUrl: String): Boolean {
        val service = RetrofitClient.getService(baseUrl) ?: return false
        return try {
            val resp = service.checkHealth()
            resp.isSuccessful && (resp.body()?.ok == true)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun syncWithServer(baseUrl: String): SyncOutcome {
        val service = RetrofitClient.getService(baseUrl)
            ?: return SyncOutcome(false, "URL server belum diatur — menggunakan cache lokal")

        return try {
            val health = service.checkHealth()
            if (!health.isSuccessful || health.body()?.ok != true) {
                return SyncOutcome(false, "Server MongoDB tidak merespons (${health.code()})")
            }

            val myDeviceUid = prefs.getOrCreateDeviceUid()

            // Push any unsynced reports created offline on this device
            val unsynced = reportDao.getUnsyncedReports()
            for (local in unsynced) {
                val photoDataUrl = ImageUtils.fileToBase64DataUrl(local.photoBeforePath)
                val postResp = service.createReport(
                    CreateReportRequest(
                        ticketCode = local.ticketCode,
                        deviceUid = local.deviceUid,
                        placeName = local.placeName,
                        district = local.district,
                        address = local.address,
                        latitude = local.latitude,
                        longitude = local.longitude,
                        spaceCategory = local.spaceCategory,
                        barrierType = local.barrierType,
                        severity = local.severity,
                        affectedGroups = local.affectedGroups,
                        description = local.description,
                        photoBeforeUrl = photoDataUrl
                    )
                )
                if (postResp.isSuccessful) {
                    val created = postResp.body()
                    if (created != null && !created.id.isNullOrBlank()) {
                        reportDao.deleteById(local.id)
                        reportDao.insert(created.toEntity(myDeviceUid))
                    } else {
                        reportDao.insert(local.copy(isSynced = true))
                    }
                }
            }

            // Pull latest reports from MongoDB
            val listResp = service.getReports()
            if (listResp.isSuccessful) {
                val remoteList = listResp.body().orEmpty()
                if (remoteList.isNotEmpty()) {
                    reportDao.insertAll(remoteList.map { it.toEntity(myDeviceUid) })
                }
                SyncOutcome(true, "Tersinkronisasi dengan MongoDB (${remoteList.size} laporan)")
            } else {
                SyncOutcome(false, "Gagal mengambil data (${listResp.code()})")
            }
        } catch (e: Exception) {
            SyncOutcome(false, "Koneksi ke server gagal: ${e.localizedMessage ?: "timeout"}")
        }
    }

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

    private fun ReportDto.toEntity(myDeviceUid: String): ReportEntity {
        return ReportEntity(
            id = id ?: "rep-${ticketCode}",
            ticketCode = ticketCode,
            deviceUid = deviceUid,
            isOwnedByThisDevice = deviceUid == myDeviceUid,
            placeName = placeName,
            district = district,
            address = address,
            latitude = latitude,
            longitude = longitude,
            spaceCategory = spaceCategory,
            barrierType = barrierType,
            severity = severity,
            affectedGroupsCsv = affectedGroups.joinToString("|"),
            description = description,
            photoBeforePath = photoBeforeUrl,
            photoAfterPath = photoAfterUrl,
            status = status,
            adminNote = adminNote,
            assignedTeam = assignedTeam,
            createdAtMillis = parseIsoTimestamp(createdAt),
            updatedAtMillis = parseIsoTimestamp(updatedAt),
            isSynced = true
        )
    }

    private fun parseIsoTimestamp(iso: String?): Long {
        if (iso.isNullOrBlank()) return System.currentTimeMillis()
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(iso)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return System.currentTimeMillis()
    }
}
