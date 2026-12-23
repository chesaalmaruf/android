package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.local.ReportEntity
import com.example.data.model.AffectedGroups
import com.example.data.model.SeverityLevel
import com.example.data.model.SpaceCategory
import com.example.ui.components.LeafletReportsMap
import com.example.ui.components.ReportThumbnail
import com.example.ui.theme.MonoTicketStyle
import com.example.util.ImageUtils
import com.example.util.LocationFetchResult
import com.example.util.LocationHelper
import com.example.util.TimeFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BuatLaporanScreen(
    onSubmitReport: suspend (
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
    ) -> ReportEntity,
    onNavigateToTrack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var latitude by remember { mutableDoubleStateOf(-6.1754) }
    var longitude by remember { mutableDoubleStateOf(106.8272) }
    var placeName by remember { mutableStateOf("") }
    var district by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var showMapPicker by remember { mutableStateOf(false) }
    var showLocationOffDialog by remember { mutableStateOf(false) }
    var isDetectingGps by remember { mutableStateOf(false) }

    var selectedCategory by remember { mutableStateOf(SpaceCategory.PUBLIC_SPACE) }
    var categoryExpanded by remember { mutableStateOf(false) }

    var selectedBarrier by remember { mutableStateOf(SpaceCategory.PUBLIC_SPACE.barriers.first()) }
    var barrierExpanded by remember { mutableStateOf(false) }
    var customBarrierText by remember { mutableStateOf("") }

    var selectedSeverity by remember { mutableStateOf(SeverityLevel.MODERATE) }
    val selectedGroups = remember {
        mutableStateListOf(AffectedGroups.all.first())
    }

    var notes by remember { mutableStateOf("") }
    var capturedPhotoPath by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var isSubmitting by remember { mutableStateOf(false) }
    var createdTicket by remember { mutableStateOf<ReportEntity?>(null) }

    val detectGpsAction: () -> Unit = {
        if (!isDetectingGps) {
            scope.launch {
                isDetectingGps = true
                when (val result = LocationHelper.getCurrentLocationDetailed(context)) {
                    is LocationFetchResult.Success -> {
                        latitude = result.latitude
                        longitude = result.longitude
                        val geo = LocationHelper.reverseGeocode(context, latitude, longitude)
                        if (!geo.isFallback || placeName.isBlank()) placeName = geo.placeName
                        if (!geo.isFallback || district.isBlank()) district = geo.district
                        address = geo.address
                        val accText = if (result.accuracyMeters > 0f) {
                            " (±${result.accuracyMeters.toInt()} m)"
                        } else ""
                        val message = when {
                            !LocationHelper.isLikelyIndonesia(result.latitude, result.longitude) ->
                                "GPS terdeteksi di luar Indonesia$accText — periksa GPS perangkat/emulator atau pilih di peta"
                            result.isStale ->
                                "Lokasi terakhir tersimpan digunakan$accText"
                            else ->
                                "Lokasi GPS berhasil diperbarui$accText"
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
                isDetectingGps = false
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            detectGpsAction()
        } else {
            onShowMessage("Izin lokasi ditolak")
        }
    }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Buat Laporan Baru",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Lengkapi titik lokasi, jenis hambatan, dan foto bukti kondisi di lapangan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Section 1: Lokasi Fasilitas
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "1. Lokasi Fasilitas",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = TimeFormatter.formatCoordinates(latitude, longitude),
                        style = MonoTicketStyle,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clipToBounds()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .clickable { showMapPicker = true }
                ) {
                    if (!showMapPicker) {
                        LeafletReportsMap(
                            reports = emptyList(),
                            centerLat = latitude,
                            centerLon = longitude,
                            zoomLevel = 16.0,
                            interactive = false,
                            showAttribution = false,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    // Exact center target dot under pin tip
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(1.5.dp, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape)
                    )
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Titik Lokasi",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(y = (-17).dp)
                            .size(36.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val hasFine = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                detectGpsAction()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        enabled = !isDetectingGps,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detect_gps_button")
                    ) {
                        if (isDetectingGps) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.MyLocation,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Deteksi GPS",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = { showMapPicker = true },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_map_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInFull,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pilih di Peta",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                OutlinedTextField(
                    value = placeName,
                    onValueChange = { placeName = it },
                    label = { Text("Nama Tempat / Patokan") },
                    placeholder = { Text("Contoh: Trotoar depan Stasiun Sudirman") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("place_name_input")
                )

                OutlinedTextField(
                    value = district,
                    onValueChange = { district = it },
                    label = { Text("Kecamatan / Wilayah") },
                    placeholder = { Text("Contoh: Kec. Tanah Abang") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("district_input")
                )
            }
        }

        // Section 2: Klasifikasi Hambatan (Dynamic 24 barriers)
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
                    text = "2. Klasifikasi Hambatan",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedCategory.fullLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategori Ruang") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("space_category_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        SpaceCategory.entries.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category.fullLabel) },
                                onClick = {
                                    selectedCategory = category
                                    selectedBarrier = category.barriers.first()
                                    customBarrierText = ""
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                val barrierOptions = selectedCategory.barriers + SpaceCategory.OTHER_BARRIER_OPTION
                ExposedDropdownMenuBox(
                    expanded = barrierExpanded,
                    onExpandedChange = { barrierExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedBarrier,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Jenis Hambatan") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = barrierExpanded)
                        },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("barrier_type_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = barrierExpanded,
                        onDismissRequest = { barrierExpanded = false }
                    ) {
                        barrierOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    selectedBarrier = option
                                    barrierExpanded = false
                                }
                            )
                        }
                    }
                }

                if (selectedBarrier == SpaceCategory.OTHER_BARRIER_OPTION) {
                    OutlinedTextField(
                        value = customBarrierText,
                        onValueChange = { customBarrierText = it },
                        label = { Text("Sebutkan Jenis Hambatan") },
                        placeholder = { Text("Tuliskan jenis hambatan secara singkat...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_barrier_input")
                    )
                }
            }
        }

        // Section 3: Dampak & Keparahan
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
                    text = "3. Dampak & Keparahan",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Tingkat Keparahan",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val rows = SeverityLevel.entries.chunked(2)
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { sev ->
                                val isSelected = selectedSeverity == sev
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedSeverity = sev }
                                        .testTag("severity_option_${sev.key}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = { selectedSeverity = sev }
                                        )
                                        Text(
                                            text = sev.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Kelompok Terdampak",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AffectedGroups.all.forEach { group ->
                        val checked = selectedGroups.contains(group)
                        FilterChip(
                            selected = checked,
                            onClick = {
                                if (checked && selectedGroups.size > 1) {
                                    selectedGroups.remove(group)
                                } else if (!checked) {
                                    selectedGroups.add(group)
                                }
                            },
                            label = { Text(group, style = MaterialTheme.typography.bodySmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        // Section 4: Foto Bukti & Catatan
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
                    text = "4. Foto Bukti & Catatan",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReportThumbnail(
                        photoPath = capturedPhotoPath,
                        contentDescription = "Pratinjau foto kondisi fasilitas",
                        isResolvedFallback = false,
                        modifier = Modifier.size(84.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val hasCam = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasCam) {
                                    val uri = ImageUtils.createTempCameraUri(context)
                                    pendingCameraUri = uri
                                    cameraLauncher.launch(uri)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("take_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ambil Foto", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_gallery_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pilih Galeri", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Tambahan") },
                    placeholder = {
                        Text("Jelaskan kondisi hambatan atau patokan lokasi agar mudah ditemukan...")
                    },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_notes_input")
                )
            }
        }

        // Submit Button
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
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("submit_report_button")
        ) {
            if (isSubmitting) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Kirim Laporan",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }

    // Full-screen Map Picker Dialog
    if (showMapPicker) {
        var pickerTargetLat by remember { mutableDoubleStateOf(latitude) }
        var pickerTargetLon by remember { mutableDoubleStateOf(longitude) }
        var pickerLat by remember { mutableDoubleStateOf(latitude) }
        var pickerLon by remember { mutableDoubleStateOf(longitude) }
        var pickerSatellite by remember { mutableStateOf(false) }
        var pickerRecenterToken by remember { mutableIntStateOf(0) }
        var pickerUserLat by remember { mutableStateOf<Double?>(null) }
        var pickerUserLon by remember { mutableStateOf<Double?>(null) }
        var pickerUserAcc by remember { mutableStateOf<Float?>(null) }

        val centerPickerOnGps: () -> Unit = {
            scope.launch {
                when (val result = LocationHelper.getCurrentLocationDetailed(context)) {
                    is LocationFetchResult.Success -> {
                        pickerUserLat = result.latitude
                        pickerUserLon = result.longitude
                        pickerUserAcc = result.accuracyMeters
                        pickerTargetLat = result.latitude
                        pickerTargetLon = result.longitude
                        pickerLat = result.latitude
                        pickerLon = result.longitude
                        pickerRecenterToken++
                        val accText = if (result.accuracyMeters > 0f) {
                            " (±${result.accuracyMeters.toInt()} m)"
                        } else ""
                        if (!LocationHelper.isLikelyIndonesia(result.latitude, result.longitude)) {
                            onShowMessage("GPS terdeteksi di luar Indonesia$accText — Anda dapat menggeser peta manual")
                        } else {
                            onShowMessage("Dipusatkan ke lokasi GPS Anda$accText")
                        }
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
            }
        }

        val pickerPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { grants ->
            val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (granted) {
                centerPickerOnGps()
            } else {
                onShowMessage("Izin lokasi ditolak")
            }
        }

        Dialog(
            onDismissRequest = { showMapPicker = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    LeafletReportsMap(
                        reports = emptyList(),
                        centerLat = pickerTargetLat,
                        centerLon = pickerTargetLon,
                        zoomLevel = 16.5,
                        isSatellite = pickerSatellite,
                        recenterToken = pickerRecenterToken,
                        userLat = pickerUserLat,
                        userLon = pickerUserLon,
                        userAccuracyMeters = pickerUserAcc,
                        onCenterChanged = { lat, lon ->
                            pickerLat = lat
                            pickerLon = lon
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Exact center target dot under teardrop pin tip
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape)
                    )
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Pin Lokasi",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(y = (-22).dp)
                            .size(46.dp)
                    )

                    // Top bar overlay
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Geser Peta ke Titik Lokasi",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = TimeFormatter.formatCoordinates(pickerLat, pickerLon),
                                    style = MonoTicketStyle,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { showMapPicker = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Tutup")
                            }
                        }
                    }

                    // Layer & GPS buttons above Confirm button
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 20.dp, bottom = 84.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (pickerSatellite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLowest
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .size(44.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { pickerSatellite = !pickerSatellite }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = if (pickerSatellite) "Peta Klasik" else "Peta Satelit",
                                    tint = if (pickerSatellite) {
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
                                .clickable {
                                    val hasFine = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    val hasCoarse = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasFine || hasCoarse) {
                                        centerPickerOnGps()
                                    } else {
                                        pickerPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.MyLocation,
                                    contentDescription = "Pusatkan ke GPS",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Confirm Button
                    Button(
                        onClick = {
                            latitude = pickerLat
                            longitude = pickerLon
                            showMapPicker = false
                            scope.launch {
                                val geo = LocationHelper.reverseGeocode(context, pickerLat, pickerLon)
                                if (!geo.isFallback || placeName.isBlank()) placeName = geo.placeName
                                if (!geo.isFallback || district.isBlank()) district = geo.district
                                address = geo.address
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(20.dp)
                            .height(50.dp)
                    ) {
                        Text("Gunakan Titik Ini", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    // Success Ticket Dialog
    val ticket = createdTicket
    if (ticket != null) {
        AlertDialog(
            onDismissRequest = { createdTicket = null },
            title = {
                Text(
                    text = "Laporan Terkirim",
                    style = MaterialTheme.typography.headlineMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Terima kasih! Laporan Anda telah tersimpan dan tercatat di riwayat perangkat ini.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Kode Tiket",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = ticket.ticketCode,
                                style = MonoTicketStyle,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        createdTicket = null
                        onNavigateToTrack()
                    },
                    modifier = Modifier.testTag("ticket_dialog_track_button")
                ) {
                    Text("Lacak Laporan")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        createdTicket = null
                        placeName = ""
                        district = ""
                        notes = ""
                        capturedPhotoPath = null
                    }
                ) {
                    Text("Tutup")
                }
            }
        )
    }

    if (showLocationOffDialog) {
        AlertDialog(
            onDismissRequest = { showLocationOffDialog = false },
            title = { Text("Aktifkan Lokasi (GPS)") },
            text = {
                Text("Layanan lokasi di perangkat Anda sedang mati. Nyalakan GPS agar aplikasi bisa mendeteksi posisi Anda saat ini.")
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
                OutlinedButton(onClick = { showLocationOffDialog = false }) {
                    Text("Nanti")
                }
            }
        )
    }
}
