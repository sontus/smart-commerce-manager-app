package com.example.core.network

import com.example.core.common.ApiError
import com.example.core.common.AppLanguage
import com.example.core.security.SecureTokenStorage
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.SocketTimeoutException

class NetworkLayerTest {

    private lateinit var server: MockWebServer
    private lateinit var moshi: Moshi
    private lateinit var errorMapper: HttpErrorMapper

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        errorMapper = HttpErrorMapper(moshi)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `interceptors attach sanctum bearer, tenant headers, locale, idempotency key and redact logs`() {
        val secretToken = "99|super_secret_sanctum_token_value"
        val fakeStorage = object : SecureTokenStorage {
            override val hasTokenFlow: Flow<Boolean> = flowOf(true)
            override suspend fun saveToken(token: String) = Unit
            override suspend fun getToken(): String = secretToken
            override fun getTokenBlocking(): String = secretToken
            override suspend fun clearToken() = Unit
        }
        val tenantContext = TenantContextProvider().apply {
            updateTenant(businessId = "biz_42", branchId = "br_7")
            updateLanguage(AppLanguage.BENGALI)
        }
        val capturedLogs = mutableListOf<String>()

        val client = OkHttpClient.Builder()
            .addInterceptor(StandardHeadersInterceptor(tenantContext))
            .addInterceptor(SanctumAuthInterceptor(fakeStorage))
            .addInterceptor(TenantContextInterceptor(tenantContext))
            .addInterceptor(IdempotencyInterceptor { "fixed-uuid-1234" })
            .addInterceptor(SafeLoggingInterceptor(isDebug = true) { capturedLogs += it })
            .build()

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))

        val request = Request.Builder()
            .url(server.url("/api/v1/test-endpoint"))
            .header(ApiHeaders.REQUIRE_IDEMPOTENCY, "true")
            .build()

        val response = client.newCall(request).execute()
        assertEquals(200, response.code)

        val recorded = server.takeRequest()
        assertEquals("application/json", recorded.getHeader(ApiHeaders.ACCEPT))
        assertEquals("bn", recorded.getHeader(ApiHeaders.ACCEPT_LANGUAGE))
        assertEquals("Bearer $secretToken", recorded.getHeader(ApiHeaders.AUTHORIZATION))
        assertEquals("biz_42", recorded.getHeader(ApiHeaders.BUSINESS_ID))
        assertEquals("br_7", recorded.getHeader(ApiHeaders.BRANCH_ID))
        assertEquals("fixed-uuid-1234", recorded.getHeader(ApiHeaders.IDEMPOTENCY_KEY))
        assertEquals(null, recorded.getHeader(ApiHeaders.REQUIRE_IDEMPOTENCY))

        // Security assertion: sensitive Bearer token must NEVER appear in debug logs
        assertTrue(capturedLogs.isNotEmpty())
        capturedLogs.forEach { logLine ->
            assertFalse("Token leaked in log: $logLine", logLine.contains(secretToken))
        }
        assertTrue(capturedLogs.first().contains(SafeLoggingInterceptor.REDACTED))
    }

    @Test
    fun `error mapper parses 401, 403, subscription limit, 404, 422, 429, 500 and uncertain timeout`() {
        assertTrue(errorMapper.mapHttpStatus(401, """{"message":"Unauthenticated."}""") is ApiError.Unauthorized)
        assertTrue(errorMapper.mapHttpStatus(403, """{"message":"Forbidden"}""") is ApiError.Forbidden)
        assertTrue(
            errorMapper.mapHttpStatus(
                403,
                """{"code":"SUBSCRIPTION_LIMIT","message":"Branch limit reached"}""",
            ) is ApiError.SubscriptionLimit,
        )
        assertTrue(errorMapper.mapHttpStatus(404, """{"message":"Not found"}""") is ApiError.NotFound)

        val validation = errorMapper.mapHttpStatus(
            422,
            """{"message":"Validation failed","errors":{"email":["The email field is required."]}}""",
        ) as ApiError.Validation
        assertEquals(listOf("The email field is required."), validation.fieldErrors["email"])

        val rateLimited = errorMapper.mapHttpStatus(429, null, retryAfterHeader = "45") as ApiError.RateLimited
        assertEquals(45, rateLimited.retryAfterSeconds)

        val serverError = errorMapper.mapHttpStatus(503, null) as ApiError.ServerError
        assertEquals(503, serverError.statusCode)

        val uncertain = errorMapper.mapThrowable(
            throwable = SocketTimeoutException("read timed out"),
            isCriticalMutation = true,
            idempotencyKey = "idem-checkout-1",
        )
        assertTrue(uncertain is ApiError.UncertainOutcome)
        assertEquals("idem-checkout-1", (uncertain as ApiError.UncertainOutcome).idempotencyKey)
    }

    @Test
    fun `page request builds deterministic laravel query map`() {
        val query = PageRequest(
            page = 2,
            perPage = 25,
            search = "rice",
            sortBy = "created_at",
            sortDirection = SortDirection.ASC,
            filters = mapOf("status" to "active", "empty" to ""),
        ).toQueryMap()

        assertEquals("2", query["page"])
        assertEquals("25", query["per_page"])
        assertEquals("rice", query["search"])
        assertEquals("created_at", query["sort_by"])
        assertEquals("asc", query["sort_dir"])
        assertEquals("active", query["status"])
        assertFalse(query.containsKey("empty"))
        assertNotNull(SafeLoggingInterceptor.sanitizeForLog("""{"password":"secret123"}"""))
        assertFalse(
            SafeLoggingInterceptor.sanitizeForLog("""{"password":"secret123"}""").contains("secret123"),
        )
    }
}
