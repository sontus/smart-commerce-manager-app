package com.example.feature.auth.data

import android.os.Build
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.network.ApiConfig
import com.example.core.network.LaravelJson
import com.example.core.network.SafeApiExecutor
import com.example.core.network.TenantContextProvider
import com.example.core.security.SecureTokenStorage
import com.example.feature.auth.data.remote.AuthApiService
import com.example.feature.auth.data.remote.LoginRequestDto
import com.example.feature.auth.domain.AuthRepository
import com.example.feature.auth.domain.AuthSessionState
import com.example.feature.auth.domain.UserProfile
import com.example.feature.business.domain.BusinessRepository
import com.example.feature.dashboard.data.remote.DashboardApiService
import com.example.feature.dashboard.data.remote.DeviceTokenRequestDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val tokenStorage: SecureTokenStorage,
    private val businessRepository: BusinessRepository,
    private val preferencesRepository: AppPreferencesRepository,
    private val tenantContextProvider: TenantContextProvider,
    private val apiConfig: ApiConfig,
    private val authApiService: AuthApiService,
    private val dashboardApiService: DashboardApiService,
    private val safeApiExecutor: SafeApiExecutor,
) : AuthRepository {

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Checking)
    override val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    private val loginInFlight = AtomicBoolean(false)

    override val isBackendConfigured: Boolean
        get() = apiConfig.isConfigured

    override suspend fun restoreSession() {
        val prefs = preferencesRepository.preferencesFlow.first()
        tenantContextProvider.updateLanguage(prefs.language)

        val storedToken = tokenStorage.getToken()
        if (storedToken.isNullOrBlank()) {
            _sessionState.value = AuthSessionState.Unauthenticated(sessionExpiredNotice = false)
            return
        }

        if (storedToken == PROTOTYPE_TOKEN_MARKER) {
            tenantContextProvider.updateTenant(prefs.activeBusinessId, prefs.activeBranchId)
            val existingBusinesses = businessRepository.observeBusinesses().first()
            if (existingBusinesses.isEmpty()) {
                businessRepository.seedPrototypeWorkspacesForUiInspection()
            }
            _sessionState.value = AuthSessionState.Authenticated(
                user = PROTOTYPE_USER,
                isPrototypeSession = true,
            )
            return
        }

        if (!apiConfig.isConfigured) {
            signOut()
            return
        }

        tenantContextProvider.updateTenant(prefs.activeBusinessId, prefs.activeBranchId)
        when (val meResult = safeApiExecutor.execute { authApiService.me() }) {
            is AppResult.Success -> {
                val user = parseUserProfile(meResult.data, fallbackEmail = "")
                businessRepository.refreshBusinessesFromBackend()
                _sessionState.value = AuthSessionState.Authenticated(
                    user = user,
                    isPrototypeSession = false,
                )
                syncPendingFcmTokenBestEffort()
            }
            is AppResult.Error -> {
                when (meResult.error) {
                    is ApiError.Unauthorized -> handleSessionExpired()
                    is ApiError.NetworkUnavailable -> {
                        // Offline grace: keep encrypted token and cached businesses accessible for read-only views
                        val cachedBusinesses = businessRepository.observeBusinesses().first()
                        if (cachedBusinesses.isNotEmpty()) {
                            _sessionState.value = AuthSessionState.Authenticated(
                                user = UserProfile(
                                    id = "cached",
                                    name = "Offline Workspace",
                                    email = "",
                                    roleLabel = cachedBusinesses.first().roleName,
                                ),
                                isPrototypeSession = false,
                            )
                        } else {
                            _sessionState.value = AuthSessionState.Unauthenticated(sessionExpiredNotice = false)
                        }
                    }
                    else -> {
                        _sessionState.value = AuthSessionState.Unauthenticated(sessionExpiredNotice = false)
                    }
                }
            }
        }
    }

    override suspend fun signIn(email: String, password: String): AppResult<UserProfile> {
        if (!apiConfig.isConfigured) {
            return AppResult.Error(ApiError.BackendNotConfigured())
        }
        if (!loginInFlight.compareAndSet(false, true)) {
            return AppResult.Error(ApiError.Validation("A sign-in request is already in progress."))
        }

        try {
            val deviceName = buildDeviceName()
            val response = safeApiExecutor.execute(emitSessionExpiryOn401 = false) {
                authApiService.login(
                    LoginRequestDto(
                        email = email.trim(),
                        password = password,
                        deviceName = deviceName,
                    ),
                )
            }

            return when (response) {
                is AppResult.Error -> response
                is AppResult.Success -> {
                    val data = LaravelJson.unwrapDataMap(response.data)
                    val token = LaravelJson.stringOf(data, "token", "access_token", "plain_text_token")
                        ?: LaravelJson.stringOf(response.data, "token", "access_token")
                        ?: return AppResult.Error(ApiError.ServerError(500, "Authentication token missing from server response."))

                    tokenStorage.saveToken(token)
                    val user = parseUserProfile(response.data, fallbackEmail = email.trim())

                    // Refresh user businesses, branches, and permissions under the live Sanctum token
                    businessRepository.refreshBusinessesFromBackend()

                    _sessionState.value = AuthSessionState.Authenticated(
                        user = user,
                        isPrototypeSession = false,
                    )
                    syncPendingFcmTokenBestEffort()
                    AppResult.Success(user)
                }
            }
        } finally {
            loginInFlight.set(false)
        }
    }

    override suspend fun refreshProfile(): AppResult<UserProfile> {
        val current = _sessionState.value as? AuthSessionState.Authenticated
            ?: return AppResult.Error(ApiError.Unauthorized())
        if (current.isPrototypeSession) {
            return AppResult.Success(current.user)
        }
        return when (val result = safeApiExecutor.execute { authApiService.me() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val updated = parseUserProfile(result.data, fallbackEmail = current.user.email)
                _sessionState.value = current.copy(user = updated)
                AppResult.Success(updated)
            }
        }
    }

    override suspend fun enterPrototypeInspectionSession() {
        tokenStorage.saveToken(PROTOTYPE_TOKEN_MARKER)
        businessRepository.seedPrototypeWorkspacesForUiInspection()
        _sessionState.value = AuthSessionState.Authenticated(
            user = PROTOTYPE_USER,
            isPrototypeSession = true,
        )
    }

    override suspend fun signOut() {
        val token = tokenStorage.getToken()
        val isLiveSession = !token.isNullOrBlank() && token != PROTOTYPE_TOKEN_MARKER && apiConfig.isConfigured
        if (isLiveSession) {
            val fcmToken = preferencesRepository.preferencesFlow.first().pendingFcmToken
            if (!fcmToken.isNullOrBlank()) {
                runCatching {
                    dashboardApiService.unregisterDeviceToken(
                        DeviceTokenRequestDto(token = fcmToken, platform = "android"),
                    )
                }
            }
            runCatching { authApiService.logout() }
        }
        tokenStorage.clearToken()
        businessRepository.clearAllTenantCaches()
        _sessionState.value = AuthSessionState.Unauthenticated(sessionExpiredNotice = false)
    }

    override suspend fun handleSessionExpired() {
        tokenStorage.clearToken()
        businessRepository.clearAllTenantCaches()
        _sessionState.value = AuthSessionState.Unauthenticated(sessionExpiredNotice = true)
    }

    private suspend fun syncPendingFcmTokenBestEffort() {
        val fcmToken = preferencesRepository.preferencesFlow.first().pendingFcmToken
        if (fcmToken.isNullOrBlank()) return
        val result = safeApiExecutor.execute {
            dashboardApiService.registerDeviceToken(
                DeviceTokenRequestDto(
                    token = fcmToken,
                    platform = "android",
                    deviceName = buildDeviceName(),
                ),
            )
        }
        if (result is AppResult.Success) {
            preferencesRepository.setPendingFcmToken(null)
        }
    }

    private fun parseUserProfile(root: Map<String, Any?>, fallbackEmail: String): UserProfile {
        val data = LaravelJson.unwrapDataMap(root)
        val userMap = LaravelJson.asMap(data["user"]) ?: data
        val roleObj = LaravelJson.asMap(userMap["role"])
        val roleName = LaravelJson.stringOf(roleObj, "name", "display_name")
            ?: LaravelJson.stringOf(userMap, "role_name", "role", "user_type")
            ?: "Member"
        return UserProfile(
            id = LaravelJson.stringOf(userMap, "id", "user_id") ?: "0",
            name = LaravelJson.stringOf(userMap, "name", "full_name") ?: fallbackEmail.substringBefore("@").ifBlank { "User" },
            email = LaravelJson.stringOf(userMap, "email") ?: fallbackEmail,
            roleLabel = roleName,
            phone = LaravelJson.stringOf(userMap, "phone", "mobile"),
            avatarUrl = LaravelJson.stringOf(userMap, "avatar_url", "avatar", "photo_url"),
            createdAt = LaravelJson.stringOf(userMap, "created_at"),
            emailVerified = LaravelJson.stringOf(userMap, "email_verified_at") != null ||
                LaravelJson.boolOf(userMap, "email_verified") == true,
        )
    }

    private fun buildDeviceName(): String {
        val raw = "${Build.MANUFACTURER.orEmpty()} ${Build.MODEL.orEmpty()}".trim()
        return if (raw.isNotEmpty()) "Android - $raw" else "Smart Commerce Android"
    }

    private companion object {
        const val PROTOTYPE_TOKEN_MARKER = "scm_stage1_prototype_preview_token"
        val PROTOTYPE_USER = UserProfile(
            id = "proto_user_01",
            name = "Workspace Evaluator",
            email = "preview@smartcommerce.local",
            roleLabel = "Design Preview",
            phone = "+880 1700-000000",
            emailVerified = true,
        )
    }
}
