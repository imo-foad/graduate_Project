package com.alumniconnect.ai.feature.opportunities.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alumniconnect.ai.feature.opportunities.di.OpportunitiesFeatureDependencies
import com.alumniconnect.ai.feature.opportunities.presentation.ApplyForOpportunityScreen
import com.alumniconnect.ai.feature.opportunities.presentation.MyActivityScreen
import com.alumniconnect.ai.feature.opportunities.presentation.OpportunitiesListScreen
import com.alumniconnect.ai.feature.opportunities.presentation.OpportunitiesViewModel
import com.alumniconnect.ai.feature.opportunities.presentation.OpportunitiesViewModelFactory
import com.alumniconnect.ai.feature.opportunities.presentation.OpportunityDetailScreen

object OpportunitiesRoutes {
    const val ROOT = "phase3/opportunities"
    const val ARG_OPPORTUNITY_ID = "opportunityId"
    const val LIST = ROOT
    const val ACTIVITY = "$ROOT/activity"
    const val DETAIL_PATTERN = "$ROOT/detail/{$ARG_OPPORTUNITY_ID}"
    const val APPLY_PATTERN = "$ROOT/apply/{$ARG_OPPORTUNITY_ID}"

    fun detail(id: String): String = "$ROOT/detail/" + Uri.encode(id)
    fun apply(id: String): String = "$ROOT/apply/" + Uri.encode(id)
}

/**
 * Standalone host for previews/integration testing. The application root can
 * later add [opportunitiesGraph] to its existing NavHost without moving feature
 * routes into the shared navigation package.
 */
@Composable
fun OpportunitiesFeatureNavHost(
    dependencies: OpportunitiesFeatureDependencies,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val factory = remember(dependencies) {
        OpportunitiesViewModelFactory(dependencies.opportunitiesRepository)
    }
    val viewModel: OpportunitiesViewModel = viewModel(factory = factory)
    NavHost(
        navController = navController,
        startDestination = OpportunitiesRoutes.LIST,
        modifier = modifier
    ) {
        opportunitiesGraph(navController, viewModel)
    }
}

fun NavGraphBuilder.opportunitiesGraph(
    navController: NavController,
    viewModel: OpportunitiesViewModel
) {
    composable(OpportunitiesRoutes.LIST) {
        OpportunitiesListScreen(
            viewModel = viewModel,
            onOpenOpportunity = { navController.navigate(OpportunitiesRoutes.detail(it)) },
            onOpenActivity = { navController.navigate(OpportunitiesRoutes.ACTIVITY) }
        )
    }
    composable(
        route = OpportunitiesRoutes.DETAIL_PATTERN,
        arguments = listOf(navArgument(OpportunitiesRoutes.ARG_OPPORTUNITY_ID) { type = NavType.StringType })
    ) { entry ->
        val id = entry.arguments?.getString(OpportunitiesRoutes.ARG_OPPORTUNITY_ID).orEmpty()
        OpportunityDetailScreen(
            opportunityId = id,
            viewModel = viewModel,
            onBack = navController::navigateUp,
            onApply = { navController.navigate(OpportunitiesRoutes.apply(it)) }
        )
    }
    composable(
        route = OpportunitiesRoutes.APPLY_PATTERN,
        arguments = listOf(navArgument(OpportunitiesRoutes.ARG_OPPORTUNITY_ID) { type = NavType.StringType })
    ) { entry ->
        val id = entry.arguments?.getString(OpportunitiesRoutes.ARG_OPPORTUNITY_ID).orEmpty()
        ApplyForOpportunityScreen(
            opportunityId = id,
            viewModel = viewModel,
            onBack = navController::navigateUp,
            onSubmitted = {
                navController.navigate(OpportunitiesRoutes.ACTIVITY) {
                    launchSingleTop = true
                    popUpTo(OpportunitiesRoutes.LIST)
                }
            }
        )
    }
    composable(OpportunitiesRoutes.ACTIVITY) {
        MyActivityScreen(
            viewModel = viewModel,
            onBack = navController::navigateUp,
            onOpenOpportunity = { navController.navigate(OpportunitiesRoutes.detail(it)) }
        )
    }
}
