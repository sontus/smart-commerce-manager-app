package com.example.feature.business.domain

import com.example.core.common.AppResult

data class BusinessMember(
    val id: String,
    val userId: String,
    val name: String,
    val email: String,
    val roleId: String?,
    val roleName: String,
    val status: String,
    val branchIds: List<String> = emptyList(),
    val isOwner: Boolean = false,
)

data class UpdateMemberInput(
    val roleId: Long?,
    val status: String,
    val branchIds: List<Long>,
)

data class BusinessInvitation(
    val id: String,
    val email: String,
    val roleId: String?,
    val roleName: String,
    val status: String,
    val expiresAt: String = "",
    val invitedBy: String = "",
)

data class CreateInvitationInput(
    val email: String,
    val roleId: Long,
)

data class BusinessRole(
    val id: String,
    val name: String,
    val permissions: List<String> = emptyList(),
    val isSystem: Boolean = false,
    val membersCount: Int = 0,
)

data class UpsertRoleInput(
    val name: String,
    val permissions: List<String>,
)

/**
 * Contract for Laravel 13 Business Members, Invitations, and RBAC Roles endpoints
 * (Postman Collection Section 02: Businesses, Branches & RBAC).
 */
interface BusinessRbacRepository {
    suspend fun fetchMembers(): AppResult<List<BusinessMember>>
    suspend fun updateMember(memberId: String, input: UpdateMemberInput): AppResult<BusinessMember>
    suspend fun removeMemberRole(memberId: String): AppResult<Unit>
    suspend fun removeMember(memberId: String): AppResult<Unit>

    suspend fun fetchInvitations(): AppResult<List<BusinessInvitation>>
    suspend fun createInvitation(input: CreateInvitationInput): AppResult<BusinessInvitation>
    suspend fun cancelInvitation(invitationId: String): AppResult<Unit>
    suspend fun acceptInvitation(token: String): AppResult<String>

    suspend fun fetchRoles(): AppResult<List<BusinessRole>>
    suspend fun syncRoleTemplates(): AppResult<List<BusinessRole>>
    suspend fun createRole(input: UpsertRoleInput): AppResult<BusinessRole>
    suspend fun updateRole(roleId: String, input: UpsertRoleInput): AppResult<BusinessRole>
    suspend fun deleteRole(roleId: String): AppResult<Unit>
}
