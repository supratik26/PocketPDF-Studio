package app.pocketpdf.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.pocketpdf.engine.pdf.ExternalPdfLaunch
import app.pocketpdf.ui.idphoto.IdPhotoScreen
import app.pocketpdf.ui.library.LibraryScreen
import app.pocketpdf.ui.library.LibrarySearchScreen
import app.pocketpdf.ui.qr.QrScreen
import app.pocketpdf.ui.scan.ScannerScreen
import app.pocketpdf.ui.settings.SettingsScreen
import app.pocketpdf.ui.theme.LocalReduceMotion
import app.pocketpdf.ui.theme.Motion
import app.pocketpdf.ui.theme.StudioNavPillDock
import app.pocketpdf.ui.tools.ToolsScreen
import app.pocketpdf.ui.viewer.OrganizeScreen
import app.pocketpdf.ui.viewer.ViewerScreen

object Routes {
    const val Library = "library"
    const val Tools = "tools"
    const val Search = "search"
    const val Scanner = "scanner"
    const val ViewerArg = "documentId"
    const val ViewerPattern = "viewer/{documentId}"
    const val ExternalArg = "token"
    const val ExternalViewerPattern = "external/{token}"
    const val OrganizePattern = "organize/{documentId}"
    const val Qr = "qr"
    const val IdPhoto = "idphoto"
    const val Settings = "settings"

    fun viewer(documentId: String) = "viewer/$documentId"
    fun externalViewer(token: String) = "external/$token"
    fun organize(documentId: String) = "organize/$documentId"
}

/**
 * Top-level shell hosting directional Studio Paper navigation and one persistent floating dock
 * (with sliding selection indicator) across Library, Tools, Search, and Settings.
 */
@Composable
fun PocketPdfNav(
    externalLaunch: ExternalPdfLaunch? = null,
    onExternalLaunchHandled: (String) -> Unit = {},
) {
    val nav = rememberNavController()
    val reduceMotion = LocalReduceMotion.current
    val entry by nav.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route
    var inToolSubFlow by remember { mutableStateOf(false) }

    LaunchedEffect(currentRoute) {
        if (currentRoute != Routes.Tools) {
            inToolSubFlow = false
        }
    }

    LaunchedEffect(externalLaunch?.token) {
        val launch = externalLaunch ?: return@LaunchedEffect
        val isOnExternal = nav.currentDestination?.route == Routes.ExternalViewerPattern
        nav.navigate(Routes.externalViewer(launch.token)) {
            if (isOnExternal) {
                popUpTo(Routes.ExternalViewerPattern) { inclusive = true }
            }
            launchSingleTop = false
        }
        onExternalLaunchHandled(launch.token)
    }

    val showDock = currentRoute in TopLevelRoutes && !inToolSubFlow
    val scheme = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        NavHost(
            navController = nav,
            startDestination = Routes.Library,
            enterTransition = { navEnter(reduceMotion) },
            exitTransition = { navExit(reduceMotion) },
            popEnterTransition = { navPopEnter(reduceMotion) },
            popExitTransition = { navPopExit(reduceMotion) },
        ) {
            composable(Routes.Library) {
                LibraryScreen(
                    onScan = { nav.navigate(Routes.Scanner) },
                    onOpenDocument = { id -> nav.navigate(Routes.viewer(id)) },
                    onSettings = { goTo(nav, Routes.Settings) },
                    bottomBar = {},
                )
            }
            composable(Routes.Tools) {
                ToolsScreen(
                    bottomBar = {},
                    onOpenDocument = { id -> nav.navigate(Routes.viewer(id)) },
                    onOpenQr = { nav.navigate(Routes.Qr) },
                    onOpenIdPhoto = { nav.navigate(Routes.IdPhoto) },
                    onSubFlowOpen = { inToolSubFlow = it },
                )
            }
            composable(Routes.Search) {
                LibrarySearchScreen(
                    onOpenDocument = { id -> nav.navigate(Routes.viewer(id)) },
                    bottomBar = {},
                )
            }
            composable(Routes.Scanner) {
                ScannerScreen(
                    onBack = { nav.popBackStack() },
                    onSaved = { id ->
                        nav.navigate(Routes.viewer(id)) {
                            popUpTo(Routes.Scanner) { inclusive = true }
                        }
                    },
                )
            }
            composable(
                route = Routes.ViewerPattern,
                arguments = listOf(navArgument(Routes.ViewerArg) { type = NavType.StringType }),
            ) { navEntry ->
                val id = navEntry.arguments?.getString(Routes.ViewerArg).orEmpty()
                ViewerScreen(
                    documentId = id,
                    onBack = { nav.popBackStack() },
                    onOrganize = { nav.navigate(Routes.organize(id)) },
                )
            }
            composable(
                route = Routes.ExternalViewerPattern,
                arguments = listOf(navArgument(Routes.ExternalArg) { type = NavType.StringType }),
            ) { navEntry ->
                val token = navEntry.arguments?.getString(Routes.ExternalArg).orEmpty()
                ViewerScreen(
                    externalToken = token,
                    onBack = { nav.popBackStack() },
                    onOrganize = {},
                )
            }
            composable(
                route = Routes.OrganizePattern,
                arguments = listOf(navArgument(Routes.ViewerArg) { type = NavType.StringType }),
            ) { navEntry ->
                OrganizeScreen(
                    documentId = navEntry.arguments?.getString(Routes.ViewerArg).orEmpty(),
                    onBack = { nav.popBackStack() },
                )
            }
            composable(Routes.Qr) { QrScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.IdPhoto) { IdPhotoScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.Settings) {
                SettingsScreen(
                    onBack = null,
                    onOpenDocument = { id -> nav.navigate(Routes.viewer(id)) },
                    bottomBar = {},
                )
            }
        }

        // Persistent floating Studio Paper pill dock with bottom fade scrim
        AnimatedVisibility(
            visible = showDock,
            enter = if (reduceMotion) fadeIn(Motion.quick()) else fadeIn(Motion.panelOpen()) + slideInVertically(Motion.panelOpen()) { it / 2 },
            exit = if (reduceMotion) fadeOut(Motion.exit()) else fadeOut(Motion.exit()) + slideOutVertically(Motion.exit()) { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.55f to scheme.background.copy(alpha = 0.85f),
                                1.0f to scheme.background,
                            ),
                        ),
                )
                AppBottomBar(nav = nav, currentRoute = currentRoute)
            }
        }
    }
}

@Composable
fun AppBottomBar(nav: NavController, currentRoute: String? = null) {
    val entry by nav.currentBackStackEntryAsState()
    val current = currentRoute ?: entry?.destination?.route
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || config.screenWidthDp >= 560

    val activeSlot = when (current) {
        Routes.Library -> 0
        Routes.Tools -> 1
        Routes.Search -> 3
        Routes.Settings -> 4
        else -> -1
    }

    val navItems = remember {
        listOf(
            Icons.Filled.Home to "Home",
            Icons.Filled.GridView to "Tools",
            Icons.Filled.Search to "Search",
            Icons.Filled.Settings to "Prefs",
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 16.dp, vertical = if (isLandscape) 8.dp else 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        StudioNavPillDock(
            activeSlot = activeSlot,
            onSelectLibrary = { goTo(nav, Routes.Library) },
            onSelectTools = { goTo(nav, Routes.Tools) },
            onScan = { nav.navigate(Routes.Scanner) },
            onSelectSearch = { goTo(nav, Routes.Search) },
            onSelectSettings = { goTo(nav, Routes.Settings) },
            items = navItems,
            centerIcon = Icons.Filled.CameraAlt,
            isCompact = isLandscape,
        )
    }
}

private typealias NavScope = AnimatedContentTransitionScope<NavBackStackEntry>

private val TopLevelRoutes = listOf(Routes.Library, Routes.Tools, Routes.Search, Routes.Settings)

private fun NavScope.fromRoute(): String? = initialState.destination.route
private fun NavScope.toRoute(): String? = targetState.destination.route

private fun NavScope.isTabSwitch(): Boolean =
    fromRoute() in TopLevelRoutes && toRoute() in TopLevelRoutes

private fun NavScope.tabDirection(): Int {
    val from = TopLevelRoutes.indexOf(fromRoute())
    val to = TopLevelRoutes.indexOf(toRoute())
    return if (to >= from) 1 else -1
}

private fun NavScope.navEnter(reduceMotion: Boolean): EnterTransition {
    if (reduceMotion) return fadeIn(tween(Motion.Quick))
    return when {
        isTabSwitch() -> {
            val dir = if (tabDirection() > 0) SlideDirection.Left else SlideDirection.Right
            fadeIn(Motion.quick()) + slideIntoContainer(dir, Motion.panelOpen(), initialOffset = { it / 16 })
        }
        toRoute() == Routes.Scanner ->
            fadeIn(Motion.quick()) +
                slideIntoContainer(SlideDirection.Up, Motion.emphasized(), initialOffset = { it / 7 })
        else ->
            fadeIn(Motion.quick()) +
                slideIntoContainer(SlideDirection.Left, Motion.emphasized(), initialOffset = { it / 7 })
    }
}

private fun NavScope.navExit(reduceMotion: Boolean): ExitTransition {
    if (reduceMotion) return fadeOut(tween(Motion.Instant))
    return when {
        isTabSwitch() -> {
            val dir = if (tabDirection() > 0) SlideDirection.Left else SlideDirection.Right
            fadeOut(tween(Motion.Quick, easing = LinearEasing)) +
                slideOutOfContainer(dir, Motion.quick(), targetOffset = { it / 18 })
        }
        toRoute() == Routes.Scanner ->
            fadeOut(tween(Motion.Emphasized, easing = LinearEasing), targetAlpha = 0.55f)
        else ->
            fadeOut(tween(Motion.Emphasized, easing = LinearEasing), targetAlpha = 0.55f) +
                slideOutOfContainer(SlideDirection.Left, Motion.emphasized(), targetOffset = { it / 10 })
    }
}

private fun NavScope.navPopEnter(reduceMotion: Boolean): EnterTransition {
    if (reduceMotion) return fadeIn(tween(Motion.Quick))
    return if (fromRoute() == Routes.Scanner) {
        fadeIn(Motion.quick(), initialAlpha = 0.6f)
    } else {
        fadeIn(Motion.quick(), initialAlpha = 0.6f) +
            slideIntoContainer(SlideDirection.Right, Motion.emphasized(), initialOffset = { it / 10 })
    }
}

private fun NavScope.navPopExit(reduceMotion: Boolean): ExitTransition {
    if (reduceMotion) return fadeOut(tween(Motion.Instant))
    return if (fromRoute() == Routes.Scanner) {
        slideOutOfContainer(SlideDirection.Down, Motion.standard(), targetOffset = { it / 6 }) +
            fadeOut(Motion.exit())
    } else {
        slideOutOfContainer(SlideDirection.Right, Motion.standard(), targetOffset = { it / 5 }) +
            fadeOut(tween(Motion.Standard, easing = Motion.EaseIn))
    }
}

private fun goTo(nav: NavController, route: String) {
    nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
