package com.alumniconnect.ai.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alumniconnect.ai.BuildConfig
import com.alumniconnect.ai.R
import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.core.localization.AppLanguage
import com.alumniconnect.ai.core.localization.appString
import com.alumniconnect.ai.feature.auth.domain.AuthRepository
import com.alumniconnect.ai.feature.auth.presentation.AuthUiEvent
import com.alumniconnect.ai.feature.auth.presentation.AuthViewModel
import com.alumniconnect.ai.feature.auth.presentation.AuthViewModelFactory
import com.alumniconnect.ai.feature.auth.presentation.EmailConfirmationScreen
import com.alumniconnect.ai.feature.auth.presentation.EmailConfirmedScreen
import com.alumniconnect.ai.feature.auth.presentation.LoginScreen
import com.alumniconnect.ai.feature.auth.presentation.RegistrationScreen
import com.alumniconnect.ai.feature.designsystem.DesignSystemShowcase

@Composable
fun AppNavHost(
    authRepository: AuthRepository,
    clock: AppClock,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    confirmationUri: String? = null,
    onConfirmationUriConsumed: () -> Unit = {},
    language: AppLanguage = AppLanguage.DEFAULT,
    onLanguageSelected: (AppLanguage) -> Unit = {},
    showDesignSystemShowcase: Boolean = BuildConfig.DEBUG
) {
    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModelFactory(authRepository, clock)
    )

    LaunchedEffect(authViewModel) {
        authViewModel.events.collect { event ->
            when (event) {
                AuthUiEvent.RegistrationSubmitted ->
                    navController.navigate(AppRoutes.EMAIL_CONFIRMATION) {
                        launchSingleTop = true
                    }
                AuthUiEvent.EmailConfirmed ->
                    navController.navigate(AppRoutes.EMAIL_CONFIRMED) {
                        launchSingleTop = true
                    }
                AuthUiEvent.AccountAlreadyConfirmed ->
                    navController.navigate(AppRoutes.SIGN_IN) {
                        popUpTo(AppRoutes.SIGN_IN) { inclusive = false }
                        launchSingleTop = true
                    }
            }
        }
    }

    LaunchedEffect(confirmationUri) {
        if (!confirmationUri.isNullOrBlank()) {
            navController.navigate(AppRoutes.EMAIL_CONFIRMATION) {
                launchSingleTop = true
            }
            authViewModel.handleConfirmationCallback(confirmationUri)
            onConfirmationUriConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = AppRoutes.SIGN_IN,
        modifier = modifier
    ) {
        composable(AppRoutes.SIGN_IN) {
            LoginScreen(
                viewModel = authViewModel,
                onCreateAccount = {
                    navController.navigate(AppRoutes.REGISTER) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(AppRoutes.REGISTER) {
            RegistrationScreen(
                viewModel = authViewModel,
                onBack = navController::navigateUp
            )
        }

        composable(AppRoutes.EMAIL_CONFIRMATION) {
            EmailConfirmationScreen(
                viewModel = authViewModel,
                onBack = navController::navigateUp
            )
        }

        composable(AppRoutes.EMAIL_CONFIRMED) {
            EmailConfirmedScreen(
                viewModel = authViewModel,
                onBack = { navController.navigate(AppRoutes.FEED) { launchSingleTop = true } },
                onContinue = { navController.navigate(AppRoutes.FEED) { launchSingleTop = true } },
                onProfile = { navController.navigate(AppRoutes.PROFILE) { launchSingleTop = true } }
            )
        }

        composable(AppRoutes.FEED) {
            PlaceholderScreen(
                title = appString(R.string.nav_feed),
                showBrand = true,
                actionLabel = appString(R.string.foundation_open_opportunities),
                onAction = {
                    navController.navigate(AppRoutes.OPPORTUNITIES) { launchSingleTop = true }
                }
            )
        }

        composable(AppRoutes.OPPORTUNITIES) {
            PlaceholderScreen(
                title = appString(R.string.nav_opportunities),
                onBack = navController::navigateUp
            )
        }

        composable(AppRoutes.BOOKMARKS) {
            PlaceholderScreen(
                title = appString(R.string.nav_bookmarks),
                onBack = navController::navigateUp
            )
        }

        composable(AppRoutes.PROFILE) {
            PlaceholderScreen(
                title = appString(R.string.nav_profile),
                onBack = navController::navigateUp
            )
        }

        composable(AppRoutes.COMPANY) {
            PlaceholderScreen(
                title = appString(R.string.nav_company),
                onBack = navController::navigateUp
            )
        }

        composable(AppRoutes.NOTIFICATIONS) {
            PlaceholderScreen(
                title = appString(R.string.nav_notifications),
                onBack = navController::navigateUp
            )
        }

        composable(AppRoutes.ADMIN) {
            PlaceholderScreen(
                title = appString(R.string.nav_admin),
                onBack = navController::navigateUp
            )
        }

        if (showDesignSystemShowcase) {
            composable(AppRoutes.DESIGN_SYSTEM_SHOWCASE) {
                DesignSystemShowcase(
                    language = language,
                    onLanguageSelected = onLanguageSelected,
                    onBack = navController::navigateUp
                )
            }
        }

        composable(
            route = AppRoutes.OPPORTUNITY_DETAILS_PATTERN,
            arguments = listOf(
                navArgument(AppRoutes.ARG_OPPORTUNITY_ID) { type = NavType.StringType }
            )
        ) { entry ->
            PlaceholderScreen(
                title = appString(R.string.nav_opportunity_details),
                onBack = navController::navigateUp,
                argumentLine = entry.arguments?.getString(AppRoutes.ARG_OPPORTUNITY_ID)
            )
        }
    }
}
