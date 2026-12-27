package com.example.core.network

import com.example.BuildConfig
import com.example.core.common.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class ApiEnvironment(val wireName: String) {
    DEVELOPMENT("development"),
    PRODUCTION("production"),
    ;

    companion object {
        fun fromWireName(raw: String): ApiEnvironment = when (raw.lowercase()) {
            "production", "prod" -> PRODUCTION
            else -> DEVELOPMENT
        }
    }
}

/**
 * Holds the public Laravel 13 HTTPS API base URL and build environment configuration.
 * Never fabricates or guesses endpoints when unconfigured.
 */
data class ApiConfig(
    val baseUrl: String = BuildConfig.API_BASE_URL,
    val environment: ApiEnvironment = ApiEnvironment.fromWireName(BuildConfig.API_ENV),
) {
    val isConfigured: Boolean
        get() = baseUrl.isNotBlank() && isValidHttpsUrl(baseUrl)

    val isDevelopment: Boolean
        get() = environment == ApiEnvironment.DEVELOPMENT

    val normalizedBaseUrl: String
        get() = if (isConfigured) {
            if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        } else {
            UNCONFIGURED_PLACEHOLDER_URL
        }

    companion object {
        const val UNCONFIGURED_PLACEHOLDER_URL = "https://unconfigured.smartcommerce.invalid/"

        fun isValidHttpsUrl(url: String): Boolean {
            val trimmed = url.trim()
            return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > "https://".length
        }
    }
}

/**
 * Shared thread-safe tenant & locale context read synchronously by OkHttp interceptors.
 */
data class ActiveTenantHeaders(
    val businessId: String? = null,
    val branchId: String? = null,
    val language: AppLanguage = AppLanguage.ENGLISH,
)

@Singleton
class TenantContextProvider @Inject constructor() {
    private val _state = MutableStateFlow(ActiveTenantHeaders())
    val state: StateFlow<ActiveTenantHeaders> = _state.asStateFlow()

    fun current(): ActiveTenantHeaders = _state.value

    fun updateTenant(businessId: String?, branchId: String?) {
        _state.value = _state.value.copy(
            businessId = businessId?.takeIf { it.isNotBlank() },
            branchId = branchId?.takeIf { it.isNotBlank() },
        )
    }

    fun updateLanguage(language: AppLanguage) {
        _state.value = _state.value.copy(language = language)
    }

    fun clearTenant() {
        _state.value = _state.value.copy(businessId = null, branchId = null)
    }
}

/**
 * Standard pagination, filtering, sorting, and search query builder for Laravel REST collections.
 */
enum class SortDirection(val wireValue: String) {
    ASC("asc"),
    DESC("desc"),
}

data class PageRequest(
    val page: Int = 1,
    val perPage: Int = 20,
    val search: String? = null,
    val sortBy: String? = null,
    val sortDirection: SortDirection = SortDirection.DESC,
    val filters: Map<String, String> = emptyMap(),
) {
    fun toQueryMap(): Map<String, String> = buildMap {
        put("page", page.coerceAtLeast(1).toString())
        put("per_page", perPage.coerceIn(1, 100).toString())
        search?.trim()?.takeIf { it.isNotEmpty() }?.let { put("search", it) }
        sortBy?.trim()?.takeIf { it.isNotEmpty() }?.let {
            put("sort_by", it)
            put("sort_dir", sortDirection.wireValue)
        }
        filters.forEach { (key, value) ->
            if (key.isNotBlank() && value.isNotBlank()) {
                put(key.trim(), value.trim())
            }
        }
    }
}

data class PagedResponse<T>(
    val items: List<T>,
    val currentPage: Int,
    val lastPage: Int,
    val perPage: Int,
    val total: Int,
) {
    val hasNextPage: Boolean get() = currentPage < lastPage
}
