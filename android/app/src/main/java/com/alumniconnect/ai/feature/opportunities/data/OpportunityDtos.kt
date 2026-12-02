package com.alumniconnect.ai.feature.opportunities.data

import com.alumniconnect.ai.feature.opportunities.domain.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OpportunityDto(
    val id: String, val type: String, val title: String,
    @SerialName("company_name") val companyName: String? = null,
    @SerialName("company_verification_status") val companyVerificationStatus: String? = null,
    val description: String = "", val status: String, val location: String? = null,
    @SerialName("attendance_mode") val attendanceMode: String? = null,
    val deadline: String? = null,
    @SerialName("start_at") val startAt: String? = null,
    @SerialName("end_at") val endAt: String? = null,
    @SerialName("registration_opens_at") val registrationOpensAt: String? = null,
    @SerialName("requires_cv") val requiresCv: Boolean = false,
    val capacity: Int? = null,
    @SerialName("registered_count") val registeredCount: Int = 0,
    @SerialName("waitlist_enabled") val waitlistEnabled: Boolean = false,
    @SerialName("job_details") val jobDetails: JobDetailsDto? = null,
    @SerialName("event_details") val eventDetails: EventDetailsDto? = null,
    @SerialName("opportunity_skills") val skills: List<OpportunitySkillDto> = emptyList()
)
@Serializable
internal data class JobDetailsDto(
    @SerialName("employment_type") val employmentType: String? = null,
    @SerialName("experience_level") val experienceLevel: String? = null,
    @SerialName("minimum_qualification") val minimumQualification: String? = null,
    @SerialName("salary_range") val salaryRange: String? = null
)
@Serializable
internal data class EventDetailsDto(val venue: String? = null, @SerialName("target_audience") val targetAudience: String? = null)
@Serializable
internal data class OpportunitySkillDto(
    @SerialName("skill_id") val skillId: String, val importance: Int = 3,
    @SerialName("minimum_level") val minimumLevel: Int = 1,
    @SerialName("is_required") val isRequired: Boolean = false
)
@Serializable
internal data class CvDocumentDto(
    val id: String, @SerialName("file_type") val fileType: String,
    @SerialName("size_bytes") val sizeBytes: Int, @SerialName("uploaded_at") val uploadedAt: String,
    @SerialName("parse_status") val parseStatus: String, @SerialName("is_active") val isActive: Boolean
)
@Serializable
internal data class ApplicationDto(
    val id: String, @SerialName("opportunity_id") val opportunityId: String,
    val status: String, @SerialName("status_source") val statusSource: String,
    @SerialName("applied_at") val appliedAt: String,
    @SerialName("cv_document_id") val cvDocumentId: String? = null, val note: String? = null
)
@Serializable
internal data class ApplicationStatusEventDto(
    val id: String, @SerialName("application_id") val applicationId: String,
    @SerialName("old_status") val oldStatus: String? = null,
    @SerialName("new_status") val newStatus: String,
    @SerialName("source_type") val sourceType: String,
    @SerialName("changed_at") val changedAt: String, val note: String? = null
)
@Serializable
internal data class TrainingRegistrationDto(
    val id: String, @SerialName("opportunity_id") val opportunityId: String, val status: String,
    @SerialName("registered_at") val registeredAt: String, val source: String
)
@Serializable
internal data class RegistrationStatusEventDto(
    val id: String, @SerialName("registration_id") val registrationId: String,
    @SerialName("old_status") val oldStatus: String? = null,
    @SerialName("new_status") val newStatus: String,
    @SerialName("source_type") val sourceType: String,
    @SerialName("changed_at") val changedAt: String, val note: String? = null
)
@Serializable
internal data class SavedOpportunityDto(
    val id: String, @SerialName("opportunity_id") val opportunityId: String,
    @SerialName("saved_at") val savedAt: String
)
@Serializable
internal data class SaveOpportunityRequest(
    @SerialName("graduate_id") val graduateId: String,
    @SerialName("opportunity_id") val opportunityId: String
)
@Serializable
internal data class ApplyForJobRequest(
    @SerialName("p_opportunity_id") val opportunityId: String,
    @SerialName("p_cv_document_id") val cvDocumentId: String? = null,
    @SerialName("p_note") val note: String? = null
)
@Serializable
internal data class OpportunityIdRequest(@SerialName("p_opportunity_id") val opportunityId: String)
@Serializable
internal data class WithdrawApplicationRequest(@SerialName("p_application_id") val applicationId: String)

internal fun OpportunityDto.toDomain(): Opportunity {
    val supportedType = OpportunityType.values().firstOrNull { it.name == type }
        ?: error("Unsupported opportunity type in active API response")
    return Opportunity(
        id, supportedType, title, companyName, companyVerificationStatus, description, status,
        location, attendanceMode, deadline, startAt, endAt, registrationOpensAt, requiresCv,
        capacity, registeredCount, waitlistEnabled, jobDetails?.employmentType,
        jobDetails?.experienceLevel, jobDetails?.minimumQualification, jobDetails?.salaryRange,
        eventDetails?.venue, eventDetails?.targetAudience,
        skills.map { OpportunitySkill(it.skillId, it.importance, it.minimumLevel, it.isRequired) }
    )
}
internal fun CvDocumentDto.toDomain() = CvDocument(id, fileType, sizeBytes, uploadedAt, parseStatus)
internal fun ApplicationDto.toDomain() = Application(id, opportunityId, status, statusSource, appliedAt, cvDocumentId, note)
internal fun ApplicationStatusEventDto.toDomain() = ApplicationStatusEvent(id, applicationId, oldStatus, newStatus, sourceType, changedAt, note)
internal fun TrainingRegistrationDto.toDomain() = TrainingRegistration(id, opportunityId, status, registeredAt, source)
internal fun RegistrationStatusEventDto.toDomain() = RegistrationStatusEvent(id, registrationId, oldStatus, newStatus, sourceType, changedAt, note)
internal fun SavedOpportunityDto.toDomain() = SavedOpportunity(id, opportunityId, savedAt)
