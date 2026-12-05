package com.qrsafepro.app.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.qrsafepro.app.AppContainer
import com.qrsafepro.app.R
import com.qrsafepro.app.domain.model.ScanSource
import com.qrsafepro.app.ui.history.HistoryScreen
import com.qrsafepro.app.ui.result.ResultScreen
import com.qrsafepro.app.ui.scan.ScanScreen
import com.qrsafepro.app.ui.settings.SettingsScreen

/** Toutes les routes de l'app, au même endroit. */
object Routes {
    const val SCAN = "scan"
    const val HISTORY = "history"
    const val SETTINGS = "settings"

    const val ARG_CONTENT = "content"
    const val ARG_SOURCE = "source"
    const val ARG_SCAN_ID = "scanId"
    const val RESULT = "result?$ARG_CONTENT={$ARG_CONTENT}&$ARG_SOURCE={$ARG_SOURCE}&$ARG_SCAN_ID={$ARG_SCAN_ID}"

    /** Nouveau scan à analyser. */
    fun analyze(content: String, source: ScanSource) =
        "result?$ARG_CONTENT=${Uri.encode(content)}&$ARG_SOURCE=${source.name}"

    /** Scan déjà enregistré (depuis l'historique). */
    fun existing(scanId: Long) = "result?$ARG_SCAN_ID=$scanId"
}

private data class TopLevelDestination(val route: String, val labelRes: Int, val icon: ImageVector)

private val topLevelDestinations = listOf(
    TopLevelDestination(Routes.SCAN, R.string.nav_scan, Icons.Filled.QrCodeScanner),
    TopLevelDestination(Routes.HISTORY, R.string.nav_history, Icons.Filled.History),
    TopLevelDestination(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

@Composable
fun AppNavHost(
    container: AppContainer,
    openHistoryRequested: Boolean,
    onHistoryOpened: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Une puce NFC lue n'importe où dans l'app ouvre directement son analyse.
    LaunchedEffect(Unit) {
        container.nfcEvents.contents.collect { content ->
            navController.navigate(Routes.analyze(content, ScanSource.NFC))
        }
    }

    // Tap sur la notification d'alerte : on ouvre l'historique.
    LaunchedEffect(openHistoryRequested) {
        if (openHistoryRequested) {
            navController.navigateToTopLevel(Routes.HISTORY)
            onHistoryOpened()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (topLevelDestinations.any { it.route == currentRoute }) {
                NavigationBar {
                    topLevelDestinations.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = { navController.navigateToTopLevel(destination.route) },
                            icon = { Icon(destination.icon, contentDescription = null) },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.SCAN,
            modifier = Modifier.padding(padding),
        ) {
            composable(Routes.SCAN) {
                ScanScreen(
                    onContentScanned = { content, source ->
                        navController.navigate(Routes.analyze(content, source))
                    },
                )
            }
            composable(Routes.HISTORY) {
                HistoryScreen(
                    onScanClick = { id -> navController.navigate(Routes.existing(id)) },
                    onStartScan = { navController.navigateToTopLevel(Routes.SCAN) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen()
            }
            composable(
                route = Routes.RESULT,
                arguments = listOf(
                    navArgument(Routes.ARG_CONTENT) { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument(Routes.ARG_SOURCE) { type = NavType.StringType; defaultValue = ScanSource.QR.name },
                    navArgument(Routes.ARG_SCAN_ID) { type = NavType.LongType; defaultValue = -1L },
                ),
            ) {
                ResultScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

/** Navigation entre onglets : un seul exemplaire de chaque écran, état conservé. */
private fun NavHostController.navigateToTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
