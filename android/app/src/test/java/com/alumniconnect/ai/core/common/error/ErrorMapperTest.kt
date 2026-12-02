package com.alumniconnect.ai.core.common.error

import com.alumniconnect.ai.core.security.SecureStorageException
import io.ktor.serialization.ContentConvertException
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ErrorMapperTest {

    @Test
    fun dnsFailureIsDetectedBeforeGenericIoFailure() {
        assertEquals(AppError.DnsFailure, ErrorMapper.map(UnknownHostException("no dns")))
    }

    @Test
    fun refusedConnectionIsReportedAsUnavailableServer() {
        assertEquals(AppError.ServerUnavailable, ErrorMapper.map(ConnectException("refused")))
    }

    @Test
    fun timeoutsMapToConnectionTimeout() {
        assertEquals(AppError.ConnectionTimeout, ErrorMapper.map(SocketTimeoutException("timeout")))
    }

    @Test
    fun genericIoFailureIsReportedAsNoInternet() {
        assertEquals(AppError.NoInternet, ErrorMapper.map(IOException("network unreachable")))
    }

    @Test
    fun serializationFailuresMapToMalformedResponse() {
        assertEquals(AppError.MalformedResponse, ErrorMapper.map(SerializationException("bad json")))
        assertEquals(AppError.MalformedResponse, ErrorMapper.map(ContentConvertException("bad body")))
    }

    @Test
    fun secureStorageFailureHasItsOwnError() {
        assertEquals(AppError.SecureStorage, ErrorMapper.map(SecureStorageException("keystore")))
    }

    @Test
    fun unknownFailureStaysUnknown() {
        assertEquals(AppError.Unknown, ErrorMapper.map(IllegalStateException("?")))
    }

    @Test
    fun wrappedAppErrorIsReturnedUnchanged() {
        val original = AppError.RateLimited(retryAfterSeconds = 12)
        val wrapped = AppErrorException(original)

        assertSame(original, ErrorMapper.map(wrapped))
    }
}
