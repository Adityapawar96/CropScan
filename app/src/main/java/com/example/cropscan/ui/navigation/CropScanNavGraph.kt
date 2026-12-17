package com.example.cropscan.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.cropscan.ui.components.CropScanBottomBar
import com.example.cropscan.ui.components.LocalAnimatedVisibilityScope
import com.example.cropscan.ui.components.LocalSharedTransitionScope
import com.example.cropscan.ui.screens.auth.ForgotPasswordRoute
import com.example.cropscan.ui.screens.auth.LoginRoute
import com.example.cropscan.ui.screens.auth.RegisterRoute
import com.example.cropscan.ui.screens.chat.GeminiChatRoute
import com.example.cropscan.ui.screens.encyclopedia.EncyclopediaRoute
import com.example.cropscan.ui.screens.history.HistoryRoute
import com.example.cropscan.ui.screens.home.HomeRoute
import com.example.cropscan.ui.screens.profile.EditProfileRoute
import com.example.cropscan.ui.screens.profile.ProfileRoute
import com.example.cropscan.ui.screens.result.ResultRoute
import com.example.cropscan.ui.screens.scan.ScanRoute
import com.example.cropscan.ui.screens.splash.SplashRoute
import com.example.cropscan.ui.theme.CropScanTheme

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CropScanNavGraph(
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val reduceMotion = CropScanTheme.reduceMotion

    val currentTab by remember(backStackEntry) {
        derivedStateOf {
            val destination = backStackEntry?.destination
            when {
                destination?.hasRoute<HomeRoute>() == true -> BottomNavTab.Home
                destination?.hasRoute<ScanRoute>() == true -> BottomNavTab.Scan
                destination?.hasRoute<HistoryRoute>() == true -> BottomNavTab.History
                destination?.hasRoute<ProfileRoute>() == true -> BottomNavTab.Profile
                else -> null
            }
        }
    }

    val duration = if (reduceMotion) 0 else 220

    val navigateToTab: (BottomNavTab) -> Unit = { tab ->
        if (currentTab != tab) {
            navController.navigate(tab.route) {
                popUpTo<HomeRoute> {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    AnimatedVisibility(
                        visible = currentTab != null,
                        enter = if (reduceMotion) fadeIn(tween(0)) else fadeIn(tween(180)) + slideInVertically { it / 2 },
                        exit = if (reduceMotion) fadeOut(tween(0)) else fadeOut(tween(150)) + slideOutVertically { it / 2 }
                    ) {
                        CropScanBottomBar(
                            currentTab = currentTab,
                            onSelectTab = navigateToTab
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = SplashRoute,
                    enterTransition = {
                        fadeIn(tween(duration)) + slideInHorizontally(tween(duration)) { it / 10 }
                    },
                    exitTransition = {
                        fadeOut(tween(duration)) + slideOutHorizontally(tween(duration)) { -it / 10 }
                    },
                    popEnterTransition = {
                        fadeIn(tween(duration)) + slideInHorizontally(tween(duration)) { -it / 10 }
                    },
                    popExitTransition = {
                        fadeOut(tween(duration)) + slideOutHorizontally(tween(duration)) { it / 10 }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                composable<SplashRoute>(
                    enterTransition = { fadeIn(tween(duration)) },
                    exitTransition = { fadeOut(tween(duration)) }
                ) {
                    SplashRoute(
                        onNavigateHome = {
                            navController.navigate(HomeRoute) {
                                popUpTo<SplashRoute> { inclusive = true }
                            }
                        },
                        onNavigateLogin = {
                            navController.navigate(LoginRoute) {
                                popUpTo<SplashRoute> { inclusive = true }
                            }
                        }
                    )
                }

                composable<LoginRoute> {
                    LoginRoute(
                        onNavigateHome = {
                            navController.navigate(HomeRoute) {
                                popUpTo<LoginRoute> { inclusive = true }
                            }
                        },
                        onNavigateRegister = {
                            navController.navigate(RegisterRoute)
                        },
                        onNavigateForgotPassword = {
                            navController.navigate(ForgotPasswordRoute)
                        }
                    )
                }

                composable<RegisterRoute> {
                    RegisterRoute(
                        onNavigateHome = {
                            navController.navigate(HomeRoute) {
                                popUpTo<LoginRoute> { inclusive = true }
                            }
                        },
                        onNavigateBack = { navController.safePopBackStack() }
                    )
                }

                composable<ForgotPasswordRoute> {
                    ForgotPasswordRoute(
                        onNavigateBack = { navController.safePopBackStack() }
                    )
                }

                composable<HomeRoute>(
                    enterTransition = { fadeIn(tween(duration)) },
                    exitTransition = { fadeOut(tween(duration)) }
                ) {
                    CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                        HomeRoute(
                            onOpenScan = {
                                navigateToTab(BottomNavTab.Scan)
                            },
                            onOpenEncyclopedia = { plantName ->
                                navController.navigate(EncyclopediaRoute(plantName = plantName)) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenRecentScan = { record ->
                                navController.navigate(
                                    ResultRoute(
                                        imageUri = record.imagePath,
                                        fromHistory = true,
                                        scanId = record.id
                                    )
                                ) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenGeminiChat = {
                                navController.navigate(GeminiChatRoute()) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenProfile = {
                                navigateToTab(BottomNavTab.Profile)
                            }
                        )
                    }
                }

                composable<ScanRoute>(
                    enterTransition = { fadeIn(tween(duration)) },
                    exitTransition = { fadeOut(tween(duration)) }
                ) {
                    BackHandler { navController.returnToHome() }
                    ScanRoute(
                        onNavigateResult = { uri ->
                            navController.navigate(
                                ResultRoute(imageUri = uri, fromHistory = false)
                            ) {
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable<ResultRoute>(
                    enterTransition = { fadeIn(tween(duration)) },
                    exitTransition = { fadeOut(tween(duration)) },
                    popEnterTransition = { fadeIn(tween(duration)) },
                    popExitTransition = { fadeOut(tween(duration)) }
                ) { entry ->
                    val args = entry.toRoute<ResultRoute>()
                    CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                        ResultRoute(
                            imageUri = args.imageUri,
                            fromHistory = args.fromHistory,
                            scanId = args.scanId,
                            onNavigateBack = { navController.safePopBackStack() },
                            onNavigateHistory = {
                                navController.navigate(HistoryRoute) {
                                    popUpTo<HomeRoute> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onScanAgain = {
                                navController.navigate(ScanRoute) {
                                    popUpTo<ScanRoute> { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            onAskGemini = { prompt ->
                                navController.navigate(GeminiChatRoute(initialPrompt = prompt)) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenEncyclopedia = { crop ->
                                navController.navigate(EncyclopediaRoute(plantName = crop)) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }

                composable<HistoryRoute>(
                    enterTransition = { fadeIn(tween(duration)) },
                    exitTransition = { fadeOut(tween(duration)) }
                ) {
                    BackHandler { navController.returnToHome() }
                    CompositionLocalProvider(LocalAnimatedVisibilityScope provides this) {
                        HistoryRoute(
                            onOpenRecord = { record ->
                                navController.navigate(
                                    ResultRoute(
                                        imageUri = record.imagePath,
                                        fromHistory = true,
                                        scanId = record.id
                                    )
                                ) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                }

                composable<EncyclopediaRoute> { entry ->
                    val args = entry.toRoute<EncyclopediaRoute>()
                    EncyclopediaRoute(
                        plantName = args.plantName,
                        onNavigateBack = { navController.safePopBackStack() }
                    )
                }

                composable<ProfileRoute>(
                    enterTransition = { fadeIn(tween(duration)) },
                    exitTransition = { fadeOut(tween(duration)) }
                ) {
                    BackHandler { navController.returnToHome() }
                    ProfileRoute(
                        onEditProfile = {
                            navController.navigate(EditProfileRoute) {
                                launchSingleTop = true
                            }
                        },
                        onLoggedOut = {
                            navController.navigate(LoginRoute) {
                                popUpTo(navController.graph.id) { inclusive = true }
                            }
                        }
                    )
                }

                composable<EditProfileRoute> {
                    EditProfileRoute(
                        onNavigateBack = { navController.safePopBackStack() }
                    )
                }

                composable<GeminiChatRoute> { entry ->
                    val args = entry.toRoute<GeminiChatRoute>()
                    GeminiChatRoute(
                        initialPrompt = args.initialPrompt,
                        onNavigateBack = { navController.safePopBackStack() }
                    )
                }
            }
        }
        }
    }
}

private fun NavHostController.safePopBackStack() {
    val state = currentBackStackEntry?.lifecycle?.currentState
    if (state == null || state.isAtLeast(Lifecycle.State.STARTED)) {
        if (!popBackStack()) {
            returnToHome()
        }
    }
}

private fun NavHostController.returnToHome() {
    val popped = popBackStack<HomeRoute>(inclusive = false)
    if (!popped) {
        navigate(HomeRoute) {
            popUpTo(graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }
}
