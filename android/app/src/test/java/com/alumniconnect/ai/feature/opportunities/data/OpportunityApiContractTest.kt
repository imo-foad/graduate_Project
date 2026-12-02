package com.alumniconnect.ai.feature.opportunities.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class OpportunityApiContractTest {
    private val json = Json { explicitNulls = false }

    @Test
    fun applyRequestUsesDocumentedRpcArgumentNamesAndOmitsOptionalNulls() {
        val request = ApplyForJobRequest(
            opportunityId = "opportunity-id",
            cvDocumentId = null,
            note = null
        )

        assertEquals(
            """{"p_opportunity_id":"opportunity-id"}""",
            json.encodeToString(request)
        )
    }

    @Test
    fun applyRequestIncludesOptionalCvAndNoteWithExactRpcNames() {
        val request = ApplyForJobRequest(
            opportunityId = "opportunity-id",
            cvDocumentId = "cv-id",
            note = "Please review my application"
        )

        assertEquals(
            """{"p_opportunity_id":"opportunity-id","p_cv_document_id":"cv-id","p_note":"Please review my application"}""",
            json.encodeToString(request)
        )
    }

    @Test
    fun trainingRequestsUseOpportunityIdArgument() {
        assertEquals(
            """{"p_opportunity_id":"training-id"}""",
            json.encodeToString(OpportunityIdRequest("training-id"))
        )
    }

    @Test
    fun withdrawalRequestUsesApplicationIdArgument() {
        assertEquals(
            """{"p_application_id":"application-id"}""",
            json.encodeToString(WithdrawApplicationRequest("application-id"))
        )
    }

    @Test
    fun saveRequestUsesCallerGraduateIdAndOpportunityId() {
        assertEquals(
            """{"graduate_id":"authenticated-user-id","opportunity_id":"opportunity-id"}""",
            json.encodeToString(
                SaveOpportunityRequest(
                    graduateId = "authenticated-user-id",
                    opportunityId = "opportunity-id"
                )
            )
        )
    }
}
