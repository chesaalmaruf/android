package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.SuaraApplication
import com.example.data.local.ReportEntity
import com.example.data.model.ReportStatus
import com.example.data.model.SeverityLevel
import com.example.data.model.SpaceCategory
import com.example.data.remote.RetrofitClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReportStats(
    val total: Int = 0,
    val pending: Int = 0,
    val inProgress: Int = 0,
    val resolved: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SuaraApplication
    private val repository = app.reportRepository
    private val prefs = app.preferencesRepository

    private val _systemOnline = MutableStateFlow(checkNetworkConnected(application))
    private val _simulatedOffline = prefs.isSimulatedOffline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val apiBaseUrl: StateFlow<String> = prefs.apiBaseUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BuildConfig.API_BASE_URL)

    val isOnline: StateFlow<Boolean> = combine(_systemOnline, _simulatedOffline) { sys, simOffline ->
        sys && !simOffline
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isFirstLaunch: StateFlow<Boolean?> = prefs.isFirstLaunch
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allReports: StateFlow<List<ReportEntity>> = repository.allReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myDeviceReports: StateFlow<List<ReportEntity>> = repository.myDeviceReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stats: StateFlow<ReportStats> = allReports.combine(_systemOnline) { list, _ ->
        val pendingCount = list.count { it.status == ReportStatus.PENDING.key }
        val progressCount = list.count {
            it.status == ReportStatus.VERIFIED.key || it.status == ReportStatus.IN_PROGRESS.key
        }
        val resolvedCount = list.count { it.status == ReportStatus.RESOLVED.key }
        ReportStats(
            total = list.size,
            pending = pendingCount,
            inProgress = progressCount,
            resolved = resolvedCount
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReportStats())

    private val _isSatelliteMap = MutableStateFlow(false)
    val isSatelliteMap: StateFlow<Boolean> = _isSatelliteMap.asStateFlow()

    private val _berandaSeverityFilter = MutableStateFlow("all")
    val berandaSeverityFilter: StateFlow<String> = _berandaSeverityFilter.asStateFlow()

    private val _berandaCategoryFilter = MutableStateFlow<String?>(null)
    val berandaCategoryFilter: StateFlow<String?> = _berandaCategoryFilter.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isServerConnected = MutableStateFlow(false)
    val isServerConnected: StateFlow<Boolean> = _isServerConnected.asStateFlow()

    private val _isAdminAuthenticated = MutableStateFlow(false)
    val isAdminAuthenticated: StateFlow<Boolean> = _isAdminAuthenticated.asStateFlow()

    private var adminBearerToken: String? = null

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            val url = apiBaseUrl.value
            if (url.isNotBlank() && isOnline.value) {
                val ok = repository.checkServerHealth(url)
                _isServerConnected.value = ok
                if (ok) {
                    repository.syncWithServer(url)
                }
            }
        }
        registerNetworkMonitor(application)
    }

    private fun registerNetworkMonitor(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                _systemOnline.value = true
            }

            override fun onLost(network: Network) {
                _systemOnline.value = checkNetworkConnected(context)
            }
        }
        networkCallback = callback
        try {
            cm.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        networkCallback?.let {
            try {
                cm?.unregisterNetworkCallback(it)
            } catch (_: Exception) {
            }
        }
    }

    fun observeReport(reportId: String): Flow<ReportEntity?> = repository.observeReport(reportId)

    fun completeOnboarding() {
        viewModelScope.launch {
            prefs.completeOnboarding()
        }
    }

    fun toggleNetworkSimulation() {
        viewModelScope.launch {
            val nextOffline = !_simulatedOffline.value
            prefs.setSimulatedOffline(nextOffline)
            _statusBannerMessage.value = if (nextOffline) {
                "Mode Offline aktif — menggunakan cache lokal perangkat"
            } else {
                "Kembali Online"
            }
        }
    }

    fun toggleMapLayer() {
        _isSatelliteMap.value = !_isSatelliteMap.value
    }

    fun setBerandaSeverityFilter(filter: String) {
        _berandaSeverityFilter.value = filter
    }

    fun toggleBerandaCategoryFilter(categoryKey: String) {
        _berandaCategoryFilter.value =
            if (_berandaCategoryFilter.value == categoryKey) null else categoryKey
    }

    fun syncReports() {
        viewModelScope.launch {
            if (!isOnline.value) {
                _statusBannerMessage.value = "Mode Offline: menampilkan cache tiket terakhir"
                return@launch
            }
            _isSyncing.value = true
            val url = apiBaseUrl.value
            if (url.isBlank()) {
                _isServerConnected.value = false
                _isSyncing.value = false
                _statusBannerMessage.value = "Server API belum dikonfigurasi — data tersimpan lokal"
                return@launch
            }
            val outcome = repository.syncWithServer(url)
            _isServerConnected.value = outcome.connected
            _isSyncing.value = false
            _statusBannerMessage.value = outcome.message
        }
    }

    suspend fun saveAndTestServerUrl(rawUrl: String): Pair<Boolean, String> {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) {
            prefs.setApiBaseUrl("")
            _isServerConnected.value = false
            return true to "Kembali ke mode lokal (Room)"
        }
        val normalized = RetrofitClient.normalizeAndValidateBaseUrl(trimmed)
            ?: return false to "Gunakan URL https:// yang valid (atau http://10.0.2.2 untuk emulator lokal)"

        prefs.setApiBaseUrl(normalized)
        val healthy = repository.checkServerHealth(normalized)
        _isServerConnected.value = healthy
        return if (healthy) {
            val sync = repository.syncWithServer(normalized)
            true to sync.message
        } else {
            false to "URL disimpan, namun /api/health belum merespons"
        }
    }

    fun showMessage(message: String) {
        _statusBannerMessage.value = message
    }

    fun clearBannerMessage() {
        _statusBannerMessage.value = null
    }

    suspend fun loginAdmin(username: String, password: String): String? {
        val url = apiBaseUrl.value
        val hasServer = url.isNotBlank() && isOnline.value
        if (hasServer && RetrofitClient.normalizeAndValidateBaseUrl(url) != null) {
            val res = repository.loginAdminOnServer(url, username, password)
            return res.fold(
                onSuccess = { token ->
                    adminBearerToken = token
                    _isAdminAuthenticated.value = true
                    null
                },
                onFailure = { err ->
                    "Login server gagal: ${err.message ?: "periksa kata sandi"}"
                }
            )
        }

        val validDemo = username.trim().equals("admin", ignoreCase = true) && password == "admin123"
        return if (validDemo) {
            adminBearerToken = null
            _isAdminAuthenticated.value = true
            null
        } else {
            "Kredensial lokal tidak cocok. Gunakan admin / admin123."
        }
    }

    fun logoutAdmin() {
        adminBearerToken = null
        _isAdminAuthenticated.value = false
    }

    suspend fun submitReport(
        placeName: String,
        district: String,
        address: String,
        latitude: Double,
        longitude: Double,
        spaceCategory: SpaceCategory,
        barrierType: String,
        severity: SeverityLevel,
        affectedGroups: List<String>,
        description: String,
        photoBeforePath: String?
    ): ReportEntity {
        return repository.createReport(
            placeName = placeName,
            district = district,
            address = address,
            latitude = latitude,
            longitude = longitude,
            spaceCategory = spaceCategory,
            barrierType = barrierType,
            severity = severity,
            affectedGroups = affectedGroups,
            description = description,
            photoBeforePath = photoBeforePath,
            allowRemote = isOnline.value
        )
    }

    fun updateAdminReport(
        reportId: String,
        newStatus: ReportStatus,
        adminNote: String,
        assignedTeam: String,
        photoAfterPath: String? = null
    ) {
        viewModelScope.launch {
            repository.updateAdminStatus(
                reportId = reportId,
                newStatus = newStatus,
                adminNote = adminNote,
                assignedTeam = assignedTeam,
                photoAfterPath = photoAfterPath,
                adminToken = adminBearerToken,
                allowRemote = isOnline.value && apiBaseUrl.value.isNotBlank()
            )
            _statusBannerMessage.value = "Status laporan diperbarui menjadi ${newStatus.label}"
        }
    }

    private fun checkNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
