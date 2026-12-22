package com.example

import android.app.Application
import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.ReportRepository
import org.osmdroid.config.Configuration
import java.io.File

class SuaraApplication : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var preferencesRepository: UserPreferencesRepository
        private set
    lateinit var reportRepository: ReportRepository
        private set

    override fun onCreate() {
        super.onCreate()
        configureOsmdroid(this)
        database = AppDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        reportRepository = ReportRepository(database.reportDao(), preferencesRepository)
    }

    companion object {
        fun configureOsmdroid(context: Context) {
            val prefs = context.getSharedPreferences("osmdroid_prefs", Context.MODE_PRIVATE)
            val config = Configuration.getInstance()
            config.load(context, prefs)
            config.userAgentValue = "SuaraMasyarakatKecil/1.0 (${context.packageName}; Android)"
            val baseDir = File(context.cacheDir, "osmdroid").apply { mkdirs() }
            val tileCacheDir = File(baseDir, "tiles").apply { mkdirs() }
            config.osmdroidBasePath = baseDir
            config.osmdroidTileCache = tileCacheDir
            config.tileFileSystemCacheMaxBytes = 50L * 1024L * 1024L
            config.tileFileSystemCacheTrimBytes = 40L * 1024L * 1024L
        }
    }
}
