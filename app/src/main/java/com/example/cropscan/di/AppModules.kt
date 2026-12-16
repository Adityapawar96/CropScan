package com.example.cropscan.di

import com.example.cropscan.data.local.CropScanDatabase
import com.example.cropscan.data.remote.AuthManager
import com.example.cropscan.data.remote.FirebaseHelper
import com.example.cropscan.data.remote.GeminiDiseaseAnalyzer
import com.example.cropscan.data.remote.WeatherService
import com.example.cropscan.data.repository.AuthRepository
import com.example.cropscan.data.repository.EncyclopediaRepository
import com.example.cropscan.data.repository.ScanRepository
import com.example.cropscan.data.repository.WeatherRepository
import com.example.cropscan.ml.DetectorProvider
import com.example.cropscan.ui.screens.auth.ForgotPasswordViewModel
import com.example.cropscan.ui.screens.auth.LoginViewModel
import com.example.cropscan.ui.screens.auth.RegisterViewModel
import com.example.cropscan.ui.screens.encyclopedia.EncyclopediaViewModel
import com.example.cropscan.ui.screens.history.HistoryViewModel
import com.example.cropscan.ui.screens.home.HomeViewModel
import com.example.cropscan.ui.screens.profile.EditProfileViewModel
import com.example.cropscan.ui.screens.chat.GeminiChatViewModel
import com.example.cropscan.ui.screens.profile.ProfileViewModel
import com.example.cropscan.ui.screens.result.ResultViewModel
import com.example.cropscan.ui.screens.scan.ScanViewModel
import com.example.cropscan.ui.screens.splash.SplashViewModel
import com.example.cropscan.util.NetworkMonitor
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val databaseModule = module {
    single { CropScanDatabase.create(androidContext()) }
    single { get<CropScanDatabase>().scanDao() }
    single { get<CropScanDatabase>().userProfileDao() }
}

val networkAndRemoteModule = module {
    single { NetworkMonitor(androidContext()) }
    single { AuthManager(androidContext()) }
    single { FirebaseHelper() }
    single { GeminiDiseaseAnalyzer(androidContext(), get(), get()) }
    single { WeatherService(androidContext()) }
}

val mlModule = module {
    single { DetectorProvider.create(androidContext()) }
}

val repositoryModule = module {
    single { ScanRepository(androidContext(), get(), get(), get(), get()) }
    single { AuthRepository(androidContext(), get(), get(), get()) }
    single { WeatherRepository(androidContext(), get()) }
    single { EncyclopediaRepository() }
}

val viewModelModule = module {
    viewModelOf(::SplashViewModel)
    viewModelOf(::LoginViewModel)
    viewModelOf(::RegisterViewModel)
    viewModelOf(::ForgotPasswordViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::ScanViewModel)
    viewModelOf(::ResultViewModel)
    viewModelOf(::HistoryViewModel)
    viewModelOf(::EncyclopediaViewModel)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::EditProfileViewModel)
    viewModelOf(::GeminiChatViewModel)
}

val appModules = listOf(
    databaseModule,
    networkAndRemoteModule,
    mlModule,
    repositoryModule,
    viewModelModule
)
