package com.alumniconnect.ai.feature.opportunities.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpportunityWorkflowRulesTest {
    @Test
    fun activeOpportunityTypesAreExactlyTheApprovedThree() {
        assertEquals(setOf("JOB", "INTERNSHIP", "TRAINING"), OpportunityType.values().map { it.name }.toSet())
    }

    @Test
    fun withdrawalIsAvailableOnlyBeforeTerminalApplicationStates() {
        listOf("SUBMITTED", "UNDER_REVIEW", "SHORTLISTED", "INTERVIEW").forEach { status ->
            assertTrue(isApplicationWithdrawable(status, "APP_ACTION"))
        }
        listOf("ACCEPTED", "REJECTED", "WITHDRAWN").forEach { status ->
            assertFalse(isApplicationWithdrawable(status, "APP_ACTION"))
        }
    }

    @Test
    fun seedApplicationHistoryCannotBeWithdrawn() {
        assertFalse(isApplicationWithdrawable("UNDER_REVIEW", "SEED_SAMPLE"))
    }

    @Test
    fun onlyRegisteredAndWaitlistedTrainingRegistrationsAreActive() {
        assertTrue(isTrainingRegistrationActive("REGISTERED"))
        assertTrue(isTrainingRegistrationActive("WAITLISTED"))
        assertFalse(isTrainingRegistrationActive("CANCELLED"))
    }
}
