package com.alumniconnect.ai.feature.opportunities.data

import com.alumniconnect.ai.core.common.AppResult
import com.alumniconnect.ai.core.common.error.AppError
import com.alumniconnect.ai.core.common.map
import com.alumniconnect.ai.core.network.ApiClient
import com.alumniconnect.ai.feature.opportunities.domain.*
import io.ktor.client.request.headers
import io.ktor.client.request.url
import io.ktor.http.HttpHeaders

fun interface AuthenticatedUserIdProvider {
    suspend fun currentUserId(): String?
}

class DefaultOpportunitiesRepository(
    private val api: ApiClient,
    private val userIdProvider: AuthenticatedUserIdProvider
) : OpportunitiesRepository {

    override suspend fun getOpportunities(
        filter: OpportunityFilter, offset: Int, limit: Int
    ): AppResult<OpportunityPage> = api.get<List<OpportunityDto>>(OPPORTUNITIES_PATH) {
        url.parameters.append("select", OPPORTUNITY_SELECT)
        url.parameters.append("limit", (limit + 1).toString())
        url.parameters.append("offset", offset.toString())
        url.parameters.append("order", filter.sort.postgrestOrder)
        filter.type?.let { type -> url.parameters.append("type", "eq." + type.name) }
        filter.query.trim().takeIf(String::isNotEmpty)?.let { query ->
            val safeTerm = query.replace(",", " ").replace("(", " ").replace(")", " ").replace("*", " ")
            url.parameters.append("or", "(title.ilike.*$safeTerm*,company_name.ilike.*$safeTerm*)")
        }
    }.map { rows ->
        val pageRows = rows.take(limit)
        OpportunityPage(pageRows.map(OpportunityDto::toDomain), offset + pageRows.size, rows.size > limit)
    }

    override suspend fun getOpportunitiesByIds(ids: List<String>): AppResult<List<Opportunity>> {
        if (ids.isEmpty()) return AppResult.Success(emptyList())
        val filter = "in.(" + ids.joinToString(",") + ")"
        return api.get<List<OpportunityDto>>(OPPORTUNITIES_PATH) {
            url.parameters.append("select", OPPORTUNITY_SELECT)
            url.parameters.append("id", filter)
            url.parameters.append("limit", ids.size.toString())
        }.map { rows -> rows.map(OpportunityDto::toDomain) }
    }

    override suspend fun getActiveCvDocuments(): AppResult<List<CvDocument>> =
        api.get<List<CvDocumentDto>>("rest/v1/cv_documents") {
            url.parameters.append("select", "id,file_type,size_bytes,uploaded_at,parse_status,is_active")
            url.parameters.append("is_active", "eq.true")
            url.parameters.append("parse_status", "eq.DONE")
            url.parameters.append("order", "uploaded_at.desc")
            url.parameters.append("limit", "20")
        }.map { rows -> rows.filter(CvDocumentDto::isActive).map(CvDocumentDto::toDomain) }

    override suspend fun applyForOpportunity(
        opportunityId: String, cvDocumentId: String?, note: String?
    ): AppResult<Application> = api.post<ApplyForJobRequest, ApplicationDto>(
        "rest/v1/rpc/apply_for_job",
        ApplyForJobRequest(opportunityId, cvDocumentId, note?.trim()?.takeIf(String::isNotEmpty))
    ).map(ApplicationDto::toDomain)

    override suspend fun getApplications(limit: Int): AppResult<List<Application>> =
        api.get<List<ApplicationDto>>("rest/v1/applications") {
            url.parameters.append("select", "id,opportunity_id,status,status_source,applied_at,cv_document_id,note")
            url.parameters.append("order", "applied_at.desc")
            url.parameters.append("limit", limit.toString())
        }.map { rows -> rows.map(ApplicationDto::toDomain) }

    override suspend fun getApplicationHistory(limit: Int): AppResult<List<ApplicationStatusEvent>> =
        api.get<List<ApplicationStatusEventDto>>("rest/v1/application_status_history") {
            url.parameters.append("select", "id,application_id,old_status,new_status,source_type,changed_at,note")
            url.parameters.append("order", "changed_at.asc")
            url.parameters.append("limit", limit.toString())
        }.map { rows -> rows.map(ApplicationStatusEventDto::toDomain) }

    override suspend fun withdrawApplication(applicationId: String): AppResult<Application> =
        api.post<WithdrawApplicationRequest, ApplicationDto>(
            "rest/v1/rpc/withdraw_application", WithdrawApplicationRequest(applicationId)
        ).map(ApplicationDto::toDomain)

    override suspend fun registerForTraining(opportunityId: String): AppResult<TrainingRegistration> =
        api.post<OpportunityIdRequest, TrainingRegistrationDto>(
            "rest/v1/rpc/register_for_event", OpportunityIdRequest(opportunityId)
        ).map(TrainingRegistrationDto::toDomain)

    override suspend fun getTrainingRegistrations(limit: Int): AppResult<List<TrainingRegistration>> =
        api.get<List<TrainingRegistrationDto>>("rest/v1/event_registrations") {
            url.parameters.append("select", "id,opportunity_id,status,registered_at,source")
            url.parameters.append("order", "registered_at.desc")
            url.parameters.append("limit", limit.toString())
        }.map { rows -> rows.map(TrainingRegistrationDto::toDomain) }

    override suspend fun getRegistrationHistory(limit: Int): AppResult<List<RegistrationStatusEvent>> =
        api.get<List<RegistrationStatusEventDto>>("rest/v1/event_registration_status_history") {
            url.parameters.append("select", "id,registration_id,old_status,new_status,source_type,changed_at,note")
            url.parameters.append("order", "changed_at.asc")
            url.parameters.append("limit", limit.toString())
        }.map { rows -> rows.map(RegistrationStatusEventDto::toDomain) }

    override suspend fun cancelTrainingRegistration(opportunityId: String): AppResult<TrainingRegistration> =
        api.post<OpportunityIdRequest, TrainingRegistrationDto>(
            "rest/v1/rpc/cancel_event_registration", OpportunityIdRequest(opportunityId)
        ).map(TrainingRegistrationDto::toDomain)

    override suspend fun getSavedOpportunities(limit: Int): AppResult<List<SavedOpportunity>> =
        api.get<List<SavedOpportunityDto>>("rest/v1/saved_opportunities") {
            url.parameters.append("select", "id,opportunity_id,saved_at")
            url.parameters.append("order", "saved_at.desc")
            url.parameters.append("limit", limit.toString())
        }.map { rows -> rows.map(SavedOpportunityDto::toDomain) }

    override suspend fun saveOpportunity(opportunityId: String): AppResult<Unit> {
        val userId = userIdProvider.currentUserId()?.takeIf(String::isNotBlank)
            ?: return AppResult.Failure(AppError.Unauthorized)
        return api.post<SaveOpportunityRequest, List<SavedOpportunityDto>>(
            "rest/v1/saved_opportunities", SaveOpportunityRequest(userId, opportunityId)
        ) {
            headers { append(HttpHeaders.Prefer, "return=representation") }
        }.map { Unit }
    }

    override suspend fun removeSavedOpportunity(opportunityId: String): AppResult<Unit> =
        api.delete<List<SavedOpportunityDto>>("rest/v1/saved_opportunities") {
            url.parameters.append("opportunity_id", "eq.$opportunityId")
            url.parameters.append("select", "id,opportunity_id,saved_at")
            headers { append(HttpHeaders.Prefer, "return=representation") }
        }.map { Unit }

    private companion object {
        const val OPPORTUNITIES_PATH = "rest/v1/opportunities"
        const val OPPORTUNITY_SELECT =
            "id,type,title,company_name,company_verification_status,description,status,location," +
                "attendance_mode,deadline,start_at,end_at,registration_opens_at,requires_cv,capacity," +
                "registered_count,waitlist_enabled,job_details(employment_type,experience_level," +
                "minimum_qualification,salary_range),event_details(venue,target_audience)," +
                "opportunity_skills(skill_id,importance,minimum_level,is_required)"
    }
}
