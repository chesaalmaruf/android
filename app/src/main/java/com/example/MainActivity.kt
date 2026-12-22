package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.components.CivicTopAppBar
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdminLoginDialog
import com.example.ui.screens.AdminTab
import com.example.ui.screens.BerandaScreen
import com.example.ui.screens.BuatLaporanScreen
import com.example.ui.screens.InformasiAwalScreen
import com.example.ui.screens.LacakLaporanScreen
import com.example.ui.screens.ReportDetailScreen
import com.example.ui.theme.SuaraMasyarakatTheme
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
object OnboardingRoute

@Serializable
object BerandaRoute

@Serializable
object BuatLaporanRoute

@Serializable
object LacakLaporanRoute

@Serializable
data class ReportDetailRoute(val reportId: String)

@Serializable
object AdminRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SuaraMasyarakatTheme {
                SuaraApp()
            }
        }
    }
}

@Composable
fun SuaraApp(viewModel: MainViewModel = viewModel()) {
    val isFirstLaunch by viewModel.isFirstLaunch.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val apiBaseUrl by viewModel.apiBaseUrl.collectAsStateWithLifecycle()
    val isServerConnected by viewModel.isServerConnected.collectAsStateWithLifecycle()
    val allReports by viewModel.allReports.collectAsStateWithLifecycle()
    val myDeviceReports by viewModel.myDeviceReports.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val isSatelliteMap by viewModel.isSatelliteMap.collectAsStateWithLifecycle()
    val berandaSeverityFilter by viewModel.berandaSeverityFilter.collectAsStateWithLifecycle()
    val berandaCategoryFilter by viewModel.berandaCategoryFilter.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isAdminAuthenticated by viewModel.isAdminAuthenticated.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()

    if (isFirstLaunch == null) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAdminLoginDialog by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    var activeAdminTab by remember { mutableStateOf(AdminTab.INBOX) }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessage()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val isOnboarding = currentDestination?.hasRoute<OnboardingRoute>() == true
    val isBeranda = currentDestination?.hasRoute<BerandaRoute>() == true
    val isBuatLaporan = currentDestination?.hasRoute<BuatLaporanRoute>() == true
    val isLacakLaporan = currentDestination?.hasRoute<LacakLaporanRoute>() == true
    val isDetail = currentDestination?.hasRoute<ReportDetailRoute>() == true
    val isAdminScreen = currentDestination?.hasRoute<AdminRoute>() == true

    val showCitizenBottomNav = isBeranda || isBuatLaporan || isLacakLaporan
    val showFab = isBeranda || isLacakLaporan

    val startDestination: Any = if (isFirstLaunch == true) OnboardingRoute else BerandaRoute

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (!isOnboarding) {
                Box(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                    CivicTopAppBar(
                        title = if (isAdminScreen) {
                            stringResource(R.string.header_admin_title)
                        } else {
                            stringResource(R.string.header_brand_title)
                        },
                        isOnline = isOnline,
                        onToggleOnline = { viewModel.toggleNetworkSimulation() },
                        isServerConnected = isServerConnected,
                        onServerClick = if (isDetail) null else {
                            { showServerDialog = true }
                        },
                        isAdminMode = isAdminScreen,
                        onAdminClick = if (isDetail) {
                            null
                        } else {
                            {
                                if (isAdminScreen) {
                                    viewModel.logoutAdmin()
                                    navController.navigate(BerandaRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            inclusive = false
                                        }
                                        launchSingleTop = true
                                    }
                                } else if (isAdminAuthenticated) {
                                    navController.navigate(AdminRoute) {
                                        launchSingleTop = true
                                    }
                                } else {
                                    showAdminLoginDialog = true
                                }
                            }
                        },
                        onBackClick = if (isDetail) {
                            { navController.popBackStack() }
                        } else null
                    )
                }
            }
        },
        floatingActionButton = {
            if (showFab) {
                ExtendedFloatingActionButton(
                    onClick = {
                        navController.navigate(BuatLaporanRoute) {
                            popUpTo(BerandaRoute) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = {
                        Icon(
                            imageVector = Icons.Default.AddLocationAlt,
                            contentDescription = null
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.nav_create),
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    modifier = Modifier.testTag("fab_buat_laporan")
                )
            }
        },
        bottomBar = {
            if (showCitizenBottomNav) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = isBeranda,
                        onClick = {
                            navController.navigate(BerandaRoute) {
                                popUpTo(BerandaRoute) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (isBeranda) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = stringResource(R.string.nav_home)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_home)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.testTag("nav_beranda")
                    )

                    NavigationBarItem(
                        selected = isBuatLaporan,
                        onClick = {
                            navController.navigate(BuatLaporanRoute) {
                                popUpTo(BerandaRoute) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (isBuatLaporan) Icons.Filled.AddLocationAlt else Icons.Outlined.AddLocationAlt,
                                contentDescription = stringResource(R.string.nav_create)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_create)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.testTag("nav_buat_laporan")
                    )

                    NavigationBarItem(
                        selected = isLacakLaporan,
                        onClick = {
                            navController.navigate(LacakLaporanRoute) {
                                popUpTo(BerandaRoute) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = if (isLacakLaporan) Icons.Filled.AssignmentTurnedIn else Icons.Outlined.AssignmentTurnedIn,
                                contentDescription = stringResource(R.string.nav_track)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_track)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.testTag("nav_lacak_laporan")
                    )
                }
            } else if (isAdminScreen) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = activeAdminTab == AdminTab.INBOX,
                        onClick = { activeAdminTab = AdminTab.INBOX },
                        icon = {
                            Icon(
                                imageVector = if (activeAdminTab == AdminTab.INBOX) Icons.Filled.Inbox else Icons.Outlined.Inbox,
                                contentDescription = stringResource(R.string.nav_admin_inbox)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_admin_inbox)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.testTag("admin_nav_inbox")
                    )

                    NavigationBarItem(
                        selected = activeAdminTab == AdminTab.MAP,
                        onClick = { activeAdminTab = AdminTab.MAP },
                        icon = {
                            Icon(
                                imageVector = if (activeAdminTab == AdminTab.MAP) Icons.Filled.Map else Icons.Outlined.Map,
                                contentDescription = stringResource(R.string.nav_admin_map)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_admin_map)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.testTag("admin_nav_map")
                    )

                    NavigationBarItem(
                        selected = activeAdminTab == AdminTab.RECAP,
                        onClick = { activeAdminTab = AdminTab.RECAP },
                        icon = {
                            Icon(
                                imageVector = if (activeAdminTab == AdminTab.RECAP) Icons.Filled.Analytics else Icons.Outlined.Analytics,
                                contentDescription = stringResource(R.string.nav_admin_recap)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_admin_recap)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier.testTag("admin_nav_recap")
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = if (isOnboarding) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            }
        ) {
            composable<OnboardingRoute> {
                InformasiAwalScreen(
                    onEnterApp = {
                        viewModel.completeOnboarding()
                        navController.navigate(BerandaRoute) {
                            popUpTo<OnboardingRoute> { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable<BerandaRoute> {
                BerandaScreen(
                    reports = allReports,
                    stats = stats,
                    severityFilter = berandaSeverityFilter,
                    categoryFilter = berandaCategoryFilter,
                    isSatelliteMap = isSatelliteMap,
                    onSeverityFilterChange = { viewModel.setBerandaSeverityFilter(it) },
                    onCategoryFilterToggle = { viewModel.toggleBerandaCategoryFilter(it) },
                    onToggleMapLayer = { viewModel.toggleMapLayer() },
                    onReportClick = { reportId ->
                        navController.navigate(ReportDetailRoute(reportId))
                    },
                    onShowMessage = { msg -> viewModel.showMessage(msg) }
                )
            }

            composable<BuatLaporanRoute> {
                BuatLaporanScreen(
                    onSubmitReport = { place, dist, addr, lat, lon, cat, barrier, sev, groups, desc, photo ->
                        viewModel.submitReport(
                            placeName = place,
                            district = dist,
                            address = addr,
                            latitude = lat,
                            longitude = lon,
                            spaceCategory = cat,
                            barrierType = barrier,
                            severity = sev,
                            affectedGroups = groups,
                            description = desc,
                            photoBeforePath = photo
                        )
                    },
                    onNavigateToTrack = {
                        navController.navigate(LacakLaporanRoute) {
                            popUpTo(BerandaRoute) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onShowMessage = { msg -> viewModel.showMessage(msg) }
                )
            }

            composable<LacakLaporanRoute> {
                LacakLaporanScreen(
                    reports = myDeviceReports,
                    isSyncing = isSyncing,
                    onSyncClick = { viewModel.syncReports() },
                    onReportClick = { reportId ->
                        navController.navigate(ReportDetailRoute(reportId))
                    }
                )
            }

            composable<ReportDetailRoute> { backStackEntry ->
                val route: ReportDetailRoute = backStackEntry.toRoute()
                val report by viewModel.observeReport(route.reportId)
                    .collectAsStateWithLifecycle(initialValue = null)
                ReportDetailScreen(report = report)
            }

            composable<AdminRoute> {
                AdminDashboardScreen(
                    activeTab = activeAdminTab,
                    reports = allReports,
                    stats = stats,
                    isSatelliteMap = isSatelliteMap,
                    onToggleMapLayer = { viewModel.toggleMapLayer() },
                    onUpdateReport = { id, status, note, team, afterPhoto ->
                        viewModel.updateAdminReport(id, status, note, team, afterPhoto)
                    },
                    onReportClick = { reportId ->
                        navController.navigate(ReportDetailRoute(reportId))
                    }
                )
            }
        }
    }

    if (showAdminLoginDialog) {
        AdminLoginDialog(
            hasRemoteServer = apiBaseUrl.isNotBlank() && isOnline,
            onDismiss = { showAdminLoginDialog = false },
            onLogin = { user, pass ->
                val err = viewModel.loginAdmin(user, pass)
                if (err == null) {
                    showAdminLoginDialog = false
                    activeAdminTab = AdminTab.INBOX
                    navController.navigate(AdminRoute) {
                        launchSingleTop = true
                    }
                }
                err
            }
        )
    }

    if (showServerDialog) {
        ServerConfigDialog(
            currentUrl = apiBaseUrl,
            isServerConnected = isServerConnected,
            onDismiss = { showServerDialog = false },
            onSaveAndTest = { url -> viewModel.saveAndTestServerUrl(url) }
        )
    }
}

@Composable
private fun ServerConfigDialog(
    currentUrl: String,
    isServerConnected: Boolean,
    onDismiss: () -> Unit,
    onSaveAndTest: suspend (String) -> Pair<Boolean, String>
) {
    val scope = rememberCoroutineScope()
    var urlInput by remember(currentUrl) { mutableStateOf(currentUrl) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Koneksi REST API MongoDB",
                style = MaterialTheme.typography.headlineMedium
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isServerConnected) {
                        "Status: Terhubung ke server MongoDB Atlas."
                    } else {
                        "Status: Mode Lokal (Room). Masukkan URL HTTPS server backend Anda (dari folder backend/) untuk sinkronisasi ke MongoDB Atlas."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        feedback = null
                    },
                    label = { Text("URL Base REST API") },
                    placeholder = { Text("https://nama-server-anda.onrender.com") },
                    singleLine = true,
                    enabled = !isTesting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("server_url_input")
                )
                if (feedback != null) {
                    Text(
                        text = feedback!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isTesting,
                onClick = {
                    scope.launch {
                        isTesting = true
                        val (ok, msg) = onSaveAndTest(urlInput)
                        feedback = msg
                        isTesting = false
                        if (ok && urlInput.isNotBlank()) {
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("server_url_save_test")
            ) {
                Text(if (isTesting) "Menguji..." else "Simpan & Uji")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
