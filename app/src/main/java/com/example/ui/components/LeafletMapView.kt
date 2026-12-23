package com.example.ui.components

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.ReportEntity
import com.example.data.model.SeverityLevel
import com.example.ui.theme.LocalCivicColors
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

private class LeafletSyncState(
    var lat: Double,
    var lon: Double,
    var zoom: Double,
    var recenterToken: Int,
    var hasInitialized: Boolean = false,
    var lastSatellite: Boolean? = null,
    var lastReportsJson: String? = null,
    var lastUserLat: Double? = null,
    var lastUserLon: Double? = null,
    var lastUserAcc: Float? = null,
    var hasUserSynced: Boolean = false,
    var isDisposed: Boolean = false
)

@Composable
fun LeafletReportsMap(
    reports: List<ReportEntity>,
    centerLat: Double,
    centerLon: Double,
    zoomLevel: Double = 13.5,
    isSatellite: Boolean = false,
    interactive: Boolean = true,
    showAttribution: Boolean = true,
    recenterToken: Int = 0,
    fitReportsBounds: Boolean = false,
    userLat: Double? = null,
    userLon: Double? = null,
    userAccuracyMeters: Float? = null,
    onMarkerClick: ((ReportEntity) -> Unit)? = null,
    onCenterChanged: ((Double, Double) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var reloadKey by remember { mutableIntStateOf(0) }
    var rendererCrashed by remember { mutableStateOf(false) }

    if (rendererCrashed) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = "Peta perlu dimuat ulang",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        rendererCrashed = false
                        reloadKey++
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("Muat Ulang Peta")
                }
            }
        }
        return
    }

    key(reloadKey) {
        LeafletWebViewHost(
            reports = reports,
            centerLat = centerLat,
            centerLon = centerLon,
            zoomLevel = zoomLevel,
            isSatellite = isSatellite,
            interactive = interactive,
            showAttribution = showAttribution,
            recenterToken = recenterToken,
            fitReportsBounds = fitReportsBounds,
            userLat = userLat,
            userLon = userLon,
            userAccuracyMeters = userAccuracyMeters,
            onMarkerClick = onMarkerClick,
            onCenterChanged = onCenterChanged,
            onRendererCrashed = {
                if (reloadKey < 2) {
                    reloadKey++
                } else {
                    rendererCrashed = true
                }
            },
            modifier = modifier
        )
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun LeafletWebViewHost(
    reports: List<ReportEntity>,
    centerLat: Double,
    centerLon: Double,
    zoomLevel: Double,
    isSatellite: Boolean,
    interactive: Boolean,
    showAttribution: Boolean,
    recenterToken: Int,
    fitReportsBounds: Boolean,
    userLat: Double?,
    userLon: Double?,
    userAccuracyMeters: Float?,
    onMarkerClick: ((ReportEntity) -> Unit)?,
    onCenterChanged: ((Double, Double) -> Unit)?,
    onRendererCrashed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val civic = LocalCivicColors.current

    val currentReports by rememberUpdatedState(reports)
    val currentOnMarkerClick by rememberUpdatedState(onMarkerClick)
    val currentOnCenterChanged by rememberUpdatedState(onCenterChanged)
    val currentOnRendererCrashed by rememberUpdatedState(onRendererCrashed)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var isPageReady by remember { mutableStateOf(false) }
    val hasFittedBounds = remember { mutableStateOf(false) }
    val syncState = remember {
        LeafletSyncState(
            lat = centerLat,
            lon = centerLon,
            zoom = zoomLevel,
            recenterToken = recenterToken
        )
    }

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

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.rgb(235, 241, 237))
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = WebView.OVER_SCROLL_NEVER
            isFocusable = interactive
            isFocusableInTouchMode = interactive
            isClickable = interactive

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                useWideViewPort = false
                loadWithOverviewMode = false
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
            }

            addJavascriptInterface(bridge, "AndroidBridge")
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    if (!syncState.isDisposed) {
                        isPageReady = true
                    }
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    syncState.isDisposed = true
                    isPageReady = false
                    mainHandler.post {
                        try {
                            view?.stopLoading()
                            view?.removeJavascriptInterface("AndroidBridge")
                            (view?.parent as? ViewGroup)?.removeView(view)
                            view?.destroy()
                        } catch (_: Exception) {
                        }
                        currentOnRendererCrashed()
                    }
                    return true
                }
            }

            setOnTouchListener { view, event ->
                if (!interactive) {
                    false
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

            loadDataWithBaseURL(
                "https://suaramasyarakat.app/",
                buildLeafletHtml(
                    initialLat = centerLat,
                    initialLon = centerLon,
                    initialZoom = zoomLevel,
                    initialSatellite = isSatellite,
                    interactive = interactive
                ),
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            if (syncState.isDisposed) return@LifecycleEventObserver
            try {
                when (event) {
                    Lifecycle.Event.ON_RESUME -> webView.onResume()
                    Lifecycle.Event.ON_PAUSE -> webView.onPause()
                    else -> Unit
                }
            } catch (_: Exception) {
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!syncState.isDisposed) {
                syncState.isDisposed = true
                try {
                    webView.stopLoading()
                    webView.onPause()
                    webView.removeJavascriptInterface("AndroidBridge")
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    webView.removeAllViews()
                    webView.destroy()
                } catch (_: Exception) {
                }
            }
        }
    }

    val reportsJson = remember(reports, civic) {
        val arr = JSONArray()
        reports.forEach { report ->
            val color = when (report.severityEnum) {
                SeverityLevel.CRITICAL -> civic.severityCritical
                SeverityLevel.SEVERE -> civic.severitySevere
                SeverityLevel.MODERATE -> civic.severityModerate
                SeverityLevel.MILD -> civic.severityMild
            }
            arr.put(
                JSONObject().apply {
                    put("id", report.id)
                    put("lat", report.latitude)
                    put("lon", report.longitude)
                    put("color", color.toHexString())
                    put("title", report.barrierType)
                    put("snippet", "${report.ticketCode} • ${report.district}")
                }
            )
        }
        arr.toString()
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                if (!isPageReady || syncState.isDisposed) return@AndroidView

                // Push layer only when changed
                if (syncState.lastSatellite != isSatellite) {
                    syncState.lastSatellite = isSatellite
                    val layerArg = if (isSatellite) "true" else "false"
                    safeEvalJs(view, syncState, "window.setLayer && window.setLayer($layerArg);")
                }

                // Push markers only when data actually changed (prevents 60fps JS churn while panning)
                if (syncState.lastReportsJson != reportsJson) {
                    syncState.lastReportsJson = reportsJson
                    safeEvalJs(
                        view,
                        syncState,
                        "window.setReports && window.setReports(${JSONObject.quote(reportsJson)});"
                    )
                }

                // Push user location dot + accuracy ring only when changed
                if (!syncState.hasUserSynced ||
                    syncState.lastUserLat != userLat ||
                    syncState.lastUserLon != userLon ||
                    syncState.lastUserAcc != userAccuracyMeters
                ) {
                    syncState.hasUserSynced = true
                    syncState.lastUserLat = userLat
                    syncState.lastUserLon = userLon
                    syncState.lastUserAcc = userAccuracyMeters
                    if (userLat != null && userLon != null) {
                        val accVal = (userAccuracyMeters ?: 0f).coerceAtLeast(0f)
                        safeEvalJs(
                            view,
                            syncState,
                            "window.setUserLocation && window.setUserLocation($userLat, $userLon, $accVal);"
                        )
                    } else {
                        safeEvalJs(view, syncState, "window.clearUserLocation && window.clearUserLocation();")
                    }
                }

                val externalTargetChanged = !interactive && (
                    abs(syncState.lat - centerLat) > 0.0001 ||
                        abs(syncState.lon - centerLon) > 0.0001 ||
                        abs(syncState.zoom - zoomLevel) > 0.01
                    )
                val tokenChanged = syncState.recenterToken != recenterToken

                if (!syncState.hasInitialized) {
                    syncState.hasInitialized = true
                    syncState.lat = centerLat
                    syncState.lon = centerLon
                    syncState.zoom = zoomLevel
                    syncState.recenterToken = recenterToken
                    if (fitReportsBounds && reports.size >= 2) {
                        hasFittedBounds.value = true
                        safeEvalJs(view, syncState, "window.fitReports && window.fitReports();")
                    } else {
                        safeEvalJs(
                            view,
                            syncState,
                            "window.setCamera && window.setCamera($centerLat, $centerLon, $zoomLevel, false);"
                        )
                    }
                } else if (fitReportsBounds && !hasFittedBounds.value && reports.size >= 2) {
                    hasFittedBounds.value = true
                    safeEvalJs(view, syncState, "window.fitReports && window.fitReports();")
                } else if (tokenChanged || externalTargetChanged) {
                    syncState.lat = centerLat
                    syncState.lon = centerLon
                    syncState.zoom = zoomLevel
                    syncState.recenterToken = recenterToken
                    // Use instant jump when picking coordinates so mid-flight frames cannot overwrite target
                    val animate = if (interactive && currentOnCenterChanged == null) "true" else "false"
                    safeEvalJs(
                        view,
                        syncState,
                        "window.setCamera && window.setCamera($centerLat, $centerLon, $zoomLevel, $animate);"
                    )
                    if (interactive) {
                        currentOnCenterChanged?.invoke(centerLat, centerLon)
                    }
                }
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

private fun safeEvalJs(view: WebView, state: LeafletSyncState, script: String) {
    if (state.isDisposed) return
    try {
        view.evaluateJavascript(script, null)
    } catch (_: Exception) {
    }
}

private fun Color.toHexString(): String {
    val rgb = toArgb() and 0xFFFFFF
    return String.format("#%06X", rgb)
}

private fun buildLeafletHtml(
    initialLat: Double,
    initialLon: Double,
    initialZoom: Double,
    initialSatellite: Boolean,
    interactive: Boolean
): String {
    val pointerRule = if (interactive) "auto" else "none"
    val interactiveBool = if (interactive) "true" else "false"
    val satBool = if (initialSatellite) "true" else "false"

    return """
<!DOCTYPE html>
<html lang="id">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
<style>
  html, body, #map {
    width: 100%;
    height: 100%;
    margin: 0;
    padding: 0;
    overflow: hidden;
    background: #ebf1ed;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  }
  #map {
    pointer-events: $pointerRule;
  }
  .leaflet-container {
    background: #ebf1ed;
  }
  .civic-pin-wrapper {
    background: transparent;
    border: none;
  }
  .user-dot-outer {
    width: 22px;
    height: 22px;
    border-radius: 50%;
    background: rgba(25, 118, 210, 0.22);
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .user-dot-inner {
    width: 11px;
    height: 11px;
    border-radius: 50%;
    background: #1976D2;
    border: 2.2px solid #FFFFFF;
    box-shadow: 0 1px 4px rgba(0,0,0,0.35);
  }
  .leaflet-control-attribution {
    display: none;
  }
  #map-fallback {
    display: none;
    position: absolute;
    inset: 0;
    align-items: center;
    justify-content: center;
    text-align: center;
    padding: 16px;
    color: #3f4944;
    font-size: 13px;
    background: #ebf1ed;
  }
</style>
</head>
<body>
<div id="map"></div>
<div id="map-fallback">Memuat peta... pastikan perangkat terhubung ke internet.</div>
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<script>
(function() {
  if (typeof L === 'undefined') {
    document.getElementById('map-fallback').style.display = 'flex';
    return;
  }

  var interactive = $interactiveBool;
  var map = L.map('map', {
    center: [$initialLat, $initialLon],
    zoom: $initialZoom,
    minZoom: 4,
    maxZoom: 19,
    zoomControl: false,
    attributionControl: false,
    fadeAnimation: false,
    zoomAnimation: interactive,
    dragging: interactive,
    touchZoom: interactive,
    doubleClickZoom: interactive,
    scrollWheelZoom: interactive,
    boxZoom: interactive,
    keyboard: interactive,
    tap: interactive
  });

  var classicUrls = [
    'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
    'https://{s}.tile.openstreetmap.fr/hot/{z}/{x}/{y}.png',
    'https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png'
  ];
  var classicIndex = 0;
  var classicLoaded = 0;
  var classicErrors = 0;
  var isSatellite = $satBool;

  function makeClassicLayer(idx) {
    var layer = L.tileLayer(classicUrls[idx], {
      maxZoom: idx === 2 ? 17 : 19,
      detectRetina: false,
      keepBuffer: 1
    });
    layer.on('tileload', function() {
      classicLoaded++;
    });
    layer.on('tileerror', function() {
      classicErrors++;
      if (!isSatellite && classicLoaded === 0 && classicErrors >= 3 && classicIndex < classicUrls.length - 1) {
        classicIndex++;
        classicErrors = 0;
        var nextLayer = makeClassicLayer(classicIndex);
        if (currentBase) map.removeLayer(currentBase);
        classicLayer = nextLayer;
        currentBase = classicLayer.addTo(map);
      }
    });
    return layer;
  }

  var classicLayer = makeClassicLayer(0);
  var satelliteLayer = L.tileLayer(
    'https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}',
    {
      maxZoom: 18,
      detectRetina: false,
      keepBuffer: 1
    }
  );

  var currentBase = (isSatellite ? satelliteLayer : classicLayer).addTo(map);
  var markersGroup = L.layerGroup().addTo(map);
  var userLocationMarker = null;
  var userAccuracyCircle = null;
  var lastLatLngs = [];

  window.setUserLocation = function(lat, lon, acc) {
    if (isNaN(lat) || isNaN(lon)) return;
    if (!userLocationMarker) {
      var icon = L.divIcon({
        className: 'civic-pin-wrapper',
        html: '<div class="user-dot-outer"><div class="user-dot-inner"></div></div>',
        iconSize: [22, 22],
        iconAnchor: [11, 11]
      });
      userLocationMarker = L.marker([lat, lon], { icon: icon, interactive: false, zIndexOffset: 1000 }).addTo(map);
    } else {
      userLocationMarker.setLatLng([lat, lon]);
    }
    var radius = Number(acc);
    if (!isNaN(radius) && radius > 5) {
      var clamped = Math.min(radius, 5000);
      if (!userAccuracyCircle) {
        userAccuracyCircle = L.circle([lat, lon], {
          radius: clamped,
          color: '#1976D2',
          weight: 1,
          opacity: 0.45,
          fillColor: '#1976D2',
          fillOpacity: 0.12,
          interactive: false
        }).addTo(map);
      } else {
        userAccuracyCircle.setLatLng([lat, lon]).setRadius(clamped);
      }
    } else if (userAccuracyCircle) {
      map.removeLayer(userAccuracyCircle);
      userAccuracyCircle = null;
    }
  };

  window.clearUserLocation = function() {
    if (userLocationMarker) {
      map.removeLayer(userLocationMarker);
      userLocationMarker = null;
    }
    if (userAccuracyCircle) {
      map.removeLayer(userAccuracyCircle);
      userAccuracyCircle = null;
    }
  };

  function createPinIcon(hexColor) {
    var safeColor = /^#[0-9A-Fa-f]{6}$/.test(hexColor) ? hexColor : '#00543D';
    var svg = '<svg xmlns="http://www.w3.org/2000/svg" width="30" height="38" viewBox="0 0 30 38">' +
      '<ellipse cx="15" cy="36" rx="7" ry="2.2" fill="rgba(0,0,0,0.24)" />' +
      '<path d="M15 36.5C15 36.5 4 22.8 4 14C4 7.4 8.9 2 15 2C21.1 2 26 7.4 26 14C26 22.8 15 36.5 15 36.5Z" ' +
      'fill="' + safeColor + '" stroke="#FFFFFF" stroke-width="2.4" stroke-linejoin="round" />' +
      '<circle cx="15" cy="14" r="4.6" fill="#FFFFFF" />' +
      '</svg>';
    return L.divIcon({
      className: 'civic-pin-wrapper',
      html: svg,
      iconSize: [30, 38],
      iconAnchor: [15, 37]
    });
  }

  window.setLayer = function(sat) {
    if (Boolean(sat) === isSatellite) return;
    isSatellite = Boolean(sat);
    if (currentBase) map.removeLayer(currentBase);
    currentBase = (isSatellite ? satelliteLayer : classicLayer).addTo(map);
  };

  window.setReports = function(jsonStr) {
    try {
      var list = JSON.parse(jsonStr);
      markersGroup.clearLayers();
      lastLatLngs = [];
      for (var i = 0; i < list.length; i++) {
        (function(item) {
          var lat = Number(item.lat);
          var lon = Number(item.lon);
          if (isNaN(lat) || isNaN(lon)) return;
          lastLatLngs.push([lat, lon]);
          var m = L.marker([lat, lon], {
            icon: createPinIcon(item.color),
            interactive: interactive
          });
          if (interactive) {
            m.on('click', function() {
              if (window.AndroidBridge && window.AndroidBridge.onMarkerClick) {
                window.AndroidBridge.onMarkerClick(String(item.id));
              }
            });
          }
          m.addTo(markersGroup);
        })(list[i]);
      }
    } catch (e) {}
  };

  window.fitReports = function() {
    map.invalidateSize(false);
    if (lastLatLngs.length >= 2) {
      var bounds = L.latLngBounds(lastLatLngs);
      map.fitBounds(bounds, { padding: [36, 36], maxZoom: 15, animate: false });
    } else if (lastLatLngs.length === 1) {
      map.setView(lastLatLngs[0], 15, { animate: false });
    }
  };

  window.setCamera = function(lat, lon, zoom, animate) {
    map.invalidateSize(false);
    if (animate) {
      map.flyTo([lat, lon], zoom, { duration: 0.35 });
    } else {
      map.setView([lat, lon], zoom, { animate: false });
    }
  };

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

  setTimeout(function() { map.invalidateSize(false); }, 150);
  setTimeout(function() { map.invalidateSize(false); }, 450);
})();
</script>
</body>
</html>
    """.trimIndent()
}
