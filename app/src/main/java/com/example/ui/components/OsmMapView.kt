package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.ReportEntity
import com.example.data.model.SeverityLevel
import com.example.ui.theme.LocalCivicColors
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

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

@Composable
fun OsmReportsMap(
    reports: List<ReportEntity>,
    centerLat: Double,
    centerLon: Double,
    zoomLevel: Double = 13.5,
    isSatellite: Boolean = false,
    interactive: Boolean = true,
    onMarkerClick: ((ReportEntity) -> Unit)? = null,
    onCenterChanged: ((Double, Double) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val civic = LocalCivicColors.current

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(interactive)
            isClickable = interactive
            controller.setZoom(zoomLevel)
            controller.setCenter(GeoPoint(centerLat, centerLon))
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

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { view ->
            val desiredSource = if (isSatellite) EsriSatelliteTileSource else TileSourceFactory.MAPNIK
            if (view.tileProvider.tileSource.name() != desiredSource.name()) {
                view.setTileSource(desiredSource)
            }
            view.setMultiTouchControls(interactive)

            val currentCenter = view.mapCenter
            val distLat = kotlin.math.abs(currentCenter.latitude - centerLat)
            val distLon = kotlin.math.abs(currentCenter.longitude - centerLon)
            if (distLat > 0.0005 || distLon > 0.0005) {
                view.controller.animateTo(GeoPoint(centerLat, centerLon))
            }

            view.overlays.clear()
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
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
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
}

private fun createSeverityPinDrawable(context: Context, fillColor: Int): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (28f * density).toInt().coerceAtLeast(24)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = sizePx / 2f
    val cy = sizePx / 2f
    val radius = sizePx * 0.40f

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius + (2.5f * density), borderPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = fillColor
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius, fillPaint)

    val innerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius * 0.35f, innerDotPaint)

    return BitmapDrawable(context.resources, bitmap)
}
