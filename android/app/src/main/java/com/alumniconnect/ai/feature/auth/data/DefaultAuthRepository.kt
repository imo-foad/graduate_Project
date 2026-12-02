package com.alumniconnect.ai.feature.auth.data

import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.core.common.AppResult
import com.alumniconnect.ai.core.common.error.AppError
import com.alumniconnect.ai.core.common.error.ErrorMapper
import com.alumniconnect.ai.core.network.ApiClient
import com.alumniconnect.ai.domain.model.AccountTokens
import com.alumniconnect.ai.domain.model.SessionState
import com.alumniconnect.ai.domain.model.TokenExpiry
import com.alumniconnect.ai.domain.repository.SessionRepository
import com.alumniconnect.ai.feature.auth.domain.AuthRepository
import com.alumniconnect.ai.feature.auth.domain.HumanIdentity
import com.alumniconnect.ai.feature.auth.domain.RegistrationDraft
import com.alumniconnect.ai.feature.auth.domain.RegistrationReceipt
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DefaultAuthRepository(
    private val apiClient: ApiClient,
    private val sessionRepository: SessionRepository,
    private val clock: AppClock
) : AuthRepository {
    override val sessionState: StateFlow<SessionState> = sessionRepository.state
    private val mutableIdentities = MutableStateFlow<List<HumanIdentity>>(emptyList())
    override val identities: StateFlow<List<HumanIdentity>> = mutableIdentities.asStateFlow()
    private val mutableIdentitiesUnavailable = MutableStateFlow(false)
    override val identitiesUnavailable: StateFlow<Boolean> = mutableIdentitiesUnavailable.asStateFlow()

    private val refreshMutex = Mutex()
    private var finalizedTokensAwaitingPersistence: AccountTokens? = null

    override suspend fun restoreSession(): AppResult<Unit> = try {
        sessionRepository.restore()
        when (val refresh = refreshIfRequired()) {
            is AppResult.Failure -> refresh
            is AppResult.Success -> {
                if (sessionRepository.state.value is SessionState.Authenticated) {
                    when (val identityResult = loadMyIdentities()) {
                        is AppResult.Success -> {
                            mutableIdentities.value = identityResult.value
                            mutableIdentitiesUnavailable.value = false
                            AppResult.Success(Unit)
                        }
                        is AppResult.Failure -> {
                            mutableIdentitiesUnavailable.value = true
                            identityResult
                        }
                    }
                } else {
                    mutableIdentities.value = emptyList()
                    mutableIdentitiesUnavailable.value = false
                    AppResult.Success(Unit)
                }
            }
        }
    } catch (throwable: Exception) {
        AppResult.Failure(ErrorMapper.map(throwable))
    }

    override suspend fun signIn(
        identifier: String,
        password: String
    ): AppResult<List<HumanIdentity>> {
        val normalized = identifier.trim()
        val request = if (normalized.contains("@")) {
            PasswordGrantRequest(email = normalized, password = password)
        } else {
            PasswordGrantRequest(phone = normalized, password = password)
        }

        return when (
            val result = apiClient.post<PasswordGrantRequest, AuthSessionResponse>(
                path = TOKEN_PASSWORD_PATH,
                body = request
            )
        ) {
            is AppResult.Failure -> result
            is AppResult.Success -> {
                val tokens = result.value.toAccountTokens(clock)
                if (!tokens.isUsable() || !tokens.hasRefreshToken() ||
                    tokens.expiryState(clock.nowEpochSeconds()) != TokenExpiry.Valid
                ) {
                    return AppResult.Failure(AppError.MalformedResponse)
                }
                try {
                    if (result.value.requiresSyntheticRegistrationFinalization()) {
                        return finalizeRegistration(tokens)
                    }
                    sessionRepository.save(tokens)
                    when (val identitiesResult = loadMyIdentities()) {
                        is AppResult.Success -> {
                            mutableIdentities.value = identitiesResult.value
                            mutableIdentitiesUnavailable.value = false
                            identitiesResult
                        }
                        is AppResult.Failure -> {
                            mutableIdentitiesUnavailable.value = true
                            identitiesResult
                        }
                    }
                } catch (throwable: Exception) {
                    AppResult.Failure(ErrorMapper.map(throwable))
                }
            }
        }
    }

    override suspend fun register(draft: RegistrationDraft): AppResult<RegistrationReceipt> =
        submitRegistration(draft, resend = false)

    override suspend fun resendConfirmation(
        draft: RegistrationDraft
    ): AppResult<RegistrationReceipt> = submitRegistration(draft, resend = true)

    private suspend fun submitRegistration(
        draft: RegistrationDraft,
        resend: Boolean
    ): AppResult<RegistrationReceipt> {
        val request = RegisterRequest(
            email = draft.email.trim(),
            phone = draft.phone?.takeIf(String::isNotBlank),
            password = draft.password,
            fullName = draft.fullName.trim(),
            syntheticId = draft.syntheticId.trim(),
            resendConfirmation = true.takeIf { resend }
        )
        return apiClient.post<RegisterRequest, RegisterResponse>(
            path = REGISTER_PATH,
            body = request
        ).let { result ->
            when (result) {
                is AppResult.Success -> AppResult.Success(result.value.toDomain())
                is AppResult.Failure -> result
            }
        }
    }

    override suspend fun finalizeRegistration(
        tokens: AccountTokens
    ): AppResult<List<HumanIdentity>> {
        if (!tokens.isUsable() || !tokens.hasRefreshToken() ||
            tokens.expiryState(clock.nowEpochSeconds()) != TokenExpiry.Valid
        ) {
            return AppResult.Failure(AppError.Validation("INVALID_CONFIRMATION_SESSION"))
        }

        val alreadyFinalizedInMemory =
            finalizedTokensAwaitingPersistence?.accessToken == tokens.accessToken

        if (!alreadyFinalizedInMemory) {
            val finalized = apiClient.post<EmptyRequest, FinalizeRegistrationResponse>(
                path = FINALIZE_REGISTRATION_PATH,
                body = EmptyRequest()
            ) {
                header(HttpHeaders.Authorization, "Bearer ${tokens.accessToken}")
            }
            if (finalized is AppResult.Failure) return finalized
            // A successful server finalization is remembered until local encrypted storage succeeds.
            finalizedTokensAwaitingPersistence = tokens
        }

        return try {
            // Do not persist a usable local session before server-side finalization succeeds.
            sessionRepository.save(tokens)
            finalizedTokensAwaitingPersistence = null
            when (val identitiesResult = loadMyIdentities()) {
                is AppResult.Success -> {
                    mutableIdentities.value = identitiesResult.value
                    mutableIdentitiesUnavailable.value = false
                    identitiesResult
                }
                is AppResult.Failure -> {
                    mutableIdentitiesUnavailable.value = true
                    identitiesResult
                }
            }
        } catch (throwable: Exception) {
            AppResult.Failure(ErrorMapper.map(throwable))
        }
    }

    override suspend fun currentAccessToken(): String? {
        val current = sessionRepository.currentAccessToken()
        if (current != null) return current

        val refreshed = refreshIfRequired()
        if (refreshed is AppResult.Failure) return null
        return sessionRepository.currentAccessToken()
    }

    private suspend fun refreshIfRequired(): AppResult<Unit> = refreshMutex.withLock {
        val latest = sessionRepository.state.value
        when (latest) {
            SessionState.SignedOut -> AppResult.Success(Unit)
            is SessionState.Authenticated -> {
                if (latest.tokens.expiryState(clock.nowEpochSeconds()) == TokenExpiry.Valid) {
                    AppResult.Success(Unit)
                } else {
                    refreshTokens(latest.tokens)
                }
            }
            is SessionState.RefreshRequired -> refreshTokens(latest.tokens)
        }
    }

    private suspend fun refreshTokens(previous: AccountTokens): AppResult<Unit> {
        val refreshToken = previous.refreshToken?.takeIf(String::isNotBlank)
            ?: run {
                sessionRepository.clear()
                return AppResult.Failure(AppError.Unauthorized)
            }

        return when (
            val refreshed = apiClient.post<RefreshTokenGrantRequest, AuthSessionResponse>(
                path = TOKEN_REFRESH_PATH,
                body = RefreshTokenGrantRequest(refreshToken)
            )
        ) {
            is AppResult.Success -> {
                val replacement = refreshed.value.toAccountTokens(clock)
                if (!replacement.isUsable() || !replacement.hasRefreshToken() ||
                    replacement.expiryState(clock.nowEpochSeconds()) != TokenExpiry.Valid
                ) {
                    return AppResult.Failure(AppError.MalformedResponse)
                }
                try {
                    // SessionRepository persists the complete encrypted pair under one write lock.
                    sessionRepository.save(replacement)
                    AppResult.Success(Unit)
                } catch (throwable: Exception) {
                    AppResult.Failure(ErrorMapper.map(throwable))
                }
            }
            is AppResult.Failure -> {
                val invalidRefreshGrant = (refreshed.error as? AppError.Validation)?.code in setOf(
                    "invalid_grant",
                    "refresh_token_not_found",
                    "refresh_token_already_used"
                )
                if (refreshed.error is AppError.Unauthorized ||
                    (refreshed.error as? AppError.Forbidden)?.code == "ACCOUNT_UNAVAILABLE" ||
                    invalidRefreshGrant
                ) {
                    sessionRepository.clear()
                    mutableIdentities.value = emptyList()
                    mutableIdentitiesUnavailable.value = false
                }
                // Network/server errors deliberately preserve the last persisted refresh token.
                refreshed
            }
        }
    }

    private suspend fun loadMyIdentities(): AppResult<List<HumanIdentity>> =
        apiClient.post<EmptyRequest, List<IdentityResponse>>(
            path = IDENTITIES_PATH,
            body = EmptyRequest()
        ).let { result ->
            when (result) {
                is AppResult.Success -> AppResult.Success(result.value.map(IdentityResponse::toDomain))
                is AppResult.Failure -> result
            }
        }

    override suspend fun logout(): AppResult<Unit> = try {
        // The current contract does not document a remote logout endpoint.
        sessionRepository.clear()
        mutableIdentities.value = emptyList()
        mutableIdentitiesUnavailable.value = false
        AppResult.Success(Unit)
    } catch (throwable: Exception) {
        AppResult.Failure(ErrorMapper.map(throwable))
    }

    private companion object {
        const val TOKEN_PASSWORD_PATH = "auth/v1/token?grant_type=password"
        const val TOKEN_REFRESH_PATH = "auth/v1/token?grant_type=refresh_token"
        const val REGISTER_PATH = "functions/v1/register"
        const val FINALIZE_REGISTRATION_PATH = "functions/v1/finalize-registration"
        const val IDENTITIES_PATH = "rest/v1/rpc/list_my_identities"
    }
}
