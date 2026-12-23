package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.abs

data class LocationResultData(
    val latitude: Double,
    val longitude: Double,
    val placeName: String,
    val district: String,
    val address: String,
    val isFallback: Boolean = false
)

sealed class LocationFetchResult {
    data class Success(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Float = 0f,
        val isStale: Boolean = false
    ) : LocationFetchResult()
    data object PermissionMissing : LocationFetchResult()
    data object LocationDisabled : LocationFetchResult()
    data class Unavailable(val reason: String) : LocationFetchResult()
}

object LocationHelper {
    private const val MAX_GOOD_ACCURACY_METERS = 500f
    private const val MAX_FRESH_AGE_MILLIS = 10 * 60 * 1000L

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun hasFineLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isLocationServiceEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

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

    fun openLocationSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun isUsableLocation(loc: Location?): Boolean {
        if (loc == null) return false
        return isValidCoordinate(loc.latitude, loc.longitude)
    }

    private fun pickBestLocation(candidates: List<Location>): Location? {
        val valid = candidates.filter { isUsableLocation(it) }
        if (valid.isEmpty()) return null
        val now = System.currentTimeMillis()
        // Prefer fresh fixes (<10 min) with decent accuracy (<500m), then sort by accuracy & recency
        val freshAndAccurate = valid.filter { loc ->
            val age = now - loc.time
            val acc = if (loc.hasAccuracy()) loc.accuracy else 999f
            age in 0..MAX_FRESH_AGE_MILLIS && acc <= MAX_GOOD_ACCURACY_METERS
        }
        if (freshAndAccurate.isNotEmpty()) {
            return freshAndAccurate.minByOrNull { loc ->
                if (loc.hasAccuracy()) loc.accuracy else 999f
            }
        }
        val fresh = valid.filter { loc -> (now - loc.time) in 0..MAX_FRESH_AGE_MILLIS }
        if (fresh.isNotEmpty()) {
            return fresh.minByOrNull { loc ->
                if (loc.hasAccuracy()) loc.accuracy else 999f
            }
        }
        return valid.maxByOrNull { it.time }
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

        // 1) Try fresh live fix via Google Play Services FusedLocationProviderClient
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

        // 2) If fine priority timed out indoors, try balanced/network priority
        if (hasFine) {
            val fusedBalanced = tryFusedCurrentLocation(
                context,
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                timeoutMs = 5000L
            )
            if (isUsableLocation(fusedBalanced)) {
                val acc = if (fusedBalanced!!.hasAccuracy()) fusedBalanced.accuracy else 0f
                return LocationFetchResult.Success(fusedBalanced.latitude, fusedBalanced.longitude, acc, isStale = false)
            }
        }

        // 3) Fallback to fresh live fix from platform LocationManager (works even without Play Services)
        val lmCurrent = tryLocationManagerCurrent(context, hasFine, timeoutMs = 6000L)
        if (isUsableLocation(lmCurrent)) {
            val acc = if (lmCurrent!!.hasAccuracy()) lmCurrent.accuracy else 0f
            return LocationFetchResult.Success(lmCurrent.latitude, lmCurrent.longitude, acc, isStale = false)
        }

        // 4) Gather all cached fixes and pick the freshest + most accurate valid one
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

    @SuppressLint("MissingPermission")
    private suspend fun tryFusedCurrentLocation(
        context: Context,
        priority: Int,
        timeoutMs: Long
    ): Location? = withTimeoutOrNull(timeoutMs) {
        try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val request = CurrentLocationRequest.Builder()
                .setPriority(priority)
                .setMaxUpdateAgeMillis(15_000L)
                .setDurationMillis(timeoutMs)
                .build()
            suspendCancellableCoroutine { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                try {
                    fusedClient.getCurrentLocation(request, cts.token)
                        .addOnSuccessListener { location ->
                            if (cont.isActive) cont.resume(location)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun tryFusedLastLocation(context: Context): Location? = withTimeoutOrNull(3000L) {
        try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            suspendCancellableCoroutine { cont ->
                try {
                    fusedClient.lastLocation
                        .addOnSuccessListener { location ->
                            if (cont.isActive) cont.resume(location)
                        }
                        .addOnFailureListener {
                            if (cont.isActive) cont.resume(null)
                        }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun tryLocationManagerCurrent(
        context: Context,
        hasFine: Boolean,
        timeoutMs: Long
    ): Location? = withTimeoutOrNull(timeoutMs) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@withTimeoutOrNull null
        try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return@withTimeoutOrNull null
            val provider = when {
                hasFine && lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER) -> LocationManager.PASSIVE_PROVIDER
                else -> return@withTimeoutOrNull null
            }
            suspendCancellableCoroutine { cont ->
                val cancelSignal = android.os.CancellationSignal()
                cont.invokeOnCancellation { cancelSignal.cancel() }
                try {
                    lm.getCurrentLocation(
                        provider,
                        cancelSignal,
                        ContextCompat.getMainExecutor(context)
                    ) { location ->
                        if (cont.isActive) cont.resume(location)
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun getAllLocationManagerLastKnown(context: Context, hasFine: Boolean): List<Location> {
        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return emptyList()
            val providers = buildList {
                if (hasFine) add(LocationManager.GPS_PROVIDER)
                add(LocationManager.NETWORK_PROVIDER)
                add(LocationManager.PASSIVE_PROVIDER)
            }
            providers.mapNotNull { provider ->
                try {
                    lm.getLastKnownLocation(provider)
                } catch (_: Exception) {
                    null
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): LocationResultData = withContext(Dispatchers.IO) {
        if (!isValidCoordinate(latitude, longitude)) {
            return@withContext fallbackLocation(latitude, longitude)
        }
        val geocoderList = withTimeoutOrNull(5000L) {
            try {
                val geocoder = Geocoder(context, Locale.forLanguageTag("id-ID"))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine<List<Address>> { cont ->
                        try {
                            geocoder.getFromLocation(
                                latitude,
                                longitude,
                                1,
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
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1).orEmpty()
                }
            } catch (_: Exception) {
                emptyList()
            }
        }.orEmpty()

        val first = geocoderList.firstOrNull()
        if (first != null) {
            val street = first.thoroughfare ?: first.featureName ?: "Lokasi Terpilih"
            val district = first.subLocality ?: first.locality ?: "Pusat Kota"
            val fullAddress = first.getAddressLine(0) ?: "$street, $district"
            return@withContext LocationResultData(
                latitude = latitude,
                longitude = longitude,
                placeName = street,
                district = district,
                address = fullAddress
            )
        }

        reverseGeocodeNominatim(context, latitude, longitude) ?: fallbackLocation(latitude, longitude)
    }

    private fun reverseGeocodeNominatim(
        context: Context,
        latitude: Double,
        longitude: Double
    ): LocationResultData? {
        var conn: HttpURLConnection? = null
        return try {
            val urlStr = String.format(
                Locale.US,
                "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1&accept-language=id",
                latitude,
                longitude
            )
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "SuaraMasyarakatKecil/1.0 (${context.packageName}; Android)")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val displayName = json.optString("display_name")
            val addr = json.optJSONObject("address")
            val place = addr?.optString("road")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("amenity")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("neighbourhood")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("quarter")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("hamlet")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("suburb")?.takeIf { it.isNotBlank() }
                ?: json.optString("name").takeIf { it.isNotBlank() }
                ?: "Lokasi Terpilih"
            val district = addr?.optString("city_district")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("suburb")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("village")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("town")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("county")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("city")?.takeIf { it.isNotBlank() }
                ?: "Area Terpilih"
            LocationResultData(
                latitude = latitude,
                longitude = longitude,
                placeName = place,
                district = district,
                address = displayName.ifBlank { "$place, $district" }
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun fallbackLocation(lat: Double, lon: Double): LocationResultData {
        val formatted = String.format(Locale.US, "%.5f, %.5f", lat, lon)
        return LocationResultData(
            latitude = lat,
            longitude = lon,
            placeName = "Titik Peta ($formatted)",
            district = "Area Terpilih",
            address = "Koordinat $formatted",
            isFallback = true
        )
    }
}
