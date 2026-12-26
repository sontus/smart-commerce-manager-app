package com.example.core.common

/**
 * Strongly typed result wrapper for all domain and repository operations.
 */
sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(val error: ApiError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Error -> this
}

/**
 * Centralized error taxonomy matching Laravel 13 REST API responses
 * and client network/configuration safeguards.
 */
sealed interface ApiError {
    val message: String?

    /** HTTP 401: Invalid Sanctum token or expired session. */
    data class Unauthorized(override val message: String? = null) : ApiError

    /** HTTP 403: Authenticated user lacks role/permission on the backend. */
    data class Forbidden(override val message: String? = null) : ApiError

    /** HTTP 403 with plan limit indicator: Respects backend subscription limits. */
    data class SubscriptionLimit(
        override val message: String? = null,
        val limitCode: String? = null,
    ) : ApiError

    /** HTTP 404: Resource not found or not accessible in active business scope. */
    data class NotFound(override val message: String? = null) : ApiError

    /** HTTP 422: Laravel validation error payload with field-level messages. */
    data class Validation(
        override val message: String? = null,
        val fieldErrors: Map<String, List<String>> = emptyMap(),
    ) : ApiError

    /** HTTP 429: Rate limit exceeded with optional Retry-After cooldown seconds. */
    data class RateLimited(
        override val message: String? = null,
        val retryAfterSeconds: Int = 60,
    ) : ApiError

    /** HTTP 5xx: Backend failure. */
    data class ServerError(
        val statusCode: Int = 500,
        override val message: String? = null,
    ) : ApiError

    /** Device offline or DNS/socket connectivity failure before request settlement. */
    data class NetworkUnavailable(override val message: String? = null) : ApiError

    /**
     * Timeout/IO drop during a critical mutation (e.g., POS checkout, stock transfer).
     * Never mark an uncertain checkout as successful; callers must verify status with server.
     */
    data class UncertainOutcome(
        val idempotencyKey: String? = null,
        override val message: String? = null,
    ) : ApiError

    /** Guard rail when Laravel 13 API base URL / endpoint docs have not been bound yet. */
    data class BackendNotConfigured(override val message: String? = null) : ApiError

    /** Fallback for unexpected errors. */
    data class Unknown(override val message: String? = null) : ApiError
}
