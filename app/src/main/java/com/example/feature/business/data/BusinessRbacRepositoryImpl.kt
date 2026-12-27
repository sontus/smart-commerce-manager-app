package com.example.feature.business.data

import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.network.ApiConfig
import com.example.core.network.LaravelJson
import com.example.core.network.SafeApiExecutor
import com.example.core.network.TenantContextProvider
import com.example.feature.business.data.remote.AcceptInvitationRequestDto
import com.example.feature.business.data.remote.BusinessApiService
import com.example.feature.business.data.remote.CreateInvitationRequestDto
import com.example.feature.business.data.remote.UpdateMemberRequestDto
import com.example.feature.business.data.remote.UpsertRoleRequestDto
import com.example.feature.business.domain.BusinessInvitation
import com.example.feature.business.domain.BusinessMember
import com.example.feature.business.domain.BusinessRbacRepository
import com.example.feature.business.domain.BusinessRepository
import com.example.feature.business.domain.BusinessRole
import com.example.feature.business.domain.CreateInvitationInput
import com.example.feature.business.domain.UpdateMemberInput
import com.example.feature.business.domain.UpsertRoleInput
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BusinessRbacRepositoryImpl @Inject constructor(
    private val businessApiService: BusinessApiService,
    private val businessRepository: BusinessRepository,
    private val tenantContextProvider: TenantContextProvider,
    private val apiConfig: ApiConfig,
    private val safeApiExecutor: SafeApiExecutor,
) : BusinessRbacRepository {

    private fun isPrototypeWorkspace(): Boolean =
        tenantContextProvider.current().businessId?.startsWith("proto_") == true

    override suspend fun fetchMembers(): AppResult<List<BusinessMember>> {
        if (isPrototypeWorkspace()) return AppResult.Success(prototypeMembers())
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())

        return when (val result = safeApiExecutor.execute { businessApiService.getMembers() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapNotNull(::parseMember)
                AppResult.Success(items)
            }
        }
    }

    override suspend fun updateMember(memberId: String, input: UpdateMemberInput): AppResult<BusinessMember> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val result = safeApiExecutor.execute {
            businessApiService.updateMember(
                memberId = memberId,
                request = UpdateMemberRequestDto(
                    roleId = input.roleId,
                    status = input.status.trim().ifEmpty { "active" },
                    branchIds = input.branchIds,
                ),
            )
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                val memberMap = LaravelJson.asMap(map["member"]) ?: map
                val parsed = parseMember(memberMap) ?: BusinessMember(
                    id = memberId,
                    userId = memberId,
                    name = "Member #$memberId",
                    email = "",
                    roleId = input.roleId?.toString(),
                    roleName = "Assigned",
                    status = input.status,
                    branchIds = input.branchIds.map { it.toString() },
                )
                AppResult.Success(parsed)
            }
        }
    }

    override suspend fun removeMemberRole(memberId: String): AppResult<Unit> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { businessApiService.removeMemberRole(memberId) }) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(Unit)
        }
    }

    override suspend fun removeMember(memberId: String): AppResult<Unit> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { businessApiService.removeMember(memberId) }) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(Unit)
        }
    }

    override suspend fun fetchInvitations(): AppResult<List<BusinessInvitation>> {
        if (isPrototypeWorkspace()) return AppResult.Success(prototypeInvitations())
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())

        return when (val result = safeApiExecutor.execute { businessApiService.getInvitations() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapNotNull(::parseInvitation)
                AppResult.Success(items)
            }
        }
    }

    override suspend fun createInvitation(input: CreateInvitationInput): AppResult<BusinessInvitation> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val trimmedEmail = input.email.trim()
        val result = safeApiExecutor.execute {
            businessApiService.createInvitation(
                CreateInvitationRequestDto(
                    email = trimmedEmail,
                    roleId = input.roleId,
                ),
            )
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                val invMap = LaravelJson.asMap(map["invitation"]) ?: map
                val parsed = parseInvitation(invMap) ?: BusinessInvitation(
                    id = "inv_${System.currentTimeMillis()}",
                    email = trimmedEmail,
                    roleId = input.roleId.toString(),
                    roleName = "Role #${input.roleId}",
                    status = "pending",
                )
                AppResult.Success(parsed)
            }
        }
    }

    override suspend fun cancelInvitation(invitationId: String): AppResult<Unit> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { businessApiService.deleteInvitation(invitationId) }) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(Unit)
        }
    }

    override suspend fun acceptInvitation(token: String): AppResult<String> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val trimmed = token.trim()
        if (trimmed.isBlank()) {
            return AppResult.Error(
                ApiError.Validation(
                    message = "Invitation token is required.",
                    fieldErrors = mapOf("token" to listOf("Invitation token is required.")),
                ),
            )
        }
        val result = safeApiExecutor.execute {
            businessApiService.acceptInvitation(AcceptInvitationRequestDto(token = trimmed))
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val message = LaravelJson.stringOf(result.data, "message")
                    ?: "Invitation accepted. Workspace access updated."
                businessRepository.refreshBusinessesFromBackend()
                AppResult.Success(message)
            }
        }
    }

    override suspend fun fetchRoles(): AppResult<List<BusinessRole>> {
        if (isPrototypeWorkspace()) return AppResult.Success(prototypeRoles())
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())

        return when (val result = safeApiExecutor.execute { businessApiService.getRoles() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapNotNull(::parseRole)
                AppResult.Success(items)
            }
        }
    }

    override suspend fun syncRoleTemplates(): AppResult<List<BusinessRole>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { businessApiService.syncRoleTemplates() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                businessRepository.refreshPermissionsSummary()
                fetchRoles()
            }
        }
    }

    override suspend fun createRole(input: UpsertRoleInput): AppResult<BusinessRole> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val result = safeApiExecutor.execute {
            businessApiService.createRole(
                UpsertRoleRequestDto(
                    name = input.name.trim(),
                    permissions = input.permissions.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                ),
            )
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                val roleMap = LaravelJson.asMap(map["role"]) ?: map
                val parsed = parseRole(roleMap) ?: BusinessRole(
                    id = "role_${System.currentTimeMillis()}",
                    name = input.name.trim(),
                    permissions = input.permissions,
                )
                AppResult.Success(parsed)
            }
        }
    }

    override suspend fun updateRole(roleId: String, input: UpsertRoleInput): AppResult<BusinessRole> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val result = safeApiExecutor.execute {
            businessApiService.updateRole(
                roleId = roleId,
                request = UpsertRoleRequestDto(
                    name = input.name.trim(),
                    permissions = input.permissions.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                ),
            )
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                businessRepository.refreshPermissionsSummary()
                val map = LaravelJson.unwrapDataMap(result.data)
                val roleMap = LaravelJson.asMap(map["role"]) ?: map
                val parsed = parseRole(roleMap) ?: BusinessRole(
                    id = roleId,
                    name = input.name.trim(),
                    permissions = input.permissions,
                )
                AppResult.Success(parsed)
            }
        }
    }

    override suspend fun deleteRole(roleId: String): AppResult<Unit> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { businessApiService.deleteRole(roleId) }) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(Unit)
        }
    }

    private fun parseMember(map: Map<String, Any?>): BusinessMember? {
        val id = LaravelJson.stringOf(map, "id", "member_id") ?: return null
        val userObj = LaravelJson.asMap(map["user"])
        val roleObj = LaravelJson.asMap(map["role"])
        val name = LaravelJson.stringOf(userObj, "name", "full_name")
            ?: LaravelJson.stringOf(map, "name", "user_name")
            ?: "Member #$id"
        val email = LaravelJson.stringOf(userObj, "email")
            ?: LaravelJson.stringOf(map, "email")
            ?: ""
        val roleId = LaravelJson.stringOf(roleObj, "id")
            ?: LaravelJson.stringOf(map, "role_id")
        val roleName = LaravelJson.stringOf(roleObj, "name", "display_name")
            ?: LaravelJson.stringOf(map, "role_name", "role")
            ?: "Unassigned"
        val status = LaravelJson.stringOf(map, "status") ?: "active"
        val isOwner = LaravelJson.boolOf(map, "is_owner") == true ||
            roleName.equals("Owner", ignoreCase = true)

        val branchIdsFromList = LaravelJson.stringListOf(map, "branch_ids")
        val branchIdsFromObjs = LaravelJson.asList(map["branches"])
            ?.mapNotNull { item -> LaravelJson.stringOf(LaravelJson.asMap(item), "id", "branch_id") }
            .orEmpty()

        return BusinessMember(
            id = id,
            userId = LaravelJson.stringOf(userObj, "id") ?: LaravelJson.stringOf(map, "user_id") ?: id,
            name = name,
            email = email,
            roleId = roleId,
            roleName = roleName,
            status = status,
            branchIds = (branchIdsFromList + branchIdsFromObjs).distinct(),
            isOwner = isOwner,
        )
    }

    private fun parseInvitation(map: Map<String, Any?>): BusinessInvitation? {
        val id = LaravelJson.stringOf(map, "id", "invitation_id") ?: return null
        val email = LaravelJson.stringOf(map, "email") ?: return null
        val roleObj = LaravelJson.asMap(map["role"])
        val inviterObj = LaravelJson.asMap(map["inviter"]) ?: LaravelJson.asMap(map["invited_by"])
        return BusinessInvitation(
            id = id,
            email = email,
            roleId = LaravelJson.stringOf(roleObj, "id") ?: LaravelJson.stringOf(map, "role_id"),
            roleName = LaravelJson.stringOf(roleObj, "name", "display_name")
                ?: LaravelJson.stringOf(map, "role_name")
                ?: "Member",
            status = LaravelJson.stringOf(map, "status") ?: "pending",
            expiresAt = LaravelJson.stringOf(map, "expires_at", "created_at") ?: "",
            invitedBy = LaravelJson.stringOf(inviterObj, "name") ?: "",
        )
    }

    private fun parseRole(map: Map<String, Any?>): BusinessRole? {
        val id = LaravelJson.stringOf(map, "id", "role_id") ?: return null
        val name = LaravelJson.stringOf(map, "name", "display_name") ?: "Role #$id"
        val directPerms = LaravelJson.stringListOf(map, "permissions")
        val objPerms = LaravelJson.asList(map["permissions"])
            ?.mapNotNull { item -> LaravelJson.stringOf(LaravelJson.asMap(item), "name", "key", "slug") }
            .orEmpty()
        val isSystem = LaravelJson.boolOf(map, "is_system", "is_default", "locked") ?: false
        val count = LaravelJson.intOf(map, "members_count", "users_count") ?: 0
        return BusinessRole(
            id = id,
            name = name,
            permissions = (directPerms + objPerms).distinct(),
            isSystem = isSystem,
            membersCount = count,
        )
    }

    private fun prototypeMembers(): List<BusinessMember> = listOf(
        BusinessMember(
            id = "proto_m1",
            userId = "u1",
            name = "Arif Hasan (Preview)",
            email = "owner@smartcommerce.local",
            roleId = "1",
            roleName = "Owner",
            status = "active",
            branchIds = listOf("proto_br_dhk_gulshan", "proto_br_dhk_dhanmondi"),
            isOwner = true,
        ),
        BusinessMember(
            id = "proto_m2",
            userId = "u2",
            name = "Farhana Akter (Preview)",
            email = "manager@smartcommerce.local",
            roleId = "2",
            roleName = "Branch Manager",
            status = "active",
            branchIds = listOf("proto_br_dhk_gulshan"),
        ),
    )

    private fun prototypeInvitations(): List<BusinessInvitation> = listOf(
        BusinessInvitation(
            id = "proto_inv1",
            email = "cashier@smartcommerce.local",
            roleId = "3",
            roleName = "POS Cashier",
            status = "pending",
            expiresAt = "7 days",
        ),
    )

    private fun prototypeRoles(): List<BusinessRole> = listOf(
        BusinessRole(
            id = "1",
            name = "Owner",
            permissions = listOf("*"),
            isSystem = true,
            membersCount = 1,
        ),
        BusinessRole(
            id = "2",
            name = "Branch Manager",
            permissions = listOf("dashboard.view", "products.view", "inventory.manage", "pos.access", "reports.view"),
            isSystem = false,
            membersCount = 1,
        ),
        BusinessRole(
            id = "3",
            name = "POS Cashier",
            permissions = listOf("pos.access", "sales.view", "customers.view"),
            isSystem = false,
            membersCount = 0,
        ),
    )
}
