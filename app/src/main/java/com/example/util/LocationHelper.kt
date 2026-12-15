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
import java.util.Locale
import kotlin.coroutines.resume

data class LocationResultData(
    val latitude: Double,
    val longitude: Double,
    val placeName: String,
    val district: String,
    val address: String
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
                LocationResultData(
                    latitude = latitude,
                    longitude = longitude,
                    placeName = street,
                    district = district,
                    address = fullAddress
                )
            } else {
                fallbackLocation(latitude, longitude)
            }
        } catch (_: Exception) {
            fallbackLocation(latitude, longitude)
        }
    }

    private fun fallbackLocation(lat: Double, lon: Double): LocationResultData {
        val formatted = String.format(Locale.US, "%.4f, %.4f", lat, lon)
        return LocationResultData(
            latitude = lat,
            longitude = lon,
            placeName = "Titik Peta ($formatted)",
            district = "Area Terpilih",
            address = "Koordinat $formatted"
        )
    }
}
