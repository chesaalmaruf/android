package com.example.data.remote

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedService: ApiService? = null

    fun normalizeAndValidateBaseUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val withSlash = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
        val parsed = withSlash.toHttpUrlOrNull() ?: return null
        val isHttps = parsed.scheme == "https"
        val isLocalEmulatorHttp = parsed.scheme == "http" &&
            (parsed.host == "10.0.2.2" || parsed.host == "localhost" || parsed.host == "127.0.0.1")
        return if (isHttps || isLocalEmulatorHttp) withSlash else null
    }

    fun getService(rawBaseUrl: String): ApiService? {
        val validUrl = normalizeAndValidateBaseUrl(rawBaseUrl) ?: return null
        val current = cachedService
        if (current != null && cachedBaseUrl == validUrl) {
            return current
        }
        synchronized(this) {
            val existing = cachedService
            if (existing != null && cachedBaseUrl == validUrl) {
                return existing
            }
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()

            val service = Retrofit.Builder()
                .baseUrl(validUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService::class.java)

            cachedBaseUrl = validUrl
            cachedService = service
            return service
        }
    }
}
