package com.alumniconnect.ai.feature.opportunities.domain

import com.alumniconnect.ai.core.common.AppResult

enum class OpportunityType { JOB, INTERNSHIP, TRAINING }
enum class OpportunitySort(val postgrestOrder: String) {
    LATEST("created_at.desc"),
    DEADLINE("deadline.asc.nullslast")
}
data class OpportunityFilter(
    val type: OpportunityType? = null,
    val query: String = "",
    val sort: OpportunitySort = OpportunitySort.LATEST
)
data class OpportunitySkill(val id: String, val importance: Int, val minimumLevel: Int, val required: Boolean)
data class Opportunity(
    val id: String, val type: OpportunityType, val title: String,
    val companyName: String?, val companyVerificationStatus: String?, val description: String,
    val status: String, val location: String?, val attendanceMode: String?,
    val deadline: String?, val startAt: String?, val endAt: String?, val registrationOpensAt: String?,
    val requiresCv: Boolean, val capacity: Int?, val registeredCount: Int, val waitlistEnabled: Boolean,
    val employmentType: String?, val experienceLevel: String?, val minimumQualification: String?,
    val salaryRange: String?, val venue: String?, val targetAudience: String?,
    val skills: List<OpportunitySkill>
)
data class OpportunityPage(val items: List<Opportunity>, val nextOffset: Int, val hasMore: Boolean)
data class CvDocument(val id: String, val fileType: String, val sizeBytes: Int, val uploadedAt: String, val parseStatus: String)
data class Application(
    val id: String, val opportunityId: String, val status: String, val statusSource: String,
    val appliedAt: String, val cvDocumentId: String?, val note: String?
)
data class ApplicationStatusEvent(
    val id: String, val applicationId: String, val oldStatus: String?, val newStatus: String,
    val sourceType: String, val changedAt: String, val note: String?
)
data class TrainingRegistration(
    val id: String, val opportunityId: String, val status: String, val registeredAt: String, val source: String
)
data class RegistrationStatusEvent(
    val id: String, val registrationId: String, val oldStatus: String?, val newStatus: String,
    val sourceType: String, val changedAt: String, val note: String?
)
data class SavedOpportunity(val id: String, val opportunityId: String, val savedAt: String)

interface OpportunitiesRepository {
    suspend fun getOpportunities(filter: OpportunityFilter, offset: Int, limit: Int): AppResult<OpportunityPage>
    suspend fun getOpportunitiesByIds(ids: List<String>): AppResult<List<Opportunity>>
    suspend fun getActiveCvDocuments(): AppResult<List<CvDocument>>
    suspend fun applyForOpportunity(opportunityId: String, cvDocumentId: String?, note: String?): AppResult<Application>
    suspend fun getApplications(limit: Int = 100): AppResult<List<Application>>
    suspend fun getApplicationHistory(limit: Int = 300): AppResult<List<ApplicationStatusEvent>>
    suspend fun withdrawApplication(applicationId: String): AppResult<Application>
    suspend fun registerForTraining(opportunityId: String): AppResult<TrainingRegistration>
    suspend fun getTrainingRegistrations(limit: Int = 100): AppResult<List<TrainingRegistration>>
    suspend fun getRegistrationHistory(limit: Int = 300): AppResult<List<RegistrationStatusEvent>>
    suspend fun cancelTrainingRegistration(opportunityId: String): AppResult<TrainingRegistration>
    suspend fun getSavedOpportunities(limit: Int = 100): AppResult<List<SavedOpportunity>>
    suspend fun saveOpportunity(opportunityId: String): AppResult<Unit>
    suspend fun removeSavedOpportunity(opportunityId: String): AppResult<Unit>
}

fun isApplicationWithdrawable(status: String, source: String): Boolean =
    source != "SEED_SAMPLE" && status in setOf("SUBMITTED", "UNDER_REVIEW", "SHORTLISTED", "INTERVIEW")

fun isTrainingRegistrationActive(status: String): Boolean =
    status == "REGISTERED" || status == "WAITLISTED"
