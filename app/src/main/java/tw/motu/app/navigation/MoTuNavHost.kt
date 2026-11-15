package tw.motu.app.navigation

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import tw.motu.app.AppDestination
import tw.motu.app.MainViewModel
import tw.motu.app.ui.error.ErrorScreen
import tw.motu.app.ui.home.HomeScreen
import tw.motu.app.ui.settings.SettingsScreen
import tw.motu.app.ui.viewer.ViewerScreen
import tw.motu.app.ui.viewer.ViewerWebViewHolder

@Composable
fun MoTuNavHost(
    viewModel: MainViewModel,
    onOpenFile: (Uri, Int) -> Unit,
) {
    val navController = rememberNavController()
    val recentFiles by viewModel.recentFiles.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val document by viewModel.document.collectAsState()
    val error by viewModel.error.collectAsState()
    val destination by viewModel.destination.collectAsState()
    val isOpening by viewModel.isOpening.collectAsState()
    val zoomOpen by viewModel.zoomOpen.collectAsState()

    val context = LocalContext.current
    val webViewHolder = remember {
        ViewerWebViewHolder(
            context = context,
            onZoomStateChanged = viewModel::setZoomOpen,
            onFatalRenderError = viewModel::onViewerFatalError,
        )
    }
    DisposableEffect(webViewHolder) {
        onDispose { webViewHolder.destroy() }
    }
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    LaunchedEffect(currentRoute) {
        if (currentRoute == Routes.HOME || currentRoute == Routes.ERROR) webViewHolder.release()
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onOpenFile(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    val openPicker = remember(picker) {
        {
            picker.launch(arrayOf("text/markdown", "text/plain", "application/octet-stream"))
        }
    }

    LaunchedEffect(destination) {
        val target = destination ?: return@LaunchedEffect
        val route = when (target) {
            AppDestination.VIEWER -> Routes.VIEWER
            AppDestination.ERROR -> Routes.ERROR
        }
        navController.navigate(route) {
            launchSingleTop = true
            popUpTo(Routes.HOME) { saveState = false }
        }
        viewModel.clearDestination()
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                recentFiles = recentFiles,
                isOpening = isOpening,
                onOpenFile = openPicker,
                onOpenRecent = viewModel::openRecent,
                onRemoveRecent = viewModel::removeRecent,
                onSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.VIEWER) {
            ViewerScreen(
                webViewHolder = webViewHolder,
                document = document,
                settings = settings,
                isOpening = isOpening,
                zoomOpen = zoomOpen,
                onBack = { navController.popBackStack() },
                onRefresh = viewModel::refresh,
                onSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                settings = settings,
                onBack = { navController.popBackStack() },
                onScaleChanged = viewModel::setContentScale,
                onZoomChanged = viewModel::setDiagramZoomEnabled,
            )
        }
        composable(Routes.ERROR) {
            val state = error
            if (state == null) {
                // Pop only the error entry: a successful reopen may already have replaced it
                // with the viewer, which a plain popBackStack() would then remove.
                LaunchedEffect(Unit) { navController.popBackStack(Routes.ERROR, inclusive = true) }
            } else {
                ErrorScreen(
                    error = state,
                    onBack = { navController.popBackStack(Routes.HOME, false) },
                    onChooseAgain = openPicker,
                )
            }
        }
    }
}
