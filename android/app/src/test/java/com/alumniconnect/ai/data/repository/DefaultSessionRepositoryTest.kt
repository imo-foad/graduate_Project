package com.alumniconnect.ai.data.repository

import com.alumniconnect.ai.core.common.AppClock
import com.alumniconnect.ai.core.security.SecureStorageException
import com.alumniconnect.ai.core.security.TokenStore
import com.alumniconnect.ai.domain.model.AccountTokens
import com.alumniconnect.ai.domain.model.SessionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultSessionRepositoryTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val now = 1_800_000_000L
    private val clock = AppClock { now }

    private fun validTokens() = AccountTokens(
        accessToken = "access",
        refreshToken = "refresh",
        expiresAtEpochSeconds = now + 600
    )

    @Test
    fun restoreLoadsPersistedSession() = runTest(dispatcher) {
        val tokens = validTokens()
        val repository = DefaultSessionRepository(FakeTokenStore(tokens), clock)

        repository.restore()

        assertEquals(SessionState.Authenticated(tokens), repository.state.value)
        assertEquals("access", repository.currentAccessToken())
    }

    @Test
    fun restoreWithoutPersistedSessionStaysSignedOut() = runTest(dispatcher) {
        val repository = DefaultSessionRepository(FakeTokenStore(null), clock)

        repository.restore()

        assertEquals(SessionState.SignedOut, repository.state.value)
        assertNull(repository.currentAccessToken())
    }

    @Test
    fun expiredAccessTokenIsNeverExposedAsUsable() = runTest(dispatcher) {
        val expired = AccountTokens(
            accessToken = "expired-access",
            refreshToken = "refresh",
            expiresAtEpochSeconds = now - 1
        )
        val store = FakeTokenStore(expired)
        val repository = DefaultSessionRepository(store, clock)

        repository.restore()

        assertEquals(SessionState.RefreshRequired(expired), repository.state.value)
        assertNull(repository.currentAccessToken())
        // refresh token سليم فممنوع نمسح الاعتماد بسببه.
        assertEquals(expired, store.stored)
        assertTrue(!store.cleared)
    }

    @Test
    fun expiredAccessTokenWithoutRefreshTokenIsSignedOut() = runTest(dispatcher) {
        val expired = AccountTokens(accessToken = "expired-access", expiresAtEpochSeconds = now - 1)
        val repository = DefaultSessionRepository(FakeTokenStore(expired), clock)

        repository.restore()

        assertEquals(SessionState.SignedOut, repository.state.value)
        assertNull(repository.currentAccessToken())
    }

    @Test
    fun tokenWithoutExpiryDataIsNotSentAsValid() = runTest(dispatcher) {
        val unknown = AccountTokens(accessToken = "unknown-expiry", refreshToken = "refresh")
        val repository = DefaultSessionRepository(FakeTokenStore(unknown), clock)

        repository.restore()

        assertEquals(SessionState.RefreshRequired(unknown), repository.state.value)
        assertNull(repository.currentAccessToken())
    }

    @Test
    fun aTokenThatExpiresWhileTheClockMovesIsNotReturned() = runTest(dispatcher) {
        var currentTime = now
        val tokens = AccountTokens(accessToken = "access", expiresAtEpochSeconds = now + 60)
        val repository = DefaultSessionRepository(
            FakeTokenStore(tokens),
            AppClock { currentTime }
        )
        repository.restore()
        assertEquals("access", repository.currentAccessToken())

        currentTime = now + 120

        assertNull(repository.currentAccessToken())
        assertEquals(SessionState.SignedOut, repository.state.value)
    }

    @Test
    fun tokenCloseToExpirationWithinTheSkewIsNotReturned() = runTest(dispatcher) {
        val tokens = AccountTokens(accessToken = "access", expiresAtEpochSeconds = now + 10)
        val repository = DefaultSessionRepository(FakeTokenStore(tokens), clock)

        repository.restore()

        assertEquals(SessionState.SignedOut, repository.state.value)
        assertNull(repository.currentAccessToken())
    }

    @Test
    fun restoringTheSameSessionAfterARestartUsesThePersistedCredentials() = runTest(dispatcher) {
        val store = FakeTokenStore(null)
        DefaultSessionRepository(store, clock).apply {
            save(validTokens())
        }

        val restartedRepository = DefaultSessionRepository(store, clock)
        restartedRepository.restore()

        assertEquals(SessionState.Authenticated(validTokens()), restartedRepository.state.value)
        assertEquals("access", restartedRepository.currentAccessToken())
    }

    @Test
    fun unreadableStoredSessionStaysSignedOutInsteadOfCrashing() = runTest(dispatcher) {
        val store = FakeTokenStore(null, failOnRead = true)
        val repository = DefaultSessionRepository(store, clock)

        repository.restore()

        assertEquals(SessionState.SignedOut, repository.state.value)
    }

    @Test
    fun savePersistsTokensAndUpdatesState() = runTest(dispatcher) {
        val store = FakeTokenStore(null)
        val repository = DefaultSessionRepository(store, clock)
        val tokens = validTokens()

        repository.save(tokens)

        assertEquals(tokens, store.saved)
        assertEquals(SessionState.Authenticated(tokens), repository.state.value)
    }

    @Test
    fun blankTokensAreRejectedAndSessionIsCleared() = runTest(dispatcher) {
        val store = FakeTokenStore(validTokens())
        val repository = DefaultSessionRepository(store, clock)
        repository.restore()

        repository.save(AccountTokens(accessToken = ""))

        assertEquals(SessionState.SignedOut, repository.state.value)
        assertNull(store.saved)
        assertTrue(store.cleared)
    }

    @Test
    fun expiredTokensWithRefreshTokenAreSavedAsRefreshRequired() = runTest(dispatcher) {
        val store = FakeTokenStore(null)
        val repository = DefaultSessionRepository(store, clock)
        val expired = AccountTokens(
            accessToken = "expired-access",
            refreshToken = "refresh",
            expiresAtEpochSeconds = now - 1
        )

        repository.save(expired)

        assertEquals(expired, store.saved)
        assertEquals(SessionState.RefreshRequired(expired), repository.state.value)
    }

    @Test
    fun clearWipesStorageAndState() = runTest(dispatcher) {
        val store = FakeTokenStore(validTokens())
        val repository = DefaultSessionRepository(store, clock)
        repository.restore()

        repository.clear()

        assertEquals(SessionState.SignedOut, repository.state.value)
        assertTrue(store.cleared)
        assertNull(repository.currentAccessToken())
    }

    @Test
    fun storageFailureOnSaveDoesNotPretendTheUserIsSignedIn() = runTest(dispatcher) {
        val store = FakeTokenStore(null, failOnSave = true)
        val repository = DefaultSessionRepository(store, clock)

        val failure = runCatching { repository.save(validTokens()) }.exceptionOrNull()

        assertTrue(failure is SecureStorageException)
        assertEquals(SessionState.SignedOut, repository.state.value)
        assertNull(repository.currentAccessToken())
    }

    @Test
    fun cleanupFailureIsPropagatedAndTheSessionStaysSignedOut() = runTest(dispatcher) {
        val store = FakeTokenStore(validTokens(), failOnClear = true)
        val repository = DefaultSessionRepository(store, clock)
        repository.restore()

        val failure = runCatching { repository.clear() }.exceptionOrNull()

        assertTrue(failure is SecureStorageException)
        assertEquals(SessionState.SignedOut, repository.state.value)
        assertNull(repository.currentAccessToken())
    }

    @Test
    fun noAccessTokenIsExposedWhileCleanupIsInProgress() = runTest(dispatcher) {
        val store = FakeTokenStore(validTokens(), failOnClear = true)
        val repository = DefaultSessionRepository(store, clock)
        repository.restore()
        assertEquals("access", repository.currentAccessToken())

        runCatching { repository.clear() }

        assertNull(repository.currentAccessToken())
        assertEquals(SessionState.SignedOut, repository.state.value)
    }
}

internal class FakeTokenStore(
    var stored: AccountTokens?,
    private val failOnRead: Boolean = false,
    private val failOnSave: Boolean = false,
    private val failOnClear: Boolean = false
) : TokenStore {

    var saved: AccountTokens? = null
        private set
    var cleared: Boolean = false
        private set

    override suspend fun read(): AccountTokens? {
        if (failOnRead) throw SecureStorageException("key invalidated")
        return stored
    }

    override suspend fun save(tokens: AccountTokens) {
        if (failOnSave) throw SecureStorageException("disk unavailable")
        saved = tokens
        stored = tokens
    }

    override suspend fun clear() {
        if (failOnClear) throw SecureStorageException("disk unavailable")
        cleared = true
        stored = null
    }
}
