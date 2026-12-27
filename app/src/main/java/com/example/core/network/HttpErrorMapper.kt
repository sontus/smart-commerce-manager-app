package com.example.core.network

import com.example.core.common.ApiError
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Standard Laravel validation & error envelope parser.
 */
@JsonClass(generateAdapter = true)
data class LaravelErrorEnvelope(
    val message: String? = null,
    val code: String? = null,
    val errors: Map<String, List<String>>? = null,
)

class BackendNotConfiguredException : IOException(
    "Laravel 13 API base URL and endpoint documentation have not been configured yet.",
)

@Singleton
class HttpErrorMapper @Inject constructor(
    private val moshi: Moshi,
) {
    private val envelopeAdapter = moshi.adapter(LaravelErrorEnvelope::class.java)

    fun mapThrowable(
        throwable: Throwable,
        isCriticalMutation: Boolean = false,
        idempotencyKey: String? = null,
    ): ApiError = when (throwable) {
        is BackendNotConfiguredException -> ApiError.BackendNotConfigured(throwable.message)
        is NoConnectivityException -> ApiError.NetworkUnavailable(throwable.message)
        is HttpException -> mapHttpStatus(
            code = throwable.code(),
            errorBody = runCatching { throwable.response()?.errorBody()?.string() }.getOrNull(),
            retryAfterHeader = throwable.response()?.headers()?.get("Retry-After"),
        )
        is SocketTimeoutException -> if (isCriticalMutation) {
            ApiError.UncertainOutcome(
                idempotencyKey = idempotencyKey,
                message = "Request timed out before backend confirmation.",
            )
        } else {
            ApiError.NetworkUnavailable(throwable.message)
        }
        is IOException -> if (isCriticalMutation) {
            ApiError.UncertainOutcome(
                idempotencyKey = idempotencyKey,
                message = "Connection interrupted before backend confirmation.",
            )
        } else {
            ApiError.NetworkUnavailable(throwable.message)
        }
        else -> ApiError.Unknown(throwable.message)
    }

    fun mapHttpStatus(
        code: Int,
        errorBody: String?,
        retryAfterHeader: String? = null,
    ): ApiError {
        val parsed = errorBody
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { envelopeAdapter.fromJson(it) }.getOrNull() }

        return when (code) {
            401 -> ApiError.Unauthorized(parsed?.message)
            403 -> {
                val errorCode = parsed?.code?.lowercase().orEmpty()
                val msg = parsed?.message.orEmpty()
                if (errorCode.contains("subscription") ||
                    errorCode.contains("limit") ||
                    msg.contains("subscription", ignoreCase = true) ||
                    msg.contains("plan limit", ignoreCase = true)
                ) {
                    ApiError.SubscriptionLimit(message = parsed?.message, limitCode = parsed?.code)
                } else {
                    ApiError.Forbidden(parsed?.message)
                }
            }
            404 -> ApiError.NotFound(parsed?.message)
            422 -> ApiError.Validation(
                message = parsed?.message,
                fieldErrors = parsed?.errors.orEmpty(),
            )
            429 -> ApiError.RateLimited(
                message = parsed?.message,
                retryAfterSeconds = retryAfterHeader?.trim()?.toIntOrNull()?.coerceAtLeast(1) ?: 60,
            )
            in 500..599 -> ApiError.ServerError(statusCode = code, message = parsed?.message)
            else -> ApiError.Unknown(parsed?.message ?: "HTTP $code")
        }
    }
}
