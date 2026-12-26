package com.example.feature.auth.data

import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.network.ApiConfig
import com.example.core.network.TenantContextProvider
import com.example.core.security.SecureTokenStorage
import com.example.feature.auth.domain.AuthRepository
import com.example.feature.auth.domain.AuthSessionState
import com.example.feature.auth.domain.UserProfile
import com.example.feature.business.domain.BusinessRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val tokenStorage: SecureTokenStorage,
    private val businessRepository: BusinessRepository,
    private val preferencesRepository: AppPreferencesRepository,
    private val tenantContextProvider: TenantContextProvider,
    private val apiConfig: ApiConfig,
) : AuthRepository {

    private val _sessionState = MutableStateFlow<AuthSessionState>(AuthSessionState.Checking)
    override val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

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

        // Stage 2 will verify the stored Sanctum token against the documented Laravel /user endpoint.
        tenantContextProvider.updateTenant(prefs.activeBusinessId, prefs.activeBranchId)
        _sessionState.value = AuthSessionState.Unauthenticated(sessionExpiredNotice = false)
    }

    override suspend fun signIn(email: String, password: String): AppResult<UserProfile> {
        if (!apiConfig.isConfigured) {
            // Strict contract-first rule: never fabricate Laravel endpoints or fake production sign-in.
            return AppResult.Error(ApiError.BackendNotConfigured())
        }
        // Stage 2 binds the actual Laravel 13 Sanctum login endpoint from the user's API documentation.
        return AppResult.Error(ApiError.BackendNotConfigured())
    }

    override suspend fun enterPrototypeInspectionSession() {
        // Exercises the real AndroidKeyStore AES-GCM token vault while clearly flagging prototype mode.
        tokenStorage.saveToken(PROTOTYPE_TOKEN_MARKER)
        businessRepository.seedPrototypeWorkspacesForUiInspection()
        _sessionState.value = AuthSessionState.Authenticated(
            user = PROTOTYPE_USER,
            isPrototypeSession = true,
        )
    }

    override suspend fun signOut() {
        tokenStorage.clearToken()
        businessRepository.clearAllTenantCaches()
        _sessionState.value = AuthSessionState.Unauthenticated(sessionExpiredNotice = false)
    }

    override suspend fun handleSessionExpired() {
        tokenStorage.clearToken()
        businessRepository.clearAllTenantCaches()
        _sessionState.value = AuthSessionState.Unauthenticated(sessionExpiredNotice = true)
    }

    private companion object {
        const val PROTOTYPE_TOKEN_MARKER = "scm_stage1_prototype_preview_token"
        val PROTOTYPE_USER = UserProfile(
            id = "proto_user_01",
            name = "Workspace Evaluator",
            email = "preview@smartcommerce.local",
            roleLabel = "Stage 1 Prototype",
        )
    }
}
