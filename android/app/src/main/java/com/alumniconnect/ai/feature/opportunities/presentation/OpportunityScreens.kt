package com.alumniconnect.ai.feature.opportunities.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alumniconnect.ai.R
import com.alumniconnect.ai.core.common.error.AppError
import com.alumniconnect.ai.core.designsystem.component.AppButton
import com.alumniconnect.ai.core.designsystem.component.AppButtonSize
import com.alumniconnect.ai.core.designsystem.component.AppButtonVariant
import com.alumniconnect.ai.core.designsystem.component.AppCard
import com.alumniconnect.ai.core.designsystem.component.AppEmptyState
import com.alumniconnect.ai.core.designsystem.component.AppErrorView
import com.alumniconnect.ai.core.designsystem.component.AppLoadingIndicator
import com.alumniconnect.ai.core.designsystem.component.AppStatusChip
import com.alumniconnect.ai.core.designsystem.component.AppStatusTone
import com.alumniconnect.ai.core.designsystem.component.AppTopBar
import com.alumniconnect.ai.core.designsystem.token.AppSpacing
import com.alumniconnect.ai.core.designsystem.token.LocalAppPalette
import com.alumniconnect.ai.core.localization.appString
import com.alumniconnect.ai.feature.opportunities.domain.Application
import com.alumniconnect.ai.feature.opportunities.domain.Opportunity
import com.alumniconnect.ai.feature.opportunities.domain.OpportunityType
import com.alumniconnect.ai.feature.opportunities.domain.TrainingRegistration
import com.alumniconnect.ai.feature.opportunities.domain.isApplicationWithdrawable
import com.alumniconnect.ai.feature.opportunities.domain.isTrainingRegistrationActive
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun OpportunitiesListScreen(
    viewModel: OpportunitiesViewModel,
    onOpenOpportunity: (String) -> Unit,
    onOpenActivity: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val palette = LocalAppPalette.current
    LaunchedEffect(Unit) { viewModel.loadInitial() }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = AppSpacing.screenGutter),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        AppTopBar(
            title = appString(R.string.opportunities_title),
            actions = {
                TextButton(onClick = onOpenActivity) {
                    Text(appString(R.string.opportunities_my_activity))
                }
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text(appString(R.string.opportunities_search)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.search() })
            )
            AppButton(
                text = appString(R.string.action_search),
                onClick = viewModel::search,
                size = AppButtonSize.Small
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
        ) {
            FilterChip(
                selected = state.filterType == null,
                onClick = { viewModel.setType(null) },
                label = { Text(appString(R.string.opportunities_all)) }
            )
            FilterChip(
                selected = state.filterType == OpportunityType.JOB,
                onClick = { viewModel.setType(OpportunityType.JOB) },
                label = { Text(appString(R.string.opportunities_jobs)) }
            )
            FilterChip(
                selected = state.filterType == OpportunityType.INTERNSHIP,
                onClick = { viewModel.setType(OpportunityType.INTERNSHIP) },
                label = { Text(appString(R.string.opportunities_internships)) }
            )
            FilterChip(
                selected = state.filterType == OpportunityType.TRAINING,
                onClick = { viewModel.setType(OpportunityType.TRAINING) },
                label = { Text(appString(R.string.opportunities_training)) }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = state.sort.name == "LATEST",
                onClick = { viewModel.setSort(com.alumniconnect.ai.feature.opportunities.domain.OpportunitySort.LATEST) },
                label = { Text(appString(R.string.opportunities_latest)) }
            )
            FilterChip(
                selected = state.sort.name == "DEADLINE",
                onClick = { viewModel.setSort(com.alumniconnect.ai.feature.opportunities.domain.OpportunitySort.DEADLINE) },
                label = { Text(appString(R.string.opportunities_deadline)) }
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = viewModel::refresh) {
                Text(appString(R.string.action_refresh))
            }
        }
        Text(
            text = appString(R.string.opportunities_open_count, state.opportunities.size),
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkTertiary
        )
        if (state.error != null && state.opportunities.isNotEmpty()) {
            AppErrorView(
                error = state.error ?: AppError.Unknown,
                onRetry = viewModel::clearError
            )
        }
        when {
            state.loading && state.opportunities.isEmpty() -> AppLoadingIndicator(
                modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
                size = 30.dp
            )
            state.error != null && state.opportunities.isEmpty() -> AppErrorView(
                error = state.error ?: AppError.Unknown,
                onRetry = viewModel::refresh
            )
            state.opportunities.isEmpty() -> AppEmptyState(
                title = appString(R.string.opportunities_empty_title),
                description = appString(R.string.opportunities_empty_body)
            )
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = AppSpacing.xl)
            ) {
                items(state.opportunities, key = Opportunity::id) { opportunity ->
                    OpportunityCard(
                        opportunity = opportunity,
                        saved = opportunity.id in state.savedIds,
                        saving = state.savingOpportunityId == opportunity.id,
                        onOpen = { onOpenOpportunity(opportunity.id) },
                        onToggleSaved = { viewModel.toggleSaved(opportunity.id) }
                    )
                }
                item {
                    if (state.loadingMore) {
                        AppLoadingIndicator(Modifier.fillMaxWidth().padding(12.dp))
                    } else if (state.hasMore) {
                        AppButton(
                            text = appString(R.string.action_load_more),
                            onClick = viewModel::loadMore,
                            variant = AppButtonVariant.Secondary,
                            fillMaxWidth = true
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OpportunityCard(
    opportunity: Opportunity,
    saved: Boolean,
    saving: Boolean,
    onOpen: () -> Unit,
    onToggleSaved: () -> Unit
) {
    val palette = LocalAppPalette.current
    AppCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
            AppCardInitial(opportunity.companyName)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    opportunity.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOfNotNull(opportunity.companyName, opportunity.location).joinToString(" · ")
                        .ifBlank { appString(R.string.opportunities_company_not_provided) },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkTertiary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    AppStatusChip(
                        appString(typeLabel(opportunity.type)),
                        tone = if (opportunity.type == OpportunityType.TRAINING) AppStatusTone.Info else AppStatusTone.Neutral
                    )
                    if (opportunity.companyVerificationStatus == "VERIFIED") {
                        AppStatusChip(appString(R.string.opportunities_verified), tone = AppStatusTone.Success)
                    }
                    if (opportunity.requiresCv) {
                        AppStatusChip(appString(R.string.opportunities_cv_required), tone = AppStatusTone.Warning)
                    }
                }
            }
            TextButton(enabled = !saving, onClick = onToggleSaved) {
                Text(if (saved) appString(R.string.opportunities_saved) else appString(R.string.opportunities_save))
            }
        }
        androidx.compose.material3.HorizontalDivider(
            modifier = Modifier.padding(vertical = AppSpacing.sm),
            color = palette.lineSubtle
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(appString(R.string.opportunities_deadline_label), style = MaterialTheme.typography.labelSmall, color = palette.inkTertiary)
                Text(formatDate(opportunity.deadline), style = MaterialTheme.typography.labelMedium, color = palette.ink)
            }
            AppStatusChip(
                text = appString(if (opportunity.status == "ACTIVE") R.string.opportunities_open else R.string.opportunities_closed),
                tone = if (opportunity.status == "ACTIVE") AppStatusTone.Success else AppStatusTone.Neutral
            )
        }
    }
}

@Composable
private fun AppCardInitial(companyName: String?) {
    val palette = LocalAppPalette.current
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(42.dp)
            .then(
                Modifier
                    .padding(0.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(11.dp),
            color = palette.paperSecondary
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.size(42.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    companyName?.firstOrNull()?.uppercase() ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink
                )
            }
        }
    }
}

@Composable
fun OpportunityDetailScreen(
    opportunityId: String,
    viewModel: OpportunitiesViewModel,
    onBack: () -> Unit,
    onApply: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val palette = LocalAppPalette.current
    LaunchedEffect(opportunityId) { viewModel.loadOpportunity(opportunityId) }
    val opportunity = state.selectedOpportunity?.takeIf { it.id == opportunityId }

    Column(modifier = Modifier.fillMaxSize()) {
        AppTopBar(
            title = appString(R.string.opportunities_detail_title),
            onBack = onBack,
            showDivider = true,
            actions = {
                TextButton(
                    onClick = { viewModel.toggleSaved(opportunityId) },
                    enabled = state.savingOpportunityId != opportunityId
                ) {
                    Text(
                        appString(
                            if (opportunityId in state.savedIds) R.string.opportunities_saved
                            else R.string.opportunities_save
                        )
                    )
                }
            }
        )
        when {
            state.detailsLoading || opportunity == null && state.error == null -> AppLoadingIndicator(
                Modifier.fillMaxWidth().padding(top = 40.dp),
                size = 30.dp
            )
            opportunity == null && state.error != null -> AppErrorView(
                state.error ?: AppError.Unknown,
                onRetry = { viewModel.loadOpportunity(opportunityId) }
            )
            opportunity != null -> {
                state.error?.let { error ->
                    AppErrorView(error, onRetry = { viewModel.clearError() })
                }
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = AppSpacing.screenGutter, vertical = AppSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                        AppCardInitial(opportunity.companyName)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(opportunity.companyName ?: appString(R.string.opportunities_company_not_provided), style = MaterialTheme.typography.titleMedium)
                            if (opportunity.companyVerificationStatus == "VERIFIED") {
                                AppStatusChip(appString(R.string.opportunities_verified), tone = AppStatusTone.Success)
                            }
                        }
                    }
                    Text(opportunity.title, style = MaterialTheme.typography.headlineSmall, color = palette.ink)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                    ) {
                        AppStatusChip(appString(typeLabel(opportunity.type)), tone = AppStatusTone.Info)
                        opportunity.location?.let { AppStatusChip(it) }
                        opportunity.attendanceMode?.let { AppStatusChip(attendanceLabel(it)) }
                        opportunity.employmentType?.let { AppStatusChip(employmentLabel(it)) }
                    }
                    AppCard(title = appString(R.string.opportunities_key_details)) {
                        DetailLine(appString(R.string.opportunities_deadline_label), formatDate(opportunity.deadline))
                        if (opportunity.type == OpportunityType.TRAINING) {
                            DetailLine(appString(R.string.opportunities_schedule), formatDate(opportunity.startAt))
                            DetailLine(appString(R.string.opportunities_capacity), capacityLabel(opportunity))
                            DetailLine(
                                appString(R.string.opportunities_waitlist),
                                appString(if (opportunity.waitlistEnabled) R.string.opportunities_waitlist_enabled else R.string.opportunities_waitlist_disabled)
                            )
                            opportunity.venue?.let { DetailLine(appString(R.string.opportunities_venue), it) }
                        } else {
                            DetailLine(
                                appString(R.string.opportunities_cv_requirement),
                                appString(if (opportunity.requiresCv) R.string.opportunities_cv_required else R.string.opportunities_cv_optional)
                            )
                            opportunity.experienceLevel?.let { DetailLine(appString(R.string.opportunities_experience), it) }
                            opportunity.minimumQualification?.let { DetailLine(appString(R.string.opportunities_qualification), it) }
                            opportunity.salaryRange?.let { DetailLine(appString(R.string.opportunities_salary), it) }
                        }
                    }
                    if (opportunity.skills.isNotEmpty()) {
                        AppCard(title = appString(R.string.opportunities_skills)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                            ) {
                                opportunity.skills.forEach { skill ->
                                    AppStatusChip(
                                        text = skill.id + if (skill.required) " · " + appString(R.string.opportunities_required) else "",
                                        tone = if (skill.required) AppStatusTone.Info else AppStatusTone.Neutral
                                    )
                                }
                            }
                        }
                    }
                    AppCard(title = appString(R.string.opportunities_description)) {
                        Text(opportunity.description, style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                    }
                    if (state.lastRegistration?.opportunityId == opportunity.id) {
                        AppCard {
                            AppStatusChip(
                                appString(if (state.lastRegistration?.status == "REGISTERED") R.string.training_registered else R.string.training_waitlisted),
                                tone = if (state.lastRegistration?.status == "REGISTERED") AppStatusTone.Success else AppStatusTone.Warning
                            )
                            Text(appString(R.string.training_registration_result), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(AppSpacing.screenGutter),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppButton(
                        text = appString(R.string.opportunities_save),
                        onClick = { viewModel.toggleSaved(opportunity.id) },
                        variant = AppButtonVariant.Secondary,
                        enabled = state.savingOpportunityId != opportunity.id
                    )
                    if (opportunity.type == OpportunityType.TRAINING) {
                        AppButton(
                            text = appString(R.string.training_register),
                            onClick = { viewModel.registerForTraining(opportunity.id) },
                            modifier = Modifier.weight(1f),
                            enabled = opportunity.status == "ACTIVE" &&
                                !state.registering &&
                                state.lastRegistration?.let {
                                    it.opportunityId != opportunity.id || it.status == "CANCELLED"
                                } != false
                        )
                    } else {
                        AppButton(
                            text = appString(R.string.application_apply),
                            onClick = { onApply(opportunity.id) },
                            modifier = Modifier.weight(1f),
                            enabled = opportunity.status == "ACTIVE"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = AppSpacing.xs),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
        Text(value, style = MaterialTheme.typography.bodySmall, color = palette.ink, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ApplyForOpportunityScreen(
    opportunityId: String,
    viewModel: OpportunitiesViewModel,
    onBack: () -> Unit,
    onSubmitted: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val palette = LocalAppPalette.current
    LaunchedEffect(opportunityId) {
        viewModel.clearApplicationResult()
        viewModel.loadOpportunity(opportunityId)
        viewModel.loadActiveCvDocuments()
    }
    LaunchedEffect(state.lastApplication?.id) {
        if (state.lastApplication != null) {
            viewModel.clearApplicationResult()
            onSubmitted()
        }
    }
    val opportunity = state.selectedOpportunity?.takeIf { it.id == opportunityId }

    Column(modifier = Modifier.fillMaxSize()) {
        AppTopBar(
            title = appString(R.string.application_apply_title),
            onBack = onBack,
            showDivider = true
        )
        if (opportunity == null) {
            if (state.error != null) AppErrorView(state.error ?: AppError.Unknown, onRetry = { viewModel.loadOpportunity(opportunityId) })
            else AppLoadingIndicator(Modifier.fillMaxWidth().padding(top = 40.dp))
        } else {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(AppSpacing.screenGutter),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
            ) {
                AppCard {
                    Text(opportunity.title, style = MaterialTheme.typography.titleMedium, color = palette.ink)
                    Text(opportunity.companyName ?: appString(R.string.opportunities_company_not_provided), style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                    AppStatusChip(appString(typeLabel(opportunity.type)), tone = AppStatusTone.Info)
                }
                AppCard(title = appString(R.string.application_cv_title)) {
                    Text(
                        appString(if (opportunity.requiresCv) R.string.application_cv_required else R.string.application_cv_optional),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    if (state.cvLoading) {
                        AppLoadingIndicator(Modifier.fillMaxWidth().padding(12.dp))
                    } else if (state.cvDocuments.isEmpty()) {
                        Text(appString(R.string.application_no_active_cv), style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                    } else {
                        if (!opportunity.requiresCv) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = state.selectedCvId == null,
                                    onClick = { viewModel.selectCv(null) }
                                )
                                Text(appString(R.string.application_without_cv), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        state.cvDocuments.forEach { cv ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = state.selectedCvId == cv.id,
                                    onClick = { viewModel.selectCv(cv.id) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        cv.fileType.uppercase(LocalLocale.current.platformLocale) + " · " + (cv.sizeBytes / 1024) + " KB",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        appString(R.string.application_cv_uploaded, formatDate(cv.uploadedAt)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkTertiary
                                    )
                                }
                            }
                        }
                    }
                    if (opportunity.requiresCv && state.cvDocuments.isEmpty() && !state.cvLoading) {
                        Text(
                            appString(R.string.application_cv_phase4_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.error
                        )
                    }
                }
                AppCard(title = appString(R.string.application_note_title)) {
                    OutlinedTextField(
                        value = state.applicationNote,
                        onValueChange = viewModel::setApplicationNote,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 5,
                        placeholder = { Text(appString(R.string.application_note_placeholder)) }
                    )
                }
                state.error?.let { AppErrorView(it, onRetry = { viewModel.clearError() }) }
            }
            AppButton(
                text = appString(R.string.application_submit),
                onClick = { viewModel.submitApplication(opportunityId) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.screenGutter, vertical = AppSpacing.md),
                enabled = !state.applying && !state.cvLoading &&
                    (!opportunity.requiresCv || state.selectedCvId != null),
                fillMaxWidth = true
            )
        }
    }
}

private enum class ActivityTab { APPLICATIONS, TRAINING, SAVED }

@Composable
fun MyActivityScreen(
    viewModel: OpportunitiesViewModel,
    onBack: () -> Unit,
    onOpenOpportunity: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val palette = LocalAppPalette.current
    var selectedTab by remember { mutableStateOf(ActivityTab.APPLICATIONS) }
    var pendingWithdraw by remember { mutableStateOf<Application?>(null) }
    var pendingCancel by remember { mutableStateOf<TrainingRegistration?>(null) }

    LaunchedEffect(Unit) { viewModel.loadActivity() }

    Column(modifier = Modifier.fillMaxSize()) {
        AppTopBar(title = appString(R.string.opportunities_my_activity), onBack = onBack, showDivider = true)
        TabRow(selectedTabIndex = selectedTab.ordinal) {
            Tab(
                selected = selectedTab == ActivityTab.APPLICATIONS,
                onClick = { selectedTab = ActivityTab.APPLICATIONS },
                text = { Text(appString(R.string.activity_applications)) }
            )
            Tab(
                selected = selectedTab == ActivityTab.TRAINING,
                onClick = { selectedTab = ActivityTab.TRAINING },
                text = { Text(appString(R.string.activity_training)) }
            )
            Tab(
                selected = selectedTab == ActivityTab.SAVED,
                onClick = { selectedTab = ActivityTab.SAVED },
                text = { Text(appString(R.string.activity_saved)) }
            )
        }
        if (state.activityLoading) {
            AppLoadingIndicator(Modifier.fillMaxWidth().padding(32.dp), size = 28.dp)
        } else if (state.activityError != null) {
            AppErrorView(
                state.activityError ?: AppError.Unknown,
                onRetry = viewModel::loadActivity
            )
        } else {
            val opportunitiesById = remember(state.activityOpportunities) {
                state.activityOpportunities.associateBy(Opportunity::id)
            }
            when (selectedTab) {
                ActivityTab.APPLICATIONS -> {
                    if (state.applications.isEmpty()) {
                        AppEmptyState(
                            appString(R.string.activity_no_applications),
                            appString(R.string.activity_no_applications_body)
                        )
                    } else LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(AppSpacing.screenGutter),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                    ) {
                        items(state.applications, key = Application::id) { application ->
                            val opportunity = opportunitiesById[application.opportunityId]
                            AppCard {
                                Text(opportunity?.title ?: appString(R.string.opportunities_title), style = MaterialTheme.typography.titleMedium)
                                Text(opportunity?.companyName.orEmpty(), style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                                AppStatusChip(applicationStatusLabel(application.status), tone = applicationStatusTone(application.status))
                                Text(
                                    appString(R.string.activity_applied_at, formatDate(application.appliedAt)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkTertiary
                                )
                                val history = state.applicationHistory.filter { it.applicationId == application.id }
                                if (history.isNotEmpty()) {
                                    Spacer(Modifier.height(AppSpacing.xs))
                                    Text(appString(R.string.activity_status_history), style = MaterialTheme.typography.labelMedium)
                                    history.forEach { event ->
                                        Text(
                                            applicationStatusLabel(event.newStatus) + " · " + formatDate(event.changedAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                        event.note?.takeIf(String::isNotBlank)?.let {
                                            Text(it, style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                                        }
                                    }
                                }
                                if (isApplicationWithdrawable(application.status, application.statusSource)) {
                                    AppButton(
                                        text = appString(R.string.application_withdraw),
                                        onClick = { pendingWithdraw = application },
                                        variant = AppButtonVariant.Danger,
                                        size = AppButtonSize.Small
                                    )
                                } else if (application.status == "WITHDRAWN") {
                                    Text(appString(R.string.application_no_reapply), style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                                }
                            }
                        }
                    }
                }
                ActivityTab.TRAINING -> {
                    if (state.registrations.isEmpty()) {
                        AppEmptyState(
                            appString(R.string.activity_no_training),
                            appString(R.string.activity_no_training_body)
                        )
                    } else LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(AppSpacing.screenGutter),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                    ) {
                        items(state.registrations, key = TrainingRegistration::id) { registration ->
                            val opportunity = opportunitiesById[registration.opportunityId]
                            AppCard {
                                Text(opportunity?.title ?: appString(R.string.opportunities_training), style = MaterialTheme.typography.titleMedium)
                                AppStatusChip(
                                    registrationStatusLabel(registration.status),
                                    tone = if (registration.status == "REGISTERED") AppStatusTone.Success else if (registration.status == "WAITLISTED") AppStatusTone.Warning else AppStatusTone.Neutral
                                )
                                Text(
                                    appString(R.string.activity_registered_at, formatDate(registration.registeredAt)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkTertiary
                                )
                                val history = state.registrationHistory.filter { it.registrationId == registration.id }
                                history.forEach { event ->
                                    Text(
                                        registrationStatusLabel(event.newStatus) + " · " + formatDate(event.changedAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                    event.note?.takeIf(String::isNotBlank)?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                                    }
                                }
                                val canCancel = isTrainingRegistrationActive(registration.status) &&
                                    opportunity?.startAt?.let(::isStartInFuture) == true
                                if (canCancel) {
                                    AppButton(
                                        text = appString(R.string.training_cancel),
                                        onClick = { pendingCancel = registration },
                                        variant = AppButtonVariant.Danger,
                                        size = AppButtonSize.Small
                                    )
                                } else if (registration.status == "REGISTERED" || registration.status == "WAITLISTED") {
                                    Text(appString(R.string.training_cancellation_closed), style = MaterialTheme.typography.bodySmall, color = palette.inkTertiary)
                                }
                            }
                        }
                    }
                }
                ActivityTab.SAVED -> {
                    if (state.savedOpportunities.isEmpty()) {
                        AppEmptyState(
                            appString(R.string.activity_no_saved),
                            appString(R.string.activity_no_saved_body)
                        )
                    } else LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(AppSpacing.screenGutter),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                    ) {
                        items(state.savedOpportunities, key = Opportunity::id) { opportunity ->
                            OpportunityCard(
                                opportunity = opportunity,
                                saved = true,
                                saving = state.savingOpportunityId == opportunity.id,
                                onOpen = { onOpenOpportunity(opportunity.id) },
                                onToggleSaved = { viewModel.toggleSaved(opportunity.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    pendingWithdraw?.let { application ->
        AlertDialog(
            onDismissRequest = { pendingWithdraw = null },
            title = { Text(appString(R.string.application_withdraw)) },
            text = { Text(appString(R.string.application_withdraw_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingWithdraw = null
                    viewModel.withdrawApplication(application.id)
                }) { Text(appString(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingWithdraw = null }) { Text(appString(R.string.action_cancel)) }
            }
        )
    }
    pendingCancel?.let { registration ->
        AlertDialog(
            onDismissRequest = { pendingCancel = null },
            title = { Text(appString(R.string.training_cancel)) },
            text = { Text(appString(R.string.training_cancel_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingCancel = null
                    viewModel.cancelRegistration(registration.opportunityId)
                }) { Text(appString(R.string.action_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingCancel = null }) { Text(appString(R.string.action_cancel)) }
            }
        )
    }
}

@Composable
private fun typeLabel(type: OpportunityType): Int = when (type) {
    OpportunityType.JOB -> R.string.opportunities_jobs
    OpportunityType.INTERNSHIP -> R.string.opportunities_internships
    OpportunityType.TRAINING -> R.string.opportunities_training
}

@Composable
private fun applicationStatusLabel(status: String): String = appString(
    when (status) {
        "SUBMITTED" -> R.string.application_status_submitted
        "UNDER_REVIEW", "SAMPLE_UNDER_REVIEW" -> R.string.application_status_review
        "SHORTLISTED" -> R.string.application_status_shortlisted
        "INTERVIEW", "SAMPLE_INTERVIEW" -> R.string.application_status_interview
        "ACCEPTED", "SAMPLE_ACCEPTED" -> R.string.application_status_accepted
        "REJECTED", "SAMPLE_REJECTED" -> R.string.application_status_rejected
        "WITHDRAWN" -> R.string.application_status_withdrawn
        else -> R.string.application_status_unknown
    }
)

@Composable
private fun registrationStatusLabel(status: String): String = appString(
    when (status) {
        "REGISTERED" -> R.string.training_registered
        "WAITLISTED" -> R.string.training_waitlisted
        "CANCELLED" -> R.string.training_cancelled
        else -> R.string.application_status_unknown
    }
)

private fun applicationStatusTone(status: String): AppStatusTone = when (status) {
    "ACCEPTED", "SAMPLE_ACCEPTED" -> AppStatusTone.Success
    "REJECTED", "WITHDRAWN", "SAMPLE_REJECTED" -> AppStatusTone.Error
    "UNDER_REVIEW", "SHORTLISTED", "INTERVIEW", "SAMPLE_UNDER_REVIEW", "SAMPLE_INTERVIEW" -> AppStatusTone.Info
    else -> AppStatusTone.Neutral
}

private fun attendanceLabel(value: String): String = when (value) {
    "ONLINE" -> "Online"
    "HYBRID" -> "Hybrid"
    "ONSITE" -> "On-site"
    else -> value
}

private fun employmentLabel(value: String): String = when (value) {
    "FULL_TIME" -> "Full-time"
    "PART_TIME" -> "Part-time"
    "CONTRACT" -> "Contract"
    "INTERNSHIP" -> "Internship"
    else -> value
}

@Composable
private fun capacityLabel(opportunity: Opportunity): String {
    val capacity = opportunity.capacity ?: return appString(R.string.opportunities_capacity_unlimited)
    return appString(R.string.opportunities_capacity_value, opportunity.registeredCount, capacity)
}

private fun formatDate(value: String?): String {
    if (value.isNullOrBlank()) return "—"
    val instant = parseInstant(value) ?: return value
    return DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(instant)
}

private fun isStartInFuture(value: String): Boolean =
    parseInstant(value)?.isAfter(Instant.now()) == true

private fun parseInstant(value: String): Instant? =
    runCatching { Instant.parse(value) }.getOrNull()
        ?: runCatching { java.time.OffsetDateTime.parse(value).toInstant() }.getOrNull()
