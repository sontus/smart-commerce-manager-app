package com.example.feature.business.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.feature.business.domain.BranchSummary
import com.example.feature.business.domain.BusinessInvitation
import com.example.feature.business.domain.BusinessMember
import com.example.feature.business.domain.BusinessRbacRepository
import com.example.feature.business.domain.BusinessRepository
import com.example.feature.business.domain.BusinessRole
import com.example.feature.business.domain.CreateInvitationInput
import com.example.feature.business.domain.UpdateMemberInput
import com.example.feature.business.domain.UpsertRoleInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BusinessTeamRbacUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val members: List<BusinessMember> = emptyList(),
    val invitations: List<BusinessInvitation> = emptyList(),
    val roles: List<BusinessRole> = emptyList(),
    val branches: List<BranchSummary> = emptyList(),
    val activePermissions: Set<String> = emptySet(),
    val activeRoleName: String? = null,
    val error: ApiError? = null,
)

@HiltViewModel
class BusinessTeamRbacViewModel @Inject constructor(
    private val rbacRepository: BusinessRbacRepository,
    private val businessRepository: BusinessRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BusinessTeamRbacUiState())
    val uiState: StateFlow<BusinessTeamRbacUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val membersDeferred = async { rbacRepository.fetchMembers() }
            val invitesDeferred = async { rbacRepository.fetchInvitations() }
            val rolesDeferred = async { rbacRepository.fetchRoles() }
            val branchesDeferred = async { businessRepository.refreshBranches() }
            val permsDeferred = async { businessRepository.refreshPermissionsSummary() }

            val membersRes = membersDeferred.await()
            val invitesRes = invitesDeferred.await()
            val rolesRes = rolesDeferred.await()
            val branchesRes = branchesDeferred.await()
            permsDeferred.await()

            val firstError = listOf(membersRes, invitesRes, rolesRes)
                .filterIsInstance<AppResult.Error>()
                .firstOrNull { it.error !is ApiError.Forbidden }
                ?.error

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    members = (membersRes as? AppResult.Success)?.data ?: state.members,
                    invitations = (invitesRes as? AppResult.Success)?.data ?: state.invitations,
                    roles = (rolesRes as? AppResult.Success)?.data ?: state.roles,
                    branches = (branchesRes as? AppResult.Success)?.data ?: state.branches,
                    activePermissions = businessRepository.activePermissionsFlow.value,
                    activeRoleName = businessRepository.activeRoleFlow.value,
                    error = firstError,
                )
            }
        }
    }

    fun updateMember(memberId: String, input: UpdateMemberInput, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val res = rbacRepository.updateMember(memberId, input)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refreshAll()
                    onSuccess("Member updated successfully.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
            }
        }
    }

    fun removeMemberRole(memberId: String, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val res = rbacRepository.removeMemberRole(memberId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refreshAll()
                    onSuccess("Role removed from member.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
            }
        }
    }

    fun removeMember(memberId: String, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val res = rbacRepository.removeMember(memberId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refreshAll()
                    onSuccess("Member removed from business.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
            }
        }
    }

    fun sendInvitation(email: String, roleId: Long, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val res = rbacRepository.createInvitation(CreateInvitationInput(email, roleId))) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refreshAll()
                    onSuccess("Invitation sent to ${res.data.email}.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
            }
        }
    }

    fun cancelInvitation(invitationId: String, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val res = rbacRepository.cancelInvitation(invitationId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refreshAll()
                    onSuccess("Invitation cancelled.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
            }
        }
    }

    fun acceptInvitation(token: String, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val res = rbacRepository.acceptInvitation(token)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    onSuccess(res.data)
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
            }
        }
    }

    fun syncRoleTemplates(onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val res = rbacRepository.syncRoleTemplates()) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            roles = res.data,
                            activePermissions = businessRepository.activePermissionsFlow.value,
                        )
                    }
                    onSuccess("Role templates synchronized.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
            }
        }
    }

    fun saveRole(roleId: String?, name: String, permissions: List<String>, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            val input = UpsertRoleInput(name = name, permissions = permissions)
            val res = if (roleId == null) {
                rbacRepository.createRole(input)
            } else {
                rbacRepository.updateRole(roleId, input)
            }
            when (res) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refreshAll()
                    onSuccess(if (roleId == null) "Role ${res.data.name} created." else "Role ${res.data.name} updated.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
            }
        }
    }

    fun deleteRole(roleId: String, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val res = rbacRepository.deleteRole(roleId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refreshAll()
                    onSuccess("Role deleted.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
            }
        }
    }
}
