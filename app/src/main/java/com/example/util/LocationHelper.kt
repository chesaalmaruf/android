package com.example.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

data class LocationResultData(
    val latitude: Double,
    val longitude: Double,
    val placeName: String,
    val district: String,
    val address: String,
    val isFallback: Boolean = false
)

object LocationHelper {
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Pair<Double, Double>? {
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        return suspendCancellableCoroutine { cont ->
            val cts = CancellationTokenSource()
            cont.invokeOnCancellation { cts.cancel() }

            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                .addOnSuccessListener { location ->
                    if (location != null) {
                        cont.resume(location.latitude to location.longitude)
                    } else {
                        fusedClient.lastLocation
                            .addOnSuccessListener { last ->
                                if (last != null) {
                                    cont.resume(last.latitude to last.longitude)
                                } else {
                                    cont.resume(null)
                                }
                            }
                            .addOnFailureListener { cont.resume(null) }
                    }
                }
                .addOnFailureListener {
                    fusedClient.lastLocation
                        .addOnSuccessListener { last ->
                            if (last != null) {
                                cont.resume(last.latitude to last.longitude)
                            } else {
                                cont.resume(null)
                            }
                        }
                        .addOnFailureListener { cont.resume(null) }
                }
        }
    }

    suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): LocationResultData = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.forLanguageTag("id-ID"))
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1) { list ->
                        cont.resume(list)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1).orEmpty()
            }

            val first = addresses.firstOrNull()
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
        } catch (_: Exception) {
            // Fall through to Nominatim reverse geocoding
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
            val place = addr?.optString("road")
                ?.takeIf { it.isNotBlank() }
                ?: addr?.optString("amenity")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("neighbourhood")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("suburb")?.takeIf { it.isNotBlank() }
                ?: json.optString("name").takeIf { it.isNotBlank() }
                ?: "Lokasi Terpilih"
            val district = addr?.optString("city_district")
                ?.takeIf { it.isNotBlank() }
                ?: addr?.optString("suburb")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("village")?.takeIf { it.isNotBlank() }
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
