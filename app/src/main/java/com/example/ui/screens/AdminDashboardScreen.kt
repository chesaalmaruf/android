package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ReportEntity
import com.example.data.model.ReportStatus
import com.example.data.model.SeverityLevel
import com.example.data.model.SpaceCategory
import com.example.ui.components.LeafletReportsMap
import com.example.ui.components.ReportThumbnail
import com.example.ui.components.SeverityBadge
import com.example.ui.components.StatSummaryCard
import com.example.ui.components.statusLabelColor
import com.example.ui.theme.LocalCivicColors
import com.example.ui.theme.MonoTicketStyle
import com.example.ui.viewmodel.ReportStats
import com.example.util.ImageUtils
import com.example.util.TimeFormatter
import kotlinx.coroutines.launch

enum class AdminTab {
    INBOX, MAP, RECAP
}

@Composable
fun AdminDashboardScreen(
    activeTab: AdminTab,
    reports: List<ReportEntity>,
    stats: ReportStats,
    isSatelliteMap: Boolean,
    onToggleMapLayer: () -> Unit,
    onUpdateReport: (
        reportId: String,
        newStatus: ReportStatus,
        adminNote: String,
        assignedTeam: String,
        photoAfterPath: String?
    ) -> Unit,
    onReportClick: (String) -> Unit
) {
    when (activeTab) {
        AdminTab.INBOX -> AdminInboxView(
            reports = reports,
            stats = stats,
            onUpdateReport = onUpdateReport,
            onReportClick = onReportClick
        )
        AdminTab.MAP -> AdminMapView(
            reports = reports,
            isSatelliteMap = isSatelliteMap,
            onToggleMapLayer = onToggleMapLayer,
            onReportClick = onReportClick
        )
        AdminTab.RECAP -> AdminRecapView(
            reports = reports,
            stats = stats
        )
    }
}

@Composable
private fun AdminInboxView(
    reports: List<ReportEntity>,
    stats: ReportStats,
    onUpdateReport: (String, ReportStatus, String, String, String?) -> Unit,
    onReportClick: (String) -> Unit
) {
    val civic = LocalCivicColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }
    var sortBySeverity by remember { mutableStateOf(false) }

    var editingNoteReport by remember { mutableStateOf<ReportEntity?>(null) }
    var resolvingReport by remember { mutableStateOf<ReportEntity?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var teamDraft by remember { mutableStateOf("") }
    var afterPhotoPathDraft by remember { mutableStateOf<String?>(null) }

    val afterPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = ImageUtils.compressAndSaveToAppStorage(context, uri)
                if (compressed != null) {
                    afterPhotoPathDraft = compressed
                }
            }
        }
    }

    val filtered = remember(reports, searchQuery, statusFilter, sortBySeverity) {
        val q = searchQuery.trim().lowercase()
        val list = reports.filter { report ->
            val matchStatus = when (statusFilter) {
                "all" -> true
                "pending" -> report.status == ReportStatus.PENDING.key
                "in_progress" -> report.status == ReportStatus.VERIFIED.key || report.status == ReportStatus.IN_PROGRESS.key
                "resolved" -> report.status == ReportStatus.RESOLVED.key
                else -> true
            }
            val matchQuery = q.isEmpty() ||
                report.ticketCode.lowercase().contains(q) ||
                report.barrierType.lowercase().contains(q) ||
                report.placeName.lowercase().contains(q) ||
                report.categoryEnum.shortLabel.lowercase().contains(q)
            matchStatus && matchQuery
        }
        if (sortBySeverity) {
            list.sortedWith(
                compareByDescending<ReportEntity> { it.severityEnum.rank }
                    .thenByDescending { it.createdAtMillis }
            )
        } else {
            list.sortedByDescending { it.createdAtMillis }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Penerima Laporan",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Verifikasi laporan masuk dari warga dan tugaskan tim penanganan di lapangan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Queue Stats
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatSummaryCard(
                    label = "Masuk Baru",
                    value = stats.pending,
                    valueColor = civic.severityCritical,
                    modifier = Modifier.weight(1f)
                )
                StatSummaryCard(
                    label = "Diproses",
                    value = stats.inProgress,
                    valueColor = civic.severityModerate,
                    modifier = Modifier.weight(1f)
                )
                StatSummaryCard(
                    label = "Selesai",
                    value = stats.resolved,
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Search, Status Chips & Standard Non-SAW Sort
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari kode tiket, lokasi, atau kategori...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AdminFilterChip(
                        label = "Semua (${reports.size})",
                        selected = statusFilter == "all",
                        onClick = { statusFilter = "all" }
                    )
                    AdminFilterChip(
                        label = "Perlu Verifikasi",
                        selected = statusFilter == "pending",
                        onClick = { statusFilter = "pending" }
                    )
                    AdminFilterChip(
                        label = "Diproses",
                        selected = statusFilter == "in_progress",
                        onClick = { statusFilter = "in_progress" }
                    )
                    AdminFilterChip(
                        label = "Selesai",
                        selected = statusFilter == "resolved",
                        onClick = { statusFilter = "resolved" }
                    )
                }

                // Non-SAW standard sort toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filtered.size} laporan ditampilkan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { sortBySeverity = !sortBySeverity }
                            .testTag("admin_sort_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sort,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (sortBySeverity) "Urut: Keparahan Tertinggi" else "Urut: Terbaru",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { report ->
            AdminReportCard(
                report = report,
                onClick = { onReportClick(report.id) },
                onVerify = {
                    onUpdateReport(
                        report.id,
                        ReportStatus.IN_PROGRESS,
                        report.adminNote.ifBlank { "Terverifikasi • Menunggu penjadwalan tim" },
                        report.assignedTeam.ifBlank { "Tim Lapangan" },
                        null
                    )
                },
                onReject = {
                    onUpdateReport(
                        report.id,
                        ReportStatus.REJECTED,
                        "Ditolak (Duplikat / Tidak Valid)",
                        "",
                        null
                    )
                },
                onResolveClick = {
                    resolvingReport = report
                    noteDraft = report.adminNote.ifBlank { "Perbaikan aksesibilitas telah selesai dilaksanakan." }
                    teamDraft = report.assignedTeam.ifBlank { "Tim B" }
                    afterPhotoPathDraft = null
                },
                onEditNoteClick = {
                    editingNoteReport = report
                    noteDraft = report.adminNote
                    teamDraft = report.assignedTeam.ifBlank { "Tim B" }
                }
            )
        }
    }

    // Edit Note & Team Dialog
    val noteTarget = editingNoteReport
    if (noteTarget != null) {
        AlertDialog(
            onDismissRequest = { editingNoteReport = null },
            title = { Text("Catatan Tindak Lanjut", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = noteTarget.ticketCode,
                        style = MonoTicketStyle,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = teamDraft,
                        onValueChange = { teamDraft = it },
                        label = { Text("Tim Penanganan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        label = { Text("Catatan Lapangan") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateReport(
                        noteTarget.id,
                        noteTarget.statusEnum,
                        noteDraft,
                        teamDraft,
                        null
                    )
                    editingNoteReport = null
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { editingNoteReport = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // Resolve Report Modal with Optional After Photo
    val resolveTarget = resolvingReport
    if (resolveTarget != null) {
        AlertDialog(
            onDismissRequest = { resolvingReport = null },
            title = { Text("Tandai Selesai", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${resolveTarget.ticketCode} • ${resolveTarget.placeName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = teamDraft,
                        onValueChange = { teamDraft = it },
                        label = { Text("Tim Penyelesaian") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        label = { Text("Catatan Hasil Perbaikan") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            afterPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (afterPhotoPathDraft != null) "Foto Sesudah Dipilih" else "Lampirkan Foto Sesudah (Opsional)"
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateReport(
                        resolveTarget.id,
                        ReportStatus.RESOLVED,
                        noteDraft,
                        teamDraft,
                        afterPhotoPathDraft
                    )
                    resolvingReport = null
                }) {
                    Text("Selesaikan")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { resolvingReport = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun AdminFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun AdminReportCard(
    report: ReportEntity,
    onClick: () -> Unit,
    onVerify: () -> Unit,
    onReject: () -> Unit,
    onResolveClick: () -> Unit,
    onEditNoteClick: () -> Unit
) {
    val civic = LocalCivicColors.current
    val status = report.statusEnum

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag("admin_report_card_${report.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.ticketCode,
                    style = MonoTicketStyle,
                    color = MaterialTheme.colorScheme.primary
                )
                SeverityBadge(severity = report.severityEnum)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                ReportThumbnail(
                    photoPath = report.photoBeforePath,
                    contentDescription = "Foto ${report.barrierType}",
                    isResolvedFallback = status == ReportStatus.RESOLVED,
                    modifier = Modifier.size(64.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = report.barrierType,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${report.categoryEnum.shortLabel} • ${report.placeName} • ${TimeFormatter.relativeTime(report.createdAtMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val statusText = if (report.assignedTeam.isNotBlank() && status == ReportStatus.IN_PROGRESS) {
                    "${status.label} • ${report.assignedTeam}"
                } else {
                    status.label
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusLabelColor(status),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = TimeFormatter.formatCoordinates(report.latitude, report.longitude),
                    style = MonoTicketStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (status) {
                ReportStatus.PENDING -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onVerify,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_verify_${report.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Verifikasi", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = onReject,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_reject_${report.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                tint = civic.severityCritical,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tolak", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                ReportStatus.VERIFIED, ReportStatus.IN_PROGRESS -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onResolveClick,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_resolve_${report.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.TaskAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tandai Selesai", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = onEditNoteClick,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_note_${report.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Catatan", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                else -> Unit
            }
        }
    }
}

@Composable
private fun AdminMapView(
    reports: List<ReportEntity>,
    isSatelliteMap: Boolean,
    onToggleMapLayer: () -> Unit,
    onReportClick: (String) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LeafletReportsMap(
            reports = reports,
            centerLat = -6.1889,
            centerLon = 106.8305,
            zoomLevel = 12.6,
            isSatellite = isSatelliteMap,
            fitReportsBounds = true,
            onMarkerClick = { onReportClick(it.id) },
            modifier = Modifier.fillMaxSize()
        )

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
        ) {
            Text(
                text = "Peta Admin • ${reports.size} Titik Laporan",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isSatelliteMap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onToggleMapLayer)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Layers,
                    contentDescription = "Ubah Layer Peta",
                    tint = if (isSatelliteMap) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun AdminRecapView(
    reports: List<ReportEntity>,
    stats: ReportStats
) {
    val total = reports.size.coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Rekapitulasi Laporan",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Distribusi Kategori Ruang",
                    style = MaterialTheme.typography.titleMedium
                )
                SpaceCategory.entries.forEach { cat ->
                    val count = reports.count { it.spaceCategory == cat.key }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cat.fullLabel, style = MaterialTheme.typography.bodySmall)
                            Text("$count", style = MonoTicketStyle, color = MaterialTheme.colorScheme.primary)
                        }
                        LinearProgressIndicator(
                            progress = { count.toFloat() / total.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Sebaran Tingkat Keparahan",
                    style = MaterialTheme.typography.titleMedium
                )
                SeverityLevel.entries.reversed().forEach { sev ->
                    val count = reports.count { it.severity == sev.key }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SeverityBadge(severity = sev)
                        Text(
                            text = "$count laporan",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Ringkasan Penyelesaian", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Dari ${stats.total} total laporan, ${stats.resolved} telah selesai ditangani, ${stats.inProgress} sedang diproses, dan ${stats.pending} menunggu verifikasi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
