package com.example.data.model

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
    PUBLIC_SERVICE(
        key = "public_service",
        shortLabel = "Fasilitas Umum",
        fullLabel = "Fasilitas Umum & Pelayanan",
        barriers = listOf(
            "Pintu masuk gedung tanpa ramp kursi roda",
            "Toilet khusus disabilitas tidak tersedia / rusak",
            "Loket pelayanan terlalu sempit bagi kursi roda",
            "Tangga gedung tanpa pegangan rambat (handrail)",
            "Lantai selasar licin atau tanpa penanda tunanetra",
            "Area parkir disabilitas tidak ada / terhalang"
        )
    ),
    TRANSIT(
        key = "transit",
        shortLabel = "Transportasi",
        fullLabel = "Transportasi & Konektivitas",
        barriers = listOf(
            "Halte / peron terlalu tinggi tanpa ramp",
            "Zebra cross tanpa ramp trotoar atau sinyal suara",
            "Jembatan penyeberangan terlalu curam",
            "Guiding block menuju halte / stasiun terputus",
            "Titik turun-naik penumpang terhalang parkir liar",
            "Minim penerangan & rambu tidak ramah low-vision"
        )
    ),
    RESIDENTIAL(
        key = "residential",
        shortLabel = "Permukiman",
        fullLabel = "Kawasan Permukiman",
        barriers = listOf(
            "Jalan gang permukiman berlubang parah",
            "Saluran air permukiman terbuka tanpa penutup",
            "Tanjakan gang terlalu curam atau licin",
            "Akses kursi roda terhalang portal sempit",
            "Permukaan paving jalan warga pecah",
            "Jalur warga minim penerangan & pembatas tepi"
        )
    );

    companion object {
        const val OTHER_BARRIER_OPTION = "Pengaduan Lain"

        fun fromKey(key: String): SpaceCategory =
            entries.firstOrNull { it.key == key } ?: PUBLIC_SPACE
    }
}

enum class SeverityLevel(
    val key: String,
    val label: String,
    val chipLabel: String,
    val rank: Int
) {
    MILD("mild", "Ringan", "Ringan", 1),
    MODERATE("moderate", "Sedang", "Sedang", 2),
    SEVERE("severe", "Berat", "Berat", 3),
    CRITICAL("critical", "Sangat Berat", "Kritis", 4);

    companion object {
        fun fromKey(key: String): SeverityLevel =
            entries.firstOrNull { it.key == key } ?: MODERATE
    }
}

enum class ReportStatus(
    val key: String,
    val label: String,
    val step: Int
) {
    PENDING("pending", "Menunggu Verifikasi", 1),
    VERIFIED("verified", "Terverifikasi", 2),
    IN_PROGRESS("in_progress", "Dalam Pengerjaan", 3),
    RESOLVED("resolved", "Selesai Ditangani", 4),
    REJECTED("rejected", "Ditolak", 0);

    companion object {
        fun fromKey(key: String): ReportStatus =
            entries.firstOrNull { it.key == key } ?: PENDING
    }
}

object AffectedGroups {
    val all = listOf(
        "Penyandang Disabilitas",
        "Lansia",
        "Anak-anak",
        "Masyarakat Umum"
    )
}
