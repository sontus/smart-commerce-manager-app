package com.example.core.security

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SessionEvent {
    data object Expired : SessionEvent
}

/**
 * Broadcasts 401 session expiration events from the network layer to the root session coordinator.
 */
@Singleton
class SessionExpiryBus @Inject constructor() {
    private val _events = MutableSharedFlow<SessionEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<SessionEvent> = _events.asSharedFlow()

    fun emitExpired() {
        _events.tryEmit(SessionEvent.Expired)
    }
}

/**
 * Validates incoming deep-link URIs against a strict route allowlist and active tenant context
 * to prevent open redirects or accidental cross-business data exposure.
 */
object DeepLinkValidator {
    private val allowedSchemes = setOf("https", "smartcommerce")
    private val allowedModules = setOf(
        "dashboard",
        "products",
        "pos",
        "sales",
        "invoices",
        "inventory",
        "reports",
        "notifications",
        "settings",
    )

    data class ValidatedDeepLink(
        val module: String,
        val resourceId: String?,
        val businessId: String?,
    )

    fun parseAndValidate(
        rawUri: String?,
        activeBusinessId: String?,
        allowedHosts: Set<String> = emptySet(),
    ): ValidatedDeepLink? {
        if (rawUri.isNullOrBlank()) return null
        val uri = runCatching { URI(rawUri.trim()) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme !in allowedSchemes) return null

        if (scheme == "https" && allowedHosts.isNotEmpty()) {
            val host = uri.host?.lowercase() ?: return null
            if (host !in allowedHosts.map { it.lowercase() }) return null
        }

        val rawPath = uri.path.orEmpty()
        if (rawPath.contains("..") || rawPath.contains("\\") || rawPath.contains("%2e", ignoreCase = true)) {
            return null
        }

        val segments = rawPath.split('/').filter { it.isNotBlank() }
        val module = segments.firstOrNull()?.lowercase() ?: return null
        if (module !in allowedModules) return null

        val resourceId = segments.getOrNull(1)?.takeIf { id ->
            id.matches(Regex("^[A-Za-z0-9_-]{1,64}$"))
        }

        val queryParams = parseQueryParams(uri.rawQuery)
        val targetBusinessId = queryParams["business_id"]

        // Block cross-business deep links when a different business is currently active
        if (!targetBusinessId.isNullOrBlank() &&
            !activeBusinessId.isNullOrBlank() &&
            targetBusinessId != activeBusinessId
        ) {
            return null
        }

        return ValidatedDeepLink(
            module = module,
            resourceId = resourceId,
            businessId = targetBusinessId,
        )
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return rawQuery.split('&')
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null
                else pair.substring(0, idx) to pair.substring(idx + 1)
            }
            .toMap()
    }
}

/**
 * Validates user-selected files (via zero-permission Android Photo Picker or SAF)
 * before uploading to the Laravel 13 backend.
 */
object FileUploadValidator {
    const val DEFAULT_MAX_BYTES: Long = 5L * 1024L * 1024L // 5 MB

    val allowedImageMimeTypes = setOf(
        "image/jpeg",
        "image/png",
        "image/webp",
    )

    val allowedDocumentMimeTypes = allowedImageMimeTypes + setOf(
        "application/pdf",
    )

    sealed interface ValidationResult {
        data object Valid : ValidationResult
        data class Invalid(val reason: Reason) : ValidationResult
    }

    enum class Reason {
        EMPTY_FILE,
        FILE_TOO_LARGE,
        UNSUPPORTED_MIME_TYPE,
        INVALID_FILE_NAME,
    }

    fun validate(
        fileName: String?,
        mimeType: String?,
        sizeBytes: Long,
        allowedMimeTypes: Set<String> = allowedImageMimeTypes,
        maxBytes: Long = DEFAULT_MAX_BYTES,
    ): ValidationResult {
        if (fileName.isNullOrBlank() || fileName.contains("..") || fileName.contains('/') || fileName.contains('\\')) {
            return ValidationResult.Invalid(Reason.INVALID_FILE_NAME)
        }
        if (sizeBytes <= 0L) {
            return ValidationResult.Invalid(Reason.EMPTY_FILE)
        }
        if (sizeBytes > maxBytes) {
            return ValidationResult.Invalid(Reason.FILE_TOO_LARGE)
        }
        val normalizedMime = mimeType?.lowercase()?.trim()
        if (normalizedMime == null || normalizedMime !in allowedMimeTypes) {
            return ValidationResult.Invalid(Reason.UNSUPPORTED_MIME_TYPE)
        }
        return ValidationResult.Valid
    }
}
