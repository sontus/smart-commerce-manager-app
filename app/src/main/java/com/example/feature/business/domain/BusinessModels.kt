package com.example.feature.business.domain

import com.example.core.common.AppResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class BusinessSummary(
    val id: String,
    val name: String,
    val businessType: String,
    val currencyCode: String,
    val subscriptionPlan: String,
    val roleName: String,
    val permissions: Set<String> = emptySet(),
)

data class BusinessDetails(
    val id: String,
    val name: String,
    val legalName: String,
    val businessType: String,
    val phone: String,
    val email: String,
    val countryCode: String,
    val currency: String,
    val timezone: String,
    val taxNumber: String,
    val address: String,
    val roleName: String,
    val subscriptionPlan: String,
)

data class CreateBusinessInput(
    val name: String,
    val businessType: String = "retail",
    val countryCode: String = "BD",
    val currency: String = "BDT",
    val timezone: String = "Asia/Dhaka",
    val branchName: String = "Main Branch",
)

data class UpdateBusinessInput(
    val name: String,
    val legalName: String = "",
    val businessType: String = "retail",
    val phone: String = "",
    val email: String = "",
    val countryCode: String = "BD",
    val currency: String = "BDT",
    val timezone: String = "Asia/Dhaka",
    val taxNumber: String = "",
    val address: String = "",
)

data class BranchSummary(
    val id: String,
    val businessId: String,
    val name: String,
    val code: String,
    val city: String,
    val isDefault: Boolean,
    val phone: String = "",
    val address: String = "",
    val status: String = "active",
)

data class UpsertBranchInput(
    val name: String,
    val code: String,
    val phone: String = "",
    val address: String = "",
    val status: String = "active",
)

data class ActiveTenantContext(
    val business: BusinessSummary? = null,
    val branch: BranchSummary? = null,
    val isPrototypeSession: Boolean = false,
)

interface BusinessRepository {
    val activePermissionsFlow: StateFlow<Set<String>>
    val activeRoleFlow: StateFlow<String?>

    fun observeBusinesses(): Flow<List<BusinessSummary>>
    fun observeBranches(businessId: String): Flow<List<BranchSummary>>

    suspend fun refreshBusinessesFromBackend(): AppResult<List<BusinessSummary>>
    suspend fun switchBusiness(businessId: String): AppResult<Unit>
    suspend fun switchBranch(branchId: String?): AppResult<Unit>

    suspend fun fetchCurrentBusinessDetails(): AppResult<BusinessDetails>
    suspend fun createBusiness(input: CreateBusinessInput): AppResult<BusinessSummary>
    suspend fun updateCurrentBusiness(input: UpdateBusinessInput): AppResult<BusinessDetails>

    suspend fun refreshBranches(): AppResult<List<BranchSummary>>
    suspend fun createBranch(input: UpsertBranchInput): AppResult<BranchSummary>
    suspend fun updateBranch(branchId: String, input: UpsertBranchInput): AppResult<BranchSummary>
    suspend fun refreshPermissionsSummary(): AppResult<Set<String>>

    /**
     * Clearly separated Design Preview helper.
     * Never invoked during live Laravel API authentication or sync flows.
     */
    suspend fun seedPrototypeWorkspacesForUiInspection()
    suspend fun clearAllTenantCaches()
}
