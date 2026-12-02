package com.alumniconnect.ai.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigationRoutesTest {

    @Test
    fun everyPrimaryDestinationIsRegistered() {
        val expected = listOf(
            AppRoutes.SIGN_IN,
            AppRoutes.REGISTER,
            AppRoutes.EMAIL_CONFIRMATION,
            AppRoutes.FEED,
            AppRoutes.BOOKMARKS,
            AppRoutes.OPPORTUNITIES,
            AppRoutes.PROFILE,
            AppRoutes.COMPANY,
            AppRoutes.NOTIFICATIONS,
            AppRoutes.ADMIN,
            AppRoutes.OPPORTUNITY_DETAILS_PATTERN
        )

        expected.forEach { route ->
            assertTrue("Route not registered: $route", AppRoutes.all.contains(route))
        }
    }

    @Test
    fun routesAreUnique() {
        assertEquals(AppRoutes.all.size, AppRoutes.all.toSet().size)
        assertFalse(AppRoutes.all.any { it.isBlank() })
    }

    @Test
    fun opportunityDetailsRouteEmbedsTheArgument() {
        assertEquals("opportunities/8d6f9b1c", AppRoutes.opportunityDetails("8d6f9b1c"))
    }

    @Test
    fun argumentValuesAreEncodedForPathSegments() {
        assertEquals("opportunities/a%20b", AppRoutes.opportunityDetails("a b"))
        assertEquals("opportunities/a%2Fb", AppRoutes.opportunityDetails("a/b"))
        assertFalse(AppRoutes.opportunityDetails("a b").contains("+"))
    }

    @Test
    fun detailPatternDeclaresTheSameArgumentNameUsedWhenBuilding() {
        assertTrue(AppRoutes.OPPORTUNITY_DETAILS_PATTERN.contains("{${AppRoutes.ARG_OPPORTUNITY_ID}}"))
    }

    @Test
    fun typedDestinationsProduceTheirRoutes() {
        assertEquals(AppRoutes.FEED, AppDestination.Feed.route)
        assertEquals(AppRoutes.OPPORTUNITIES, AppDestination.Opportunities.route)
        assertEquals(AppRoutes.SIGN_IN, AppDestination.SignIn.route)
        assertEquals(
            AppRoutes.opportunityDetails("abc"),
            AppDestination.OpportunityDetails("abc").route
        )
    }
}
