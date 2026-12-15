package com.example.data.repository

import com.example.data.local.ReportDao
import com.example.data.local.ReportEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.ReportStatus
import com.example.data.model.SeverityLevel
import com.example.data.model.SpaceCategory
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

class ReportRepository(
    private val reportDao: ReportDao,
    private val prefs: UserPreferencesRepository
) {
    val allReports: Flow<List<ReportEntity>> = reportDao.observeAllReports()
    val myDeviceReports: Flow<List<ReportEntity>> = reportDao.observeMyDeviceReports()

    fun observeReport(reportId: String): Flow<ReportEntity?> = reportDao.observeReportById(reportId)

    suspend fun ensureSeeded() {
        if (reportDao.countReports() > 0) return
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
                address = "Jl. Jend. Sudirman, Kec. Tanah Abang, Jakarta Pusat",
                latitude = -6.2088,
                longitude = 106.8219,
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
                updatedAtMillis = now - 12 * minute
            ),
            ReportEntity(
                id = "rep-0139",
                ticketCode = "SR-20261208-0139",
                deviceUid = deviceUid,
                isOwnedByThisDevice = true,
                placeName = "Halte Cikini",
                district = "Kec. Menteng",
                address = "Jl. Cikini Raya, Kec. Menteng, Jakarta Pusat",
                latitude = -6.1972,
                longitude = 106.8414,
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
                updatedAtMillis = now - 45 * minute
            ),
            ReportEntity(
                id = "rep-0131",
                ticketCode = "SR-20261207-0131",
                deviceUid = deviceUid,
                isOwnedByThisDevice = true,
                placeName = "Gg. Kelinci Pasar Baru",
                district = "Kec. Sawah Besar",
                address = "Gg. Kelinci, Kec. Sawah Besar, Jakarta Pusat",
                latitude = -6.1654,
                longitude = 106.8342,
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
                updatedAtMillis = now - 6 * hour
            ),
            ReportEntity(
                id = "rep-0128",
                ticketCode = "SR-20261207-0128",
                deviceUid = "other-device-01",
                isOwnedByThisDevice = false,
                placeName = "Puskesmas Kecamatan Gambir",
                district = "Kec. Gambir",
                address = "Jl. Tanah Abang I, Kec. Gambir, Jakarta Pusat",
                latitude = -6.1765,
                longitude = 106.8195,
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
                updatedAtMillis = now - day
            )
        )
        reportDao.insertAll(initialReports)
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
        photoBeforePath: String?
    ): ReportEntity {
        val now = System.currentTimeMillis()
        val deviceUid = prefs.getOrCreateDeviceUid()
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(now))
        val randomNum = Random.nextInt(1000, 9999)
        val ticketCode = "SMK-$datePart-$randomNum"

        val entity = ReportEntity(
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
            updatedAtMillis = now
        )
        reportDao.insert(entity)
        return entity
    }

    suspend fun updateAdminStatus(
        reportId: String,
        newStatus: ReportStatus,
        adminNote: String,
        assignedTeam: String,
        photoAfterPath: String? = null
    ) {
        reportDao.updateAdminProgress(
            reportId = reportId,
            status = newStatus.key,
            adminNote = adminNote.trim(),
            assignedTeam = assignedTeam.trim(),
            photoAfterPath = photoAfterPath,
            updatedAtMillis = System.currentTimeMillis()
        )
    }
}
