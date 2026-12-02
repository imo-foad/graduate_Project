package com.alumniconnect.ai.feature.opportunities.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alumniconnect.ai.core.common.AppResult
import com.alumniconnect.ai.core.common.error.AppError
import com.alumniconnect.ai.core.common.errorOrNull
import com.alumniconnect.ai.core.common.valueOrNull
import com.alumniconnect.ai.feature.opportunities.domain.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OpportunitiesUiState(
    val opportunities: List<Opportunity> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val nextOffset: Int = 0,
    val error: AppError? = null,
    val query: String = "",
    val filterType: OpportunityType? = null,
    val sort: OpportunitySort = OpportunitySort.LATEST,
    val savedIds: Set<String> = emptySet(),
    val savingOpportunityId: String? = null,
    val selectedOpportunity: Opportunity? = null,
    val detailsLoading: Boolean = false,
    val cvDocuments: List<CvDocument> = emptyList(),
    val cvLoading: Boolean = false,
    val selectedCvId: String? = null,
    val applicationNote: String = "",
    val applying: Boolean = false,
    val lastApplication: Application? = null,
    val registering: Boolean = false,
    val lastRegistration: TrainingRegistration? = null,
    val activityLoading: Boolean = false,
    val activityError: AppError? = null,
    val applications: List<Application> = emptyList(),
    val applicationHistory: List<ApplicationStatusEvent> = emptyList(),
    val registrations: List<TrainingRegistration> = emptyList(),
    val registrationHistory: List<RegistrationStatusEvent> = emptyList(),
    val activityOpportunities: List<Opportunity> = emptyList(),
    val savedOpportunities: List<Opportunity> = emptyList(),
    val withdrawingApplicationId: String? = null,
    val cancellingRegistrationId: String? = null
)

class OpportunitiesViewModel(
    private val repository: OpportunitiesRepository
) : ViewModel() {

    private val mutableState = MutableStateFlow(OpportunitiesUiState())
    val state: StateFlow<OpportunitiesUiState> = mutableState.asStateFlow()
    private var catalogueJob: Job? = null
    private var initialLoadStarted = false

    fun loadInitial() {
        if (initialLoadStarted) return
        initialLoadStarted = true
        loadCatalogue(reset = true)
        loadSavedIds()
    }

    fun refresh() {
        loadCatalogue(reset = true)
    }

    fun setQuery(value: String) {
        mutableState.update { it.copy(query = value) }
    }

    fun search() {
        loadCatalogue(reset = true)
    }

    fun setType(type: OpportunityType?) {
        mutableState.update { it.copy(filterType = type) }
        loadCatalogue(reset = true)
    }

    fun setSort(sort: OpportunitySort) {
        mutableState.update { it.copy(sort = sort) }
        loadCatalogue(reset = true)
    }

    fun loadMore() {
        val current = mutableState.value
        if (current.loading || current.loadingMore || !current.hasMore) return
        loadCatalogue(reset = false)
    }

    private fun loadCatalogue(reset: Boolean) {
        catalogueJob?.cancel()
        val snapshot = mutableState.value
        val offset = if (reset) 0 else snapshot.nextOffset
        catalogueJob = viewModelScope.launch {
            mutableState.update {
                it.copy(loading = reset, loadingMore = !reset, error = null)
            }
            when (val result = repository.getOpportunities(
                OpportunityFilter(snapshot.filterType, snapshot.query, snapshot.sort),
                offset,
                PAGE_SIZE
            )) {
                is AppResult.Success -> {
                    val page = result.value
                    mutableState.update { current ->
                        val merged = if (reset) page.items else mergeById(current.opportunities, page.items)
                        current.copy(
                            opportunities = merged,
                            nextOffset = page.nextOffset,
                            hasMore = page.hasMore,
                            loading = false,
                            loadingMore = false,
                            error = null
                        )
                    }
                }
                is AppResult.Failure -> mutableState.update {
                    it.copy(loading = false, loadingMore = false, error = result.error)
                }
            }
        }
    }

    fun loadOpportunity(opportunityId: String) {
        if (mutableState.value.selectedOpportunity?.id == opportunityId &&
            !mutableState.value.detailsLoading
        ) return
        viewModelScope.launch {
            mutableState.update { it.copy(detailsLoading = true, error = null, selectedOpportunity = null) }
            when (val result = repository.getOpportunitiesByIds(listOf(opportunityId))) {
                is AppResult.Success -> mutableState.update {
                    it.copy(
                        selectedOpportunity = result.value.firstOrNull(),
                        detailsLoading = false,
                        error = if (result.value.isEmpty()) AppError.NotFound() else null
                    )
                }
                is AppResult.Failure -> mutableState.update {
                    it.copy(detailsLoading = false, error = result.error)
                }
            }
        }
    }

    fun loadActiveCvDocuments() {
        viewModelScope.launch {
            mutableState.update { it.copy(cvLoading = true, error = null) }
            when (val result = repository.getActiveCvDocuments()) {
                is AppResult.Success -> mutableState.update {
                    it.copy(cvDocuments = result.value, cvLoading = false)
                }
                is AppResult.Failure -> mutableState.update {
                    it.copy(cvLoading = false, error = result.error)
                }
            }
        }
    }

    fun selectCv(id: String?) {
        mutableState.update { it.copy(selectedCvId = id) }
    }

    fun setApplicationNote(value: String) {
        mutableState.update { it.copy(applicationNote = value) }
    }

    fun submitApplication(opportunityId: String) {
        val current = mutableState.value
        if (current.applying) return
        if (current.selectedOpportunity?.requiresCv == true && current.selectedCvId == null) {
            mutableState.update { it.copy(error = AppError.Validation("CV_REQUIRED")) }
            return
        }
        viewModelScope.launch {
            mutableState.update { it.copy(applying = true, error = null, lastApplication = null) }
            when (val result = repository.applyForOpportunity(
                opportunityId,
                current.selectedCvId,
                current.applicationNote
            )) {
                is AppResult.Success -> mutableState.update {
                    it.copy(applying = false, lastApplication = result.value)
                }
                is AppResult.Failure -> mutableState.update {
                    it.copy(applying = false, error = result.error)
                }
            }
        }
    }

    fun registerForTraining(opportunityId: String) {
        if (mutableState.value.registering) return
        viewModelScope.launch {
            mutableState.update { it.copy(registering = true, error = null, lastRegistration = null) }
            when (val result = repository.registerForTraining(opportunityId)) {
                is AppResult.Success -> mutableState.update {
                    it.copy(registering = false, lastRegistration = result.value)
                }
                is AppResult.Failure -> mutableState.update {
                    it.copy(registering = false, error = result.error)
                }
            }
        }
    }

    fun toggleSaved(opportunityId: String) {
        val current = mutableState.value
        if (current.savingOpportunityId != null) return
        val isSaved = opportunityId in current.savedIds
        viewModelScope.launch {
            mutableState.update { it.copy(savingOpportunityId = opportunityId, error = null) }
            val result = if (isSaved) {
                repository.removeSavedOpportunity(opportunityId)
            } else {
                repository.saveOpportunity(opportunityId)
            }
            when (result) {
                is AppResult.Success -> mutableState.update { state ->
                    val ids = state.savedIds.toMutableSet().apply {
                        if (isSaved) remove(opportunityId) else add(opportunityId)
                    }
                    state.copy(savedIds = ids, savingOpportunityId = null)
                }
                is AppResult.Failure -> mutableState.update {
                    it.copy(savingOpportunityId = null, error = result.error)
                }
            }
        }
    }

    fun loadActivity() {
        viewModelScope.launch {
            mutableState.update { it.copy(activityLoading = true, activityError = null) }
            val result = coroutineScope {
                val applications = async { repository.getApplications() }
                val applicationHistory = async { repository.getApplicationHistory() }
                val registrations = async { repository.getTrainingRegistrations() }
                val registrationHistory = async { repository.getRegistrationHistory() }
                val saved = async { repository.getSavedOpportunities() }
                ActivityResults(
                    applications.await(),
                    applicationHistory.await(),
                    registrations.await(),
                    registrationHistory.await(),
                    saved.await()
                )
            }
            val applicationRows = result.applications.valueOrNull().orEmpty()
            val registrationRows = result.registrations.valueOrNull().orEmpty()
            val savedRows = result.saved.valueOrNull().orEmpty()
            val opportunityIds = (
                applicationRows.map { it.opportunityId } +
                    registrationRows.map { it.opportunityId } +
                    savedRows.map { it.opportunityId }
                ).distinct()
            val opportunities = repository.getOpportunitiesByIds(opportunityIds)
            val opportunityRows = opportunities.valueOrNull().orEmpty()
            val activityError = listOf(
                result.applications.errorOrNull(),
                result.applicationHistory.errorOrNull(),
                result.registrations.errorOrNull(),
                result.registrationHistory.errorOrNull(),
                result.saved.errorOrNull(),
                opportunities.errorOrNull()
            ).firstOrNull { it != null }

            mutableState.update {
                it.copy(
                    activityLoading = false,
                    activityError = activityError,
                    applications = applicationRows,
                    applicationHistory = result.applicationHistory.valueOrNull().orEmpty(),
                    registrations = registrationRows,
                    registrationHistory = result.registrationHistory.valueOrNull().orEmpty(),
                    activityOpportunities = opportunityRows,
                    savedOpportunities = opportunityRows.filter { row ->
                        savedRows.any { saved -> saved.opportunityId == row.id }
                    },
                    savedIds = savedRows.map { saved -> saved.opportunityId }.toSet()
                )
            }
        }
    }

    fun withdrawApplication(applicationId: String) {
        if (mutableState.value.withdrawingApplicationId != null) return
        viewModelScope.launch {
            mutableState.update { it.copy(withdrawingApplicationId = applicationId, activityError = null) }
            when (val result = repository.withdrawApplication(applicationId)) {
                is AppResult.Success -> {
                    mutableState.update { it.copy(withdrawingApplicationId = null) }
                    loadActivity()
                }
                is AppResult.Failure -> mutableState.update {
                    it.copy(withdrawingApplicationId = null, activityError = result.error)
                }
            }
        }
    }

    fun cancelRegistration(opportunityId: String) {
        if (mutableState.value.cancellingRegistrationId != null) return
        viewModelScope.launch {
            mutableState.update { it.copy(cancellingRegistrationId = opportunityId, activityError = null) }
            when (val result = repository.cancelTrainingRegistration(opportunityId)) {
                is AppResult.Success -> {
                    mutableState.update { it.copy(cancellingRegistrationId = null) }
                    loadActivity()
                }
                is AppResult.Failure -> mutableState.update {
                    it.copy(cancellingRegistrationId = null, activityError = result.error)
                }
            }
        }
    }

    fun clearError() {
        mutableState.update { it.copy(error = null, activityError = null) }
    }

    fun clearApplicationResult() {
        mutableState.update { it.copy(lastApplication = null) }
    }

    private fun loadSavedIds() {
        viewModelScope.launch {
            when (val result = repository.getSavedOpportunities()) {
                is AppResult.Success -> mutableState.update {
                    it.copy(savedIds = result.value.map(SavedOpportunity::opportunityId).toSet())
                }
                is AppResult.Failure -> Unit
            }
        }
    }

    private fun mergeById(existing: List<Opportunity>, incoming: List<Opportunity>): List<Opportunity> {
        val values = LinkedHashMap<String, Opportunity>(existing.size + incoming.size)
        existing.forEach { values[it.id] = it }
        incoming.forEach { values[it.id] = it }
        return values.values.toList()
    }

    private data class ActivityResults(
        val applications: AppResult<List<Application>>,
        val applicationHistory: AppResult<List<ApplicationStatusEvent>>,
        val registrations: AppResult<List<TrainingRegistration>>,
        val registrationHistory: AppResult<List<RegistrationStatusEvent>>,
        val saved: AppResult<List<SavedOpportunity>>
    )

    private companion object {
        const val PAGE_SIZE = 20
    }
}
