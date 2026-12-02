package com.alumniconnect.ai.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alumniconnect.ai.BuildConfig
import com.alumniconnect.ai.R
import com.alumniconnect.ai.core.localization.AppLanguage
import com.alumniconnect.ai.core.localization.appString
import com.alumniconnect.ai.feature.designsystem.DesignSystemShowcase

/**
 * الرسم البياني الوحيد للتنقّل.
 *
 * ليه `startDestination` وسيط؟ لأن اختيار وجهة البداية (تسجيل الدخول أو المجتمع)
 * قرار خاص بالمصادقة في المرحلة القادمة. لغاية ما الجلسة تتوفر، البداية على
 * المجتمع المؤقت، وكل شاشات المصادقة مسجّلة وجاهزة للانتقال لها.
 *
 * الوجهات هنا مؤقتة عمداً: الغرض إثبات إن التنقّل والرجوع والوسائط شغالين.
 *
 * [showDesignSystemShowcase] هو حارس الإصدار: القيمة الافتراضية `BuildConfig.DEBUG`
 * فمسار العرض التقني بيتسجّل في debug فقط، ومش موجود في رسم release أصلاً، مش
 * مخفي أو محمي بشرط داخلي.
 */
@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: String = AppRoutes.FEED,
    language: AppLanguage = AppLanguage.DEFAULT,
    onLanguageSelected: (AppLanguage) -> Unit = {},
    showDesignSystemShowcase: Boolean = BuildConfig.DEBUG
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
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

        composable(AppRoutes.SIGN_IN) {
            PlaceholderScreen(
                title = appString(R.string.nav_sign_in),
                onBack = navController::navigateUp
            )
        }

        composable(AppRoutes.REGISTER) {
            PlaceholderScreen(
                title = appString(R.string.nav_register),
                onBack = navController::navigateUp
            )
        }

        composable(AppRoutes.EMAIL_CONFIRMATION) {
            PlaceholderScreen(
                title = appString(R.string.nav_email_confirmation),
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
