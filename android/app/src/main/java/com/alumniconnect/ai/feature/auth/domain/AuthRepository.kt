package com.alumniconnect.ai.feature.auth.domain

import com.alumniconnect.ai.core.common.AppResult
import com.alumniconnect.ai.domain.model.AccountTokens
import com.alumniconnect.ai.domain.model.SessionState
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val sessionState: StateFlow<SessionState>
    val identitiesUnavailable: StateFlow<Boolean>
    val identities: StateFlow<List<HumanIdentity>>

    suspend fun restoreSession(): AppResult<Unit>

    suspend fun signIn(identifier: String, password: String): AppResult<List<HumanIdentity>>

    suspend fun register(draft: RegistrationDraft): AppResult<RegistrationReceipt>

    suspend fun resendConfirmation(draft: RegistrationDraft): AppResult<RegistrationReceipt>

    suspend fun finalizeRegistration(tokens: AccountTokens): AppResult<List<HumanIdentity>>

    suspend fun currentAccessToken(): String?

    suspend fun logout(): AppResult<Unit>
}
