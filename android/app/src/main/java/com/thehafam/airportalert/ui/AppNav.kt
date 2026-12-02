package com.thehafam.airportalert.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.thehafam.airportalert.push.Notifications
import com.thehafam.airportalert.ui.dashboard.DashboardScreen
import com.thehafam.airportalert.ui.paywall.PaywallScreen
import com.thehafam.airportalert.ui.search.SearchScreen
import com.thehafam.airportalert.ui.settings.SettingsScreen

private object Routes {
    const val DASHBOARD = "dashboard"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val PAYWALL = "paywall"
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    // Android 13+: 최초 진입 시 알림 권한 요청 (거부 시 설정 화면에서 재요청)
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.canPost(ctx)) {
            permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    NavHost(nav, startDestination = Routes.DASHBOARD) {
        composable(Routes.DASHBOARD) {
            DashboardScreen(
                onSearch = { nav.navigate(Routes.SEARCH) },
                onSettings = { nav.navigate(Routes.SETTINGS) },
                onPaywall = { nav.navigate(Routes.PAYWALL) },
            )
        }
        composable(Routes.SEARCH) {
            SearchScreen(onBack = { nav.popBackStack() }, onPaywall = { nav.navigate(Routes.PAYWALL) })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { nav.popBackStack() }, onPaywall = { nav.navigate(Routes.PAYWALL) })
        }
        composable(Routes.PAYWALL) {
            PaywallScreen(
                onBack = { nav.popBackStack() },
                onPurchase = { Toast.makeText(ctx, "Purchases coming soon", Toast.LENGTH_SHORT).show() },
            )
        }
    }
}
