package com.example.feature.shell.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.ApiError
import com.example.core.common.AppLanguage
import com.example.core.common.AppResult
import com.example.core.common.ThemeMode
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.network.ApiConfig
import com.example.core.network.TenantContextProvider
import com.example.core.security.SessionEvent
import com.example.core.security.SessionExpiryBus
import com.example.feature.auth.domain.AuthRepository
import com.example.feature.auth.domain.AuthSessionState
import com.example.feature.business.domain.ActiveTenantContext
import com.example.feature.business.domain.BranchSummary
import com.example.feature.business.domain.BusinessRbacRepository
import com.example.feature.business.domain.BusinessRepository
import com.example.feature.business.domain.BusinessSummary
import com.example.feature.business.domain.CreateBusinessInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WorkspaceUiState(
    val sessionState: AuthSessionState = AuthSessionState.Checking,
    val preferences: AppPreferences = AppPreferences(),
    val businesses: List<BusinessSummary> = emptyList(),
    val branches: List<BranchSummary> = emptyList(),
    val activeTenant: ActiveTenantContext = ActiveTenantContext(),
    val isBackendConfigured: Boolean = false,
    val isSwitchingTenant: Boolean = false,
    val tenantError: ApiError? = null,
    val tenantNotice: String? = null,
)

private data class TenantOperationState(
    val isBusy: Boolean = false,
    val error: ApiError? = null,
    val notice: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WorkspaceViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val businessRepository: BusinessRepository,
    private val businessRbacRepository: BusinessRbacRepository,
    private val preferencesRepository: AppPreferencesRepository,
    private val tenantContextProvider: TenantContextProvider,
    private val sessionExpiryBus: SessionExpiryBus,
    private val apiConfig: ApiConfig,
) : ViewModel() {

    private val tenantOperationState = MutableStateFlow(TenantOperationState())

    private val branchesFlow = preferencesRepository.preferencesFlow.flatMapLatest { prefs ->
        val businessId = prefs.activeBusinessId
        if (businessId.isNullOrBlank()) {
            flowOf(emptyList())
        } else {
            businessRepository.observeBranches(businessId)
        }
    }

    private val rbacAndOpFlow = combine(
        businessRepository.activePermissionsFlow,
        businessRepository.activeRoleFlow,
        tenantOperationState,
    ) { permissions, role, op -> Triple(permissions, role, op) }

    val uiState: StateFlow<WorkspaceUiState> = combine(
        authRepository.sessionState,
        preferencesRepository.preferencesFlow,
        businessRepository.observeBusinesses(),
        branchesFlow,
        rbacAndOpFlow,
    ) { session, prefs, businesses, branches, (livePermissions, liveRole, opState) ->
        val rawBusiness = businesses.firstOrNull { it.id == prefs.activeBusinessId }
            ?: businesses.firstOrNull()
        val activeBusiness = rawBusiness?.let { biz ->
            biz.copy(
                permissions = if (livePermissions.isNotEmpty()) livePermissions else biz.permissions,
                roleName = liveRole ?: biz.roleName,
            )
        }
        val activeBranch = branches.firstOrNull { it.id == prefs.activeBranchId }
        val isPrototype = (session as? AuthSessionState.Authenticated)?.isPrototypeSession == true

        WorkspaceUiState(
            sessionState = session,
            preferences = prefs,
            businesses = businesses,
            branches = branches,
            activeTenant = ActiveTenantContext(
                business = activeBusiness,
                branch = activeBranch,
                isPrototypeSession = isPrototype,
            ),
            isBackendConfigured = apiConfig.isConfigured,
            isSwitchingTenant = opState.isBusy,
            tenantError = opState.error,
            tenantNotice = opState.notice,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkspaceUiState(isBackendConfigured = apiConfig.isConfigured),
    )

    init {
        viewModelScope.launch {
            authRepository.restoreSession()
        }
        viewModelScope.launch {
            sessionExpiryBus.events.collect { event ->
                if (event is SessionEvent.Expired) {
                    authRepository.handleSessionExpired()
                }
            }
        }
    }

    fun selectLanguage(language: AppLanguage) {
        viewModelScope.launch {
            tenantContextProvider.updateLanguage(language)
            preferencesRepository.setLanguage(language)
        }
    }

    fun selectThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
        }
    }

    fun toggleLightDarkTheme() {
        val next = when (uiState.value.preferences.themeMode) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT, ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        selectThemeMode(next)
    }

    fun switchBusiness(businessId: String) {
        viewModelScope.launch {
            tenantOperationState.update { it.copy(isBusy = true, error = null, notice = null) }
            when (val result = businessRepository.switchBusiness(businessId)) {
                is AppResult.Success -> tenantOperationState.update { it.copy(isBusy = false, error = null) }
                is AppResult.Error -> tenantOperationState.update { it.copy(isBusy = false, error = result.error) }
            }
        }
    }

    fun switchBranch(branchId: String?) {
        viewModelScope.launch {
            tenantOperationState.update { it.copy(error = null) }
            val result = businessRepository.switchBranch(branchId)
            if (result is AppResult.Error) {
                tenantOperationState.update { it.copy(error = result.error) }
            }
        }
    }

    fun refreshBusinesses() {
        viewModelScope.launch {
            tenantOperationState.update { it.copy(isBusy = true, error = null, notice = null) }
            when (val result = businessRepository.refreshBusinessesFromBackend()) {
                is AppResult.Success -> tenantOperationState.update { it.copy(isBusy = false, error = null) }
                is AppResult.Error -> tenantOperationState.update { it.copy(isBusy = false, error = result.error) }
            }
        }
    }

    fun createBusiness(input: CreateBusinessInput) {
        viewModelScope.launch {
            tenantOperationState.update { it.copy(isBusy = true, error = null, notice = null) }
            when (val result = businessRepository.createBusiness(input)) {
                is AppResult.Success -> tenantOperationState.update {
                    it.copy(isBusy = false, notice = "Created ${result.data.name}.")
                }
                is AppResult.Error -> tenantOperationState.update {
                    it.copy(isBusy = false, error = result.error)
                }
            }
        }
    }

    fun acceptInvitation(token: String) {
        viewModelScope.launch {
            tenantOperationState.update { it.copy(isBusy = true, error = null, notice = null) }
            when (val result = businessRbacRepository.acceptInvitation(token)) {
                is AppResult.Success -> tenantOperationState.update {
                    it.copy(isBusy = false, notice = result.data)
                }
                is AppResult.Error -> tenantOperationState.update {
                    it.copy(isBusy = false, error = result.error)
                }
            }
        }
    }

    fun clearTenantFeedback() {
        tenantOperationState.update { it.copy(error = null, notice = null) }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }
}
