package com.example.feature.business.domain

import com.example.core.common.AppResult
import kotlinx.coroutines.flow.Flow

data class BusinessSummary(
    val id: String,
    val name: String,
    val businessType: String,
    val currencyCode: String,
    val subscriptionPlan: String,
    val roleName: String,
    val permissions: Set<String> = emptySet(),
)

data class BranchSummary(
    val id: String,
    val businessId: String,
    val name: String,
    val code: String,
    val city: String,
    val isDefault: Boolean,
)

data class ActiveTenantContext(
    val business: BusinessSummary? = null,
    val branch: BranchSummary? = null,
    val isPrototypeSession: Boolean = false,
)

interface BusinessRepository {
    fun observeBusinesses(): Flow<List<BusinessSummary>>
    fun observeBranches(businessId: String): Flow<List<BranchSummary>>
    suspend fun refreshBusinessesFromBackend(): AppResult<List<BusinessSummary>>
    suspend fun switchBusiness(businessId: String): AppResult<Unit>
    suspend fun switchBranch(branchId: String?): AppResult<Unit>

    /**
     * Clearly separated Stage 1 prototype inspection helper.
     * Never invoked during production Laravel API authentication or sync flows.
     */
    suspend fun seedPrototypeWorkspacesForUiInspection()
    suspend fun clearAllTenantCaches()
}
