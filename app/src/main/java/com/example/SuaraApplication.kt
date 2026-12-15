package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.repository.ReportRepository
import org.osmdroid.config.Configuration

class SuaraApplication : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var preferencesRepository: UserPreferencesRepository
        private set
    lateinit var reportRepository: ReportRepository
        private set

    override fun onCreate() {
        super.onCreate()
        Configuration.getInstance().userAgentValue = packageName
        database = AppDatabase.getInstance(this)
        preferencesRepository = UserPreferencesRepository(this)
        reportRepository = ReportRepository(database.reportDao(), preferencesRepository)
    }
}
