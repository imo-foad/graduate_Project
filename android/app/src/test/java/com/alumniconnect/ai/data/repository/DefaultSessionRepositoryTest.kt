package com.alumniconnect.ai.data.repository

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

    @Test
    fun restoreLoadsPersistedSession() = runTest(dispatcher) {
        val tokens = AccountTokens(accessToken = "access", refreshToken = "refresh")
        val repository = DefaultSessionRepository(FakeTokenStore(tokens))

        repository.restore()

        assertEquals(SessionState.Authenticated(tokens), repository.state.value)
        assertEquals("access", repository.currentAccessToken())
    }

    @Test
    fun restoreWithoutPersistedSessionStaysSignedOut() = runTest(dispatcher) {
        val repository = DefaultSessionRepository(FakeTokenStore(null))

        repository.restore()

        assertEquals(SessionState.SignedOut, repository.state.value)
        assertNull(repository.currentAccessToken())
    }

    @Test
    fun unreadableStoredSessionIsClearedInsteadOfCrashing() = runTest(dispatcher) {
        val store = FakeTokenStore(null, failOnRead = true)
        val repository = DefaultSessionRepository(store)

        repository.restore()

        assertEquals(SessionState.SignedOut, repository.state.value)
        assertTrue(store.cleared)
    }

    @Test
    fun savePersistsTokensAndUpdatesState() = runTest(dispatcher) {
        val store = FakeTokenStore(null)
        val repository = DefaultSessionRepository(store)
        val tokens = AccountTokens(accessToken = "next-access", refreshToken = "next-refresh")

        repository.save(tokens)

        assertEquals(tokens, store.saved)
        assertEquals(SessionState.Authenticated(tokens), repository.state.value)
    }

    @Test
    fun blankTokensAreRejectedAndSessionIsCleared() = runTest(dispatcher) {
        val store = FakeTokenStore(AccountTokens(accessToken = "existing"))
        val repository = DefaultSessionRepository(store)
        repository.restore()

        repository.save(AccountTokens(accessToken = ""))

        assertEquals(SessionState.SignedOut, repository.state.value)
        assertNull(store.saved)
        assertTrue(store.cleared)
    }

    @Test
    fun clearWipesStorageAndState() = runTest(dispatcher) {
        val store = FakeTokenStore(AccountTokens(accessToken = "access"))
        val repository = DefaultSessionRepository(store)
        repository.restore()

        repository.clear()

        assertEquals(SessionState.SignedOut, repository.state.value)
        assertTrue(store.cleared)
        assertNull(repository.currentAccessToken())
    }

    @Test
    fun storageFailureOnSaveDoesNotPretendTheUserIsSignedIn() = runTest(dispatcher) {
        val store = FakeTokenStore(null, failOnSave = true)
        val repository = DefaultSessionRepository(store)

        val failure = runCatching { repository.save(AccountTokens(accessToken = "token")) }.exceptionOrNull()

        assertTrue(failure is SecureStorageException)
        assertEquals(SessionState.SignedOut, repository.state.value)
        assertNull(repository.currentAccessToken())
    }
}

private class FakeTokenStore(
    private var stored: AccountTokens?,
    private val failOnRead: Boolean = false,
    private val failOnSave: Boolean = false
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
        cleared = true
        stored = null
    }
}
