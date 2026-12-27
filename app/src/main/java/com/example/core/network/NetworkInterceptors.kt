package com.example.core.network

import android.util.Log
import com.example.BuildConfig
import com.example.core.common.AppResult
import com.example.core.security.SecureTokenStorage
import com.example.core.security.SessionExpiryBus
import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.HttpException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

object ApiHeaders {
    const val ACCEPT = "Accept"
    const val ACCEPT_LANGUAGE = "Accept-Language"
    const val AUTHORIZATION = "Authorization"
    const val BUSINESS_ID = "X-Business-ID"
    const val BRANCH_ID = "X-Branch-ID"
    const val IDEMPOTENCY_KEY = "Idempotency-Key"
    const val NGROK_SKIP_WARNING = "ngrok-skip-browser-warning"
    const val REQUIRE_IDEMPOTENCY = "X-Internal-Idempotent"
    const val SKIP_AUTH = "X-Internal-Skip-Auth"
    const val SKIP_TENANT = "X-Internal-Skip-Tenant"
}

/**
 * Prevents requests from executing against a placeholder host before the user's Laravel 13 URL is configured.
 */
class BackendConfigurationInterceptor(
    private val apiConfig: ApiConfig,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!apiConfig.isConfigured && request.url.host.endsWith(".invalid")) {
            throw BackendNotConfiguredException()
        }
        return chain.proceed(request)
    }
}

/**
 * Attaches Accept: application/json, Accept-Language, and ngrok-skip-browser-warning (for ngrok tunnels)
 * on every Laravel API call.
 */
class StandardHeadersInterceptor(
    private val tenantContextProvider: TenantContextProvider,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val lang = tenantContextProvider.current().language.tag
        val builder = original.newBuilder()
            .header(ApiHeaders.ACCEPT, "application/json")
            .header(ApiHeaders.ACCEPT_LANGUAGE, lang)

        if (original.url.host.contains("ngrok", ignoreCase = true)) {
            builder.header(ApiHeaders.NGROK_SKIP_WARNING, "true")
        }
        return chain.proceed(builder.build())
    }
}

/**
 * Attaches Laravel Sanctum Bearer token from Android Keystore-backed storage.
 */
class SanctumAuthInterceptor(
    private val tokenStorage: SecureTokenStorage,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val skipAuth = original.header(ApiHeaders.SKIP_AUTH) == "true"
        val builder = original.newBuilder().removeHeader(ApiHeaders.SKIP_AUTH)

        if (!skipAuth) {
            val token = tokenStorage.getTokenBlocking()
            if (!token.isNullOrBlank()) {
                builder.header(ApiHeaders.AUTHORIZATION, "Bearer $token")
            }
        }
        return chain.proceed(builder.build())
    }
}

/**
 * Attaches active X-Business-ID (and X-Branch-ID where selected) on business-scoped requests.
 */
class TenantContextInterceptor(
    private val tenantContextProvider: TenantContextProvider,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val skipTenant = original.header(ApiHeaders.SKIP_TENANT) == "true"
        val builder = original.newBuilder().removeHeader(ApiHeaders.SKIP_TENANT)

        if (!skipTenant) {
            val ctx = tenantContextProvider.current()
            ctx.businessId?.let { builder.header(ApiHeaders.BUSINESS_ID, it) }
            ctx.branchId?.let { builder.header(ApiHeaders.BRANCH_ID, it) }
        }
        return chain.proceed(builder.build())
    }
}

/**
 * Attaches a unique UUID Idempotency-Key header for supported critical write operations
 * (POS checkout, payments, stock adjustments, transfers, reversals).
 */
class IdempotencyInterceptor(
    private val uuidGenerator: () -> String = { UUID.randomUUID().toString() },
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val requireKey = original.header(ApiHeaders.REQUIRE_IDEMPOTENCY) == "true"
        val builder = original.newBuilder().removeHeader(ApiHeaders.REQUIRE_IDEMPOTENCY)

        if (requireKey && original.header(ApiHeaders.IDEMPOTENCY_KEY).isNullOrBlank()) {
            builder.header(ApiHeaders.IDEMPOTENCY_KEY, uuidGenerator())
        }
        return chain.proceed(builder.build())
    }
}

/**
 * Redacts all sensitive headers and credentials so tokens, cookies, and passwords never enter logs.
 * Disabled in release builds.
 */
class SafeLoggingInterceptor(
    private val isDebug: Boolean = BuildConfig.DEBUG,
    private val logger: (String) -> Unit = { message -> Log.d("ScmNetwork", message) },
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!isDebug) return chain.proceed(request)

        val redactedHeaders = request.headers.names().associateWith { name ->
            if (isSensitiveHeader(name)) REDACTED else request.header(name).orEmpty()
        }
        logger("--> ${request.method} ${request.url.encodedPath} headers=$redactedHeaders")

        val response = chain.proceed(request)
        logger("<-- ${response.code} ${request.url.encodedPath}")
        return response
    }

    companion object {
        const val REDACTED = "[REDACTED]"
        private val sensitiveHeaders = setOf(
            "authorization",
            "cookie",
            "set-cookie",
            "x-api-key",
            "x-csrf-token",
            "x-xsrf-token",
        )

        fun isSensitiveHeader(name: String): Boolean = name.lowercase() in sensitiveHeaders

        fun sanitizeForLog(input: String): String {
            return input
                .replace(Regex("""(?i)(Bearer\s+)[A-Za-z0-9._|\-]+"""), "$1$REDACTED")
                .replace(Regex("""(?i)("(?:password|token|access_token|secret|api_key)"\s*:\s*)"[^"]*""""), "$1\"$REDACTED\"")
        }
    }
}

/**
 * Executes a Retrofit suspend block with centralized error mapping and 401 session-expiry dispatch.
 */
@Singleton
class SafeApiExecutor @Inject constructor(
    private val errorMapper: HttpErrorMapper,
    private val sessionExpiryBus: SessionExpiryBus,
) {
    suspend fun <T> execute(
        isCriticalMutation: Boolean = false,
        idempotencyKey: String? = null,
        emitSessionExpiryOn401: Boolean = true,
        block: suspend () -> T,
    ): AppResult<T> {
        return try {
            AppResult.Success(block())
        } catch (t: Throwable) {
            if (emitSessionExpiryOn401 && t is HttpException && t.code() == 401) {
                sessionExpiryBus.emitExpired()
            }
            AppResult.Error(
                errorMapper.mapThrowable(
                    throwable = t,
                    isCriticalMutation = isCriticalMutation,
                    idempotencyKey = idempotencyKey,
                ),
            )
        }
    }
}
