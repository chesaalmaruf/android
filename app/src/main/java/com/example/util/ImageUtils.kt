package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageUtils {
    private const val MAX_WIDTH_PX = 1024
    private const val JPEG_QUALITY = 75

    fun createTempCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun compressAndSaveToAppStorage(context: Context, sourceUri: Uri): String? =
        withContext(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(sourceUri) ?: return@withContext null
                val original = inputStream.use { BitmapFactory.decodeStream(it) } ?: return@withContext null

                val scaled = if (original.width > MAX_WIDTH_PX) {
                    val ratio = MAX_WIDTH_PX.toFloat() / original.width.toFloat()
                    val targetHeight = (original.height * ratio).toInt().coerceAtLeast(1)
                    Bitmap.createScaledBitmap(original, MAX_WIDTH_PX, targetHeight, true)
                } else {
                    original
                }

                val reportsDir = File(context.filesDir, "reports").apply { mkdirs() }
                val destFile = File(reportsDir, "photo_${UUID.randomUUID().toString().take(8)}.jpg")
                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                }
                if (scaled !== original) {
                    scaled.recycle()
                }
                original.recycle()
                destFile.absolutePath
            } catch (_: Exception) {
                null
            }
        }

    suspend fun fileToBase64DataUrl(path: String?): String? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        if (path.startsWith("data:image/") || path.startsWith("https://")) return@withContext path
        if (path.startsWith("drawable:")) return@withContext null
        val file = File(path)
        if (!file.exists() || !file.isFile) return@withContext null
        try {
            val bytes = file.readBytes()
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$encoded"
        } catch (_: Exception) {
            null
        }
    }

    fun decodeDataUrlBytes(dataUrl: String): ByteArray? {
        val commaIdx = dataUrl.indexOf(',')
        if (commaIdx == -1 || commaIdx + 1 >= dataUrl.length) return null
        return try {
            Base64.decode(dataUrl.substring(commaIdx + 1), Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }
    }
}
