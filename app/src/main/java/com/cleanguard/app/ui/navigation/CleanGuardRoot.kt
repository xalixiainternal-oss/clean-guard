package com.cleanguard.app.ui.navigation

import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cleanguard.app.ui.motion.LocalMotion
import com.cleanguard.app.ui.motion.tweenSpec
import com.cleanguard.app.ui.components.NeoBottomBar
import com.cleanguard.app.ui.components.NeoNavItem
import com.cleanguard.app.ui.components.NeoSnackbarHost
import com.cleanguard.app.ui.screens.about.AboutScreen
import com.cleanguard.app.ui.screens.adblock.*
import com.cleanguard.app.ui.screens.cleaner.CleanerScreen
import com.cleanguard.app.ui.screens.duplicates.DuplicatesScreen
import com.cleanguard.app.ui.screens.large.LargeFilesScreen
import com.cleanguard.app.ui.screens.analysis.AnalysisScreen
import com.cleanguard.app.ui.screens.apps.AppsScreen
import com.cleanguard.app.ui.screens.social.SocialScreen
import com.cleanguard.app.ui.screens.schedule.ScheduleScreen
import com.cleanguard.app.ui.screens.quarantine.QuarantineScreen
import com.cleanguard.app.ui.screens.home.HomeScreen
import com.cleanguard.app.ui.screens.settings.*
import com.cleanguard.app.ui.screens.tools.*
import com.cleanguard.app.ui.theme.LocalNeoColors
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val CLEANER = "cleaner"
    const val ADBLOCK = "adblock"
    const val ABOUT = "about"
    const val DUPLICATES = "duplicates"
    const val LARGE = "large"
    const val ANALYSIS = "analysis"
    const val APPS = "apps"
    const val SOCIAL = "social"
    const val SCHEDULE = "schedule"
    const val QUARANTINE = "quarantine"
    const val AD_APPS = "adblock/apps"
    const val AD_WHITELIST = "adblock/whitelist"
    const val AD_UPDATE = "adblock/update"
    const val AD_LOG = "adblock/log"
    const val AD_LISTS = "adblock/lists"
    const val AD_SCHEDULE = "adblock/schedule"
    const val AD_ABOUT = "adblock/about"
    const val HEALTH = "tools/health"
    const val JUNK_PHOTOS = "tools/photos"
    const val COMPRESS = "tools/compress"
    const val METADATA = "tools/metadata"
    const val VAULT = "tools/vault"
    const val EXPLORER = "tools/explorer"
    const val FINDER = "tools/finder"
    const val T_BACKUP = "tools/backup"
    const val T_HISTORY = "tools/history"
    const val T_DEVICE = "tools/device"
    const val T_BATTERY = "tools/battery"
    const val T_NOISY = "tools/noisy"
    const val T_SUSPICIOUS = "tools/suspicious"
    const val T_AUDIT = "tools/audit"
    const val T_DATA = "tools/data"
    const val SETTINGS = "settings"
    const val PRIVACY = "about/privacy"
    const val FAQ = "about/faq"
}

private val EmphasizedDecelerate = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedAccelerate = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
private val tabRoutes = setOf(Routes.HOME, Routes.CLEANER, Routes.ADBLOCK, Routes.ABOUT)
private fun isTabMove(from: String?, to: String?) = from in tabRoutes && to in tabRoutes

private val tabs = listOf(
    NeoNavItem(Routes.HOME, "Beranda", Icons.Outlined.Home),
    NeoNavItem(Routes.CLEANER, "Pembersih", Icons.Outlined.CleaningServices),
    NeoNavItem(Routes.ADBLOCK, "Blokir Iklan", Icons.Outlined.Block),
    NeoNavItem(Routes.ABOUT, "Tentang", Icons.Outlined.Info),
)

@Composable
fun CleanGuardRoot(startRoute: String? = null) {
    val c = LocalNeoColors.current
    val nav = rememberNavController()
    // Hanya tujuan shortcut yang dikenal; nilai lain dari intent diabaikan.
    LaunchedEffect(startRoute) {
        if (startRoute in setOf(Routes.CLEANER, Routes.ADBLOCK, Routes.FINDER)) nav.navigate(startRoute!!)
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val message: (String) -> Unit = { msg ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = c.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { NeoSnackbarHost(snackbar) },
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NeoBottomBar(tabs, route, onSelect = { target ->
                    nav.navigate(target) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                })
            }
        },
    ) { inner ->
        val motion = LocalMotion.current
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(inner),
            // Pindah antar-tab: hanya pudar singkat (tanpa geser) supaya ringan. Layar detail: pudar + geser pendek.
            enterTransition = {
                if (isTabMove(initialState.destination.route, targetState.destination.route)) fadeIn(motion.tweenSpec(180, EmphasizedDecelerate))
                else fadeIn(motion.tweenSpec(260, EmphasizedDecelerate)) + slideInHorizontally(motion.tweenSpec(320, EmphasizedDecelerate)) { it / 18 }
            },
            exitTransition = { fadeOut(motion.tweenSpec(120, EmphasizedAccelerate)) },
            popEnterTransition = { fadeIn(motion.tweenSpec(220, EmphasizedDecelerate)) },
            popExitTransition = {
                if (isTabMove(initialState.destination.route, targetState.destination.route)) fadeOut(motion.tweenSpec(120, EmphasizedAccelerate))
                else fadeOut(motion.tweenSpec(140, EmphasizedAccelerate)) + slideOutHorizontally(motion.tweenSpec(260, EmphasizedAccelerate)) { it / 18 }
            },
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onOpenCleaner = { nav.navigate(Routes.CLEANER) { launchSingleTop = true } },
                    onOpenTool = { nav.navigate(it) },
                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    onMessage = message,
                )
            }
            composable(Routes.HEALTH) { HealthScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) }) }
            composable(Routes.JUNK_PHOTOS) { JunkPhotoScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.COMPRESS) { CompressScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.METADATA) { MetadataScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.VAULT) { VaultScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.EXPLORER) { ExplorerScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.FINDER) { FinderScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.T_DATA) { DataUsageScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.T_AUDIT) { AuditScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.T_SUSPICIOUS) { SuspiciousScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.T_NOISY) { NoisyScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.T_BATTERY) { BatteryScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.T_DEVICE) { DeviceScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.T_HISTORY) { HistoryScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.T_BACKUP) { BackupScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.CLEANER) { CleanerScreen(onMessage = message, onOpen = { nav.navigate(it) }) }
            composable(Routes.DUPLICATES) { DuplicatesScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.LARGE) { LargeFilesScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.ANALYSIS) { AnalysisScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.APPS) { AppsScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.SOCIAL) { SocialScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.QUARANTINE) { QuarantineScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.SCHEDULE) { ScheduleScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.ADBLOCK) { AdBlockScreen(onOpen = { nav.navigate(it) }) }
            composable(Routes.AD_APPS) { AppFilterScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.AD_WHITELIST) { WhitelistScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.AD_UPDATE) { RulesUpdateScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.AD_LOG) { DnsLogScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.AD_LISTS) { BlocklistScreen(onBack = { nav.popBackStack() }, onMessage = message) }
            composable(Routes.AD_SCHEDULE) { BootScheduleScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.AD_ABOUT) { AboutBlockerScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.ABOUT) { AboutScreen(onOpen = { nav.navigate(it) }) }
            composable(Routes.SETTINGS) { SettingsScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate(it) }, onMessage = message) }
            composable(Routes.PRIVACY) { PrivacyScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.FAQ) { FaqScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
