package com.alumniconnect.ai.feature.opportunities.di

import com.alumniconnect.ai.core.network.ApiClient
import com.alumniconnect.ai.feature.opportunities.data.AuthenticatedUserIdProvider
import com.alumniconnect.ai.feature.opportunities.data.DefaultOpportunitiesRepository
import com.alumniconnect.ai.feature.opportunities.domain.OpportunitiesRepository

interface OpportunitiesFeatureDependencies {
    val opportunitiesRepository: OpportunitiesRepository
}
class DefaultOpportunitiesFeatureDependencies(
    apiClient: ApiClient,
    userIdProvider: AuthenticatedUserIdProvider
) : OpportunitiesFeatureDependencies {
    override val opportunitiesRepository: OpportunitiesRepository =
        DefaultOpportunitiesRepository(apiClient, userIdProvider)
}
