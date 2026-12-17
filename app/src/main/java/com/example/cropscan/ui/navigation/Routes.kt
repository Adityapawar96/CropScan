package com.example.cropscan.ui.navigation

import androidx.annotation.StringRes
import com.example.cropscan.R
import kotlinx.serialization.Serializable

sealed interface AppRoute

@Serializable
data object SplashRoute : AppRoute

@Serializable
data object LoginRoute : AppRoute

@Serializable
data object RegisterRoute : AppRoute

@Serializable
data object ForgotPasswordRoute : AppRoute

@Serializable
data object HomeRoute : AppRoute

@Serializable
data object ScanRoute : AppRoute

@Serializable
data class ResultRoute(
    val imageUri: String,
    val fromHistory: Boolean = false,
    val scanId: Long = -1L
) : AppRoute

@Serializable
data object HistoryRoute : AppRoute

@Serializable
data class EncyclopediaRoute(
    val plantName: String? = null
) : AppRoute

@Serializable
data object ProfileRoute : AppRoute

@Serializable
data object EditProfileRoute : AppRoute

@Serializable
data class GeminiChatRoute(
    val initialPrompt: String? = null
) : AppRoute

enum class BottomNavTab(
    @param:StringRes val labelRes: Int,
    val route: AppRoute
) {
    Home(R.string.home, HomeRoute),
    Scan(R.string.scan, ScanRoute),
    History(R.string.history, HistoryRoute),
    Profile(R.string.profile, ProfileRoute)
}
