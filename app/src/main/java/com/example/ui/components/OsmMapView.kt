package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.SuaraApplication
import com.example.data.local.ReportEntity
import com.example.data.model.SeverityLevel
import com.example.ui.theme.LocalCivicColors
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

private val OsmStandardTileSource = object : OnlineTileSourceBase(
    "OSMStandard",
    0,
    19,
    256,
    ".png",
    arrayOf("https://tile.openstreetmap.org/")
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "$baseUrl$z/$x/$y.png"
    }
}

private val EsriSatelliteTileSource = object : OnlineTileSourceBase(
    "EsriWorldImagery",
    0,
    18,
    256,
    ".jpg",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        return "$baseUrl$z/$y/$x"
    }
}

private class LastCameraState(
    var lat: Double,
    var lon: Double,
    var zoom: Double,
    var recenterToken: Int,
    var hasAppliedInitial: Boolean = false
)

@SuppressLint("ClickableViewAccessibility")
@Composable
fun OsmReportsMap(
    reports: List<ReportEntity>,
    centerLat: Double,
    centerLon: Double,
    zoomLevel: Double = 13.5,
    isSatellite: Boolean = false,
    interactive: Boolean = true,
    showAttribution: Boolean = true,
    recenterToken: Int = 0,
    fitReportsBounds: Boolean = false,
    onMarkerClick: ((ReportEntity) -> Unit)? = null,
    onCenterChanged: ((Double, Double) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val civic = LocalCivicColors.current
    val lastCamera = remember {
        LastCameraState(
            lat = centerLat,
            lon = centerLon,
            zoom = zoomLevel,
            recenterToken = recenterToken
        )
    }
    val hasFittedBounds = remember { mutableStateOf(false) }

    val mapView = remember {
        SuaraApplication.configureOsmdroid(context.applicationContext)
        MapView(context).apply {
            setTileSource(if (isSatellite) EsriSatelliteTileSource else OsmStandardTileSource)
            setUseDataConnection(true)
            isTilesScaledToDpi = false
            minZoomLevel = 4.0
            maxZoomLevel = 19.0
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            setMultiTouchControls(interactive)
            isClickable = interactive
            isHorizontalMapRepetitionEnabled = false
            isVerticalMapRepetitionEnabled = false
            setScrollableAreaLimitLatitude(
                MapView.getTileSystem().maxLatitude,
                MapView.getTileSystem().minLatitude,
                0
            )
            overlayManager.tilesOverlay.loadingBackgroundColor = android.graphics.Color.rgb(235, 241, 237)
            overlayManager.tilesOverlay.loadingLineColor = android.graphics.Color.rgb(208, 220, 213)
            controller.setZoom(zoomLevel)
            controller.setCenter(GeoPoint(centerLat, centerLon))

            setOnTouchListener { view, event ->
                if (!interactive) {
                    true
                } else {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN,
                        MotionEvent.ACTION_MOVE,
                        MotionEvent.ACTION_POINTER_DOWN -> {
                            view.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        MotionEvent.ACTION_UP,
                        MotionEvent.ACTION_CANCEL -> {
                            view.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    false
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    DisposableEffect(mapView, onCenterChanged) {
        val listener = if (onCenterChanged != null) {
            object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean {
                    val center = mapView.mapCenter
                    onCenterChanged(center.latitude, center.longitude)
                    return false
                }

                override fun onZoom(event: ZoomEvent?): Boolean {
                    val center = mapView.mapCenter
                    onCenterChanged(center.latitude, center.longitude)
                    return false
                }
            }
        } else null

        if (listener != null) {
            mapView.addMapListener(listener)
        }
        onDispose {
            if (listener != null) {
                mapView.removeMapListener(listener)
            }
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                val desiredSource = if (isSatellite) EsriSatelliteTileSource else OsmStandardTileSource
                if (view.tileProvider.tileSource.name() != desiredSource.name()) {
                    view.setTileSource(desiredSource)
                }
                view.setMultiTouchControls(interactive)

                // Re-center only on initial layout, explicit recenterToken change,
                // or when non-interactive preview coordinates change.
                val externalTargetChanged = !interactive && (
                    kotlin.math.abs(lastCamera.lat - centerLat) > 0.0001 ||
                        kotlin.math.abs(lastCamera.lon - centerLon) > 0.0001 ||
                        kotlin.math.abs(lastCamera.zoom - zoomLevel) > 0.01
                    )
                val tokenChanged = lastCamera.recenterToken != recenterToken

                if (!lastCamera.hasAppliedInitial) {
                    lastCamera.hasAppliedInitial = true
                    lastCamera.lat = centerLat
                    lastCamera.lon = centerLon
                    lastCamera.zoom = zoomLevel
                    lastCamera.recenterToken = recenterToken
                    view.post {
                        if (fitReportsBounds && reports.size >= 2) {
                            fitMapToReportsWhenReady(view, reports) {
                                hasFittedBounds.value = true
                            }
                        } else {
                            view.controller.setZoom(zoomLevel)
                            view.controller.setCenter(GeoPoint(centerLat, centerLon))
                        }
                    }
                } else if (fitReportsBounds && !hasFittedBounds.value && reports.size >= 2) {
                    fitMapToReportsWhenReady(view, reports) {
                        hasFittedBounds.value = true
                    }
                } else if (tokenChanged || externalTargetChanged) {
                    lastCamera.lat = centerLat
                    lastCamera.lon = centerLon
                    lastCamera.zoom = zoomLevel
                    lastCamera.recenterToken = recenterToken
                    if (interactive) {
                        view.controller.animateTo(GeoPoint(centerLat, centerLon), zoomLevel, 350L)
                        onCenterChanged?.invoke(centerLat, centerLon)
                    } else {
                        view.controller.setZoom(zoomLevel)
                        view.controller.setCenter(GeoPoint(centerLat, centerLon))
                    }
                }

                // Refresh markers cleanly
                view.overlays.removeAll { it is Marker }
                reports.forEach { report ->
                    val colorInt = when (report.severityEnum) {
                        SeverityLevel.CRITICAL -> civic.severityCritical.toArgb()
                        SeverityLevel.SEVERE -> civic.severitySevere.toArgb()
                        SeverityLevel.MODERATE -> civic.severityModerate.toArgb()
                        SeverityLevel.MILD -> civic.severityMild.toArgb()
                    }
                    val marker = Marker(view).apply {
                        position = GeoPoint(report.latitude, report.longitude)
                        title = report.barrierType
                        snippet = "${report.ticketCode} • ${report.district}"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        icon = createSeverityPinDrawable(context, colorInt)
                        setOnMarkerClickListener { _, _ ->
                            onMarkerClick?.invoke(report)
                            true
                        }
                    }
                    view.overlays.add(marker)
                }
                view.invalidate()
            }
        )

        if (showAttribution) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.88f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isSatellite) "© Esri World Imagery" else "© OpenStreetMap contributors",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

private fun fitMapToReportsWhenReady(
    view: MapView,
    reports: List<ReportEntity>,
    onFitted: () -> Unit
) {
    if (fitMapToReports(view, reports)) {
        onFitted()
        return
    }
    view.addOnLayoutChangeListener(object : android.view.View.OnLayoutChangeListener {
        override fun onLayoutChange(
            v: android.view.View,
            left: Int,
            top: Int,
            right: Int,
            bottom: Int,
            oldLeft: Int,
            oldTop: Int,
            oldRight: Int,
            oldBottom: Int
        ) {
            if (right - left > 0 && bottom - top > 0) {
                v.removeOnLayoutChangeListener(this)
                v.post {
                    if (fitMapToReports(view, reports)) {
                        onFitted()
                    }
                }
            }
        }
    })
}

private fun fitMapToReports(view: MapView, reports: List<ReportEntity>): Boolean {
    if (reports.isEmpty() || view.width == 0 || view.height == 0) return false
    val minLat = reports.minOf { it.latitude }
    val maxLat = reports.maxOf { it.latitude }
    val minLon = reports.minOf { it.longitude }
    val maxLon = reports.maxOf { it.longitude }
    val latPad = ((maxLat - minLat) * 0.28).coerceAtLeast(0.008)
    val lonPad = ((maxLon - minLon) * 0.28).coerceAtLeast(0.008)
    val box = BoundingBox(
        maxLat + latPad,
        maxLon + lonPad,
        minLat - latPad,
        minLon - lonPad
    )
    return try {
        view.zoomToBoundingBox(box, false)
        if (view.zoomLevelDouble > 15.0) {
            view.controller.setZoom(15.0)
        }
        true
    } catch (_: Exception) {
        view.controller.setZoom(12.8)
        view.controller.setCenter(GeoPoint((minLat + maxLat) / 2.0, (minLon + maxLon) / 2.0))
        true
    }
}

private fun createSeverityPinDrawable(context: Context, fillColor: Int): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val widthPx = (30f * density).toInt().coerceAtLeast(30)
    val heightPx = (38f * density).toInt().coerceAtLeast(38)
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val cx = widthPx / 2f
    val circleRadius = widthPx * 0.38f
    val cy = circleRadius + 2.5f * density
    val tipY = heightPx.toFloat() - 0.5f * density

    // Soft ground shadow
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(65, 0, 0, 0)
        style = Paint.Style.FILL
    }
    canvas.drawOval(
        cx - circleRadius * 0.55f,
        tipY - 3f * density,
        cx + circleRadius * 0.55f,
        tipY + 1.5f * density,
        shadowPaint
    )

    // Teardrop outline path
    val pinPath = Path().apply {
        moveTo(cx, tipY)
        cubicTo(
            cx - circleRadius * 0.25f, tipY - circleRadius * 0.7f,
            cx - circleRadius, cy + circleRadius * 0.55f,
            cx - circleRadius, cy
        )
        cubicTo(
            cx - circleRadius, cy - circleRadius * 1.02f,
            cx + circleRadius, cy - circleRadius * 1.02f,
            cx + circleRadius, cy
        )
        cubicTo(
            cx + circleRadius, cy + circleRadius * 0.55f,
            cx + circleRadius * 0.25f, tipY - circleRadius * 0.7f,
            cx, tipY
        )
        close()
    }

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
        strokeJoin = Paint.Join.ROUND
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    canvas.drawPath(pinPath, fillPaint)
    canvas.drawPath(pinPath, borderPaint)

    val innerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, circleRadius * 0.36f, innerDotPaint)

    return BitmapDrawable(context.resources, bitmap)
}
