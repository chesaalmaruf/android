package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.compose.runtime.mutableIntStateOf
import com.example.data.local.ReportEntity
import com.example.data.model.SeverityLevel
import com.example.data.model.SpaceCategory
import com.example.ui.components.LeafletReportsMap
import com.example.ui.components.ReportPreviewCard
import com.example.ui.components.StatSummaryCard
import com.example.ui.components.categoryIcon
import com.example.ui.theme.LocalCivicColors
import com.example.ui.viewmodel.ReportStats
import com.example.util.LocationFetchResult
import com.example.util.LocationHelper
import kotlinx.coroutines.launch

@Composable
fun BerandaScreen(
    reports: List<ReportEntity>,
    stats: ReportStats,
    severityFilter: String,
    categoryFilter: String?,
    isSatelliteMap: Boolean,
    onSeverityFilterChange: (String) -> Unit,
    onCategoryFilterToggle: (String) -> Unit,
    onToggleMapLayer: () -> Unit,
    onReportClick: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val civic = LocalCivicColors.current
    val listState = rememberLazyListState()

    var mapCenterLat by remember { mutableDoubleStateOf(-6.1889) }
    var mapCenterLon by remember { mutableDoubleStateOf(106.8305) }
    var mapZoomLevel by remember { mutableDoubleStateOf(12.6) }
    var userLat by remember { mutableStateOf<Double?>(null) }
    var userLon by remember { mutableStateOf<Double?>(null) }
    var userAccuracyMeters by remember { mutableStateOf<Float?>(null) }
    var recenterToken by remember { mutableIntStateOf(0) }
    var isLocating by remember { mutableStateOf(false) }
    var showLocationOffDialog by remember { mutableStateOf(false) }
    var showFullMapDialog by remember { mutableStateOf(false) }

    val filteredReports = remember(reports, severityFilter, categoryFilter) {
        reports.filter { item ->
            val matchSeverity = severityFilter == "all" || item.severity == severityFilter
            val matchCategory = categoryFilter == null || item.spaceCategory == categoryFilter
            matchSeverity && matchCategory
        }
    }

    val centerOnGps: () -> Unit = {
        if (!isLocating) {
            scope.launch {
                isLocating = true
                when (val result = LocationHelper.getCurrentLocationDetailed(context)) {
                    is LocationFetchResult.Success -> {
                        userLat = result.latitude
                        userLon = result.longitude
                        userAccuracyMeters = result.accuracyMeters
                        mapCenterLat = result.latitude
                        mapCenterLon = result.longitude
                        mapZoomLevel = 15.5
                        recenterToken++
                        val accText = if (result.accuracyMeters > 0f) {
                            " (±${result.accuracyMeters.toInt()} m)"
                        } else ""
                        val message = when {
                            !LocationHelper.isLikelyIndonesia(result.latitude, result.longitude) ->
                                "GPS terdeteksi di luar Indonesia$accText — periksa pengaturan GPS perangkat/emulator"
                            result.isStale ->
                                "Menampilkan lokasi terakhir yang tersimpan$accText"
                            else ->
                                "Peta dipusatkan ke lokasi Anda$accText"
                        }
                        onShowMessage(message)
                    }
                    LocationFetchResult.LocationDisabled -> {
                        showLocationOffDialog = true
                    }
                    LocationFetchResult.PermissionMissing -> {
                        onShowMessage("Izin lokasi belum diberikan")
                    }
                    is LocationFetchResult.Unavailable -> {
                        onShowMessage(result.reason)
                    }
                }
                isLocating = false
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            centerOnGps()
        } else {
            onShowMessage("Izin lokasi ditolak, peta tetap di pusat kota")
        }
    }

    fun requestGpsCenter() {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            centerOnGps()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Wide Map Section + Floating Severity Filter Chips + Map Controls
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .clipToBounds()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                if (!showFullMapDialog) {
                    LeafletReportsMap(
                        reports = filteredReports,
                        centerLat = mapCenterLat,
                        centerLon = mapCenterLon,
                        zoomLevel = mapZoomLevel,
                        isSatellite = isSatelliteMap,
                        recenterToken = recenterToken,
                        fitReportsBounds = (userLat == null || userLon == null),
                        userLat = userLat,
                        userLon = userLon,
                        userAccuracyMeters = userAccuracyMeters,
                        onMarkerClick = { report -> onReportClick(report.id) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Top Floating Severity Filter Chips
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SeverityFilterChip(
                        label = "Semua (${reports.size})",
                        dotColor = null,
                        selected = severityFilter == "all",
                        onClick = { onSeverityFilterChange("all") },
                        tag = "filter_chip_all"
                    )
                    SeverityFilterChip(
                        label = "Kritis",
                        dotColor = civic.severityCritical,
                        selected = severityFilter == SeverityLevel.CRITICAL.key,
                        onClick = { onSeverityFilterChange(SeverityLevel.CRITICAL.key) },
                        tag = "filter_chip_critical"
                    )
                    SeverityFilterChip(
                        label = "Berat",
                        dotColor = civic.severitySevere,
                        selected = severityFilter == SeverityLevel.SEVERE.key,
                        onClick = { onSeverityFilterChange(SeverityLevel.SEVERE.key) },
                        tag = "filter_chip_severe"
                    )
                    SeverityFilterChip(
                        label = "Sedang",
                        dotColor = civic.severityModerate,
                        selected = severityFilter == SeverityLevel.MODERATE.key,
                        onClick = { onSeverityFilterChange(SeverityLevel.MODERATE.key) },
                        tag = "filter_chip_moderate"
                    )
                    SeverityFilterChip(
                        label = "Ringan",
                        dotColor = civic.severityMild,
                        selected = severityFilter == SeverityLevel.MILD.key,
                        onClick = { onSeverityFilterChange(SeverityLevel.MILD.key) },
                        tag = "filter_chip_mild"
                    )
                }

                // Bottom-Right Floating Map Controls
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSatelliteMap) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSatelliteMap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .size(44.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleMapLayer)
                            .testTag("map_layer_toggle")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = if (isSatelliteMap) "Peta Klasik" else "Peta Satelit",
                                tint = if (isSatelliteMap) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .size(44.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = ::requestGpsCenter)
                            .testTag("map_gps_center_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = "Pusatkan ke lokasi GPS saya",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Quick Stats Summary Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatSummaryCard(
                    label = "Total Laporan",
                    value = stats.total,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatSummaryCard(
                    label = "Dalam Proses",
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

        // Compact Space Categories
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kategori Ruang",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (categoryFilter != null) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                onCategoryFilterToggle(categoryFilter)
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpaceCategory.entries.forEach { cat ->
                        val selected = categoryFilter == cat.key
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onCategoryFilterToggle(cat.key) }
                                .padding(vertical = 4.dp)
                                .testTag("category_filter_${cat.key}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = categoryIcon(cat),
                                        contentDescription = cat.shortLabel,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Text(
                                text = cat.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Recent Reports Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Laporan Terbaru",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Buka Peta",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { showFullMapDialog = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("open_fullscreen_map_button")
                )
            }
        }

        if (filteredReports.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Belum ada laporan untuk filter ini",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Ketuk filter Semua atau pilih kategori lain untuk melihat laporan warga.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredReports, key = { it.id }) { report ->
                Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                    ReportPreviewCard(
                        report = report,
                        onClick = { onReportClick(report.id) }
                    )
                }
            }
        }
    }

    if (showFullMapDialog) {
        Dialog(
            onDismissRequest = { showFullMapDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LeafletReportsMap(
                        reports = filteredReports,
                        centerLat = mapCenterLat,
                        centerLon = mapCenterLon,
                        zoomLevel = mapZoomLevel,
                        isSatellite = isSatelliteMap,
                        recenterToken = recenterToken,
                        fitReportsBounds = (userLat == null || userLon == null),
                        userLat = userLat,
                        userLon = userLon,
                        userAccuracyMeters = userAccuracyMeters,
                        onMarkerClick = { report ->
                            showFullMapDialog = false
                            onReportClick(report.id)
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Peta Sebaran (${filteredReports.size} laporan)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = { showFullMapDialog = false },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Tutup Peta",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSatelliteMap) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSatelliteMap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(44.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onToggleMapLayer)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = if (isSatelliteMap) "Peta Klasik" else "Peta Satelit",
                                    tint = if (isSatelliteMap) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(44.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = ::requestGpsCenter)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MyLocation,
                                    contentDescription = "Pusatkan ke lokasi GPS saya",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLocationOffDialog) {
        AlertDialog(
            onDismissRequest = { showLocationOffDialog = false },
            title = { Text("Aktifkan Lokasi (GPS)") },
            text = {
                Text("Layanan lokasi di perangkat Anda sedang mati. Nyalakan GPS agar aplikasi bisa melacak posisi Anda saat ini.")
            },
            confirmButton = {
                Button(onClick = {
                    showLocationOffDialog = false
                    LocationHelper.openLocationSettings(context)
                }) {
                    Text("Buka Pengaturan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationOffDialog = false }) {
                    Text("Nanti")
                }
            }
        )
    }
}

@Composable
private fun SeverityFilterChip(
    label: String,
    dotColor: Color?,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (dotColor != null && !selected) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
fun AdminLoginDialog(
    hasRemoteServer: Boolean,
    onDismiss: () -> Unit,
    onLogin: suspend (String, String) -> String?
) {
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Masuk Mode Pengelola",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (hasRemoteServer) {
                        "Autentikasi pengelola ke server MongoDB REST API (username: admin)."
                    } else {
                        "Masukkan kredensial pengelola lokal untuk memverifikasi laporan (demo: admin / admin123)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        errorText = null
                    },
                    label = { Text("Nama Pengguna") },
                    singleLine = true,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_username_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorText = null
                    },
                    label = { Text("Kata Sandi") },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_password_input")
                )
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isLoading,
                onClick = {
                    scope.launch {
                        isLoading = true
                        errorText = onLogin(username, password)
                        isLoading = false
                    }
                },
                modifier = Modifier.testTag("admin_login_submit")
            ) {
                Text(if (isLoading) "Memeriksa..." else "Masuk")
            }
        },
        dismissButton = {
            Row {
                if (!hasRemoteServer) {
                    TextButton(
                        onClick = {
                            username = "admin"
                            password = "admin123"
                            errorText = null
                        }
                    ) {
                        Text("Isi Demo")
                    }
                }
                OutlinedButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        }
    )
}
