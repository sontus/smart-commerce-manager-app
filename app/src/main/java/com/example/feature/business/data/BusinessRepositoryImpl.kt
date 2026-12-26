package com.example.feature.business.data

import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.database.BusinessCacheDao
import com.example.core.database.CachedBranchEntity
import com.example.core.database.CachedBusinessEntity
import com.example.core.database.TenantCacheCleaner
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.network.ApiConfig
import com.example.core.network.TenantContextProvider
import com.example.feature.business.domain.BranchSummary
import com.example.feature.business.domain.BusinessRepository
import com.example.feature.business.domain.BusinessSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BusinessRepositoryImpl @Inject constructor(
    private val businessCacheDao: BusinessCacheDao,
    private val tenantCacheCleaner: TenantCacheCleaner,
    private val preferencesRepository: AppPreferencesRepository,
    private val tenantContextProvider: TenantContextProvider,
    private val apiConfig: ApiConfig,
) : BusinessRepository {

    override fun observeBusinesses(): Flow<List<BusinessSummary>> =
        businessCacheDao.observeBusinesses().map { list ->
            list.map { it.toDomain() }
        }

    override fun observeBranches(businessId: String): Flow<List<BranchSummary>> =
        businessCacheDao.observeBranchesForBusiness(businessId).map { list ->
            list.map { it.toDomain() }
        }

    override suspend fun refreshBusinessesFromBackend(): AppResult<List<BusinessSummary>> {
        if (!apiConfig.isConfigured) {
            return AppResult.Error(ApiError.BackendNotConfigured())
        }
        // Stage 2 will invoke the documented Laravel 13 business & branch listing endpoints here.
        return AppResult.Error(ApiError.BackendNotConfigured())
    }

    override suspend fun switchBusiness(businessId: String): AppResult<Unit> {
        val currentBusinessId = tenantContextProvider.current().businessId
        if (currentBusinessId != businessId) {
            // Mandatory cross-tenant isolation: atomically purge all operational caches from previous business
            tenantCacheCleaner.clearBusinessScopedOperationalData()
        }

        val branches = businessCacheDao.observeBranchesForBusiness(businessId).first()
        val defaultBranchId = branches.firstOrNull { it.isDefault }?.id ?: branches.firstOrNull()?.id

        tenantContextProvider.updateTenant(businessId = businessId, branchId = defaultBranchId)
        preferencesRepository.setActiveBusinessAndBranch(
            businessId = businessId,
            branchId = defaultBranchId,
        )
        return AppResult.Success(Unit)
    }

    override suspend fun switchBranch(branchId: String?): AppResult<Unit> {
        val activeBusinessId = tenantContextProvider.current().businessId
            ?: preferencesRepository.preferencesFlow.first().activeBusinessId
            ?: return AppResult.Error(ApiError.Validation("No active business selected."))

        tenantContextProvider.updateTenant(businessId = activeBusinessId, branchId = branchId)
        preferencesRepository.setActiveBusinessAndBranch(
            businessId = activeBusinessId,
            branchId = branchId,
        )
        return AppResult.Success(Unit)
    }

    override suspend fun seedPrototypeWorkspacesForUiInspection() {
        val now = System.currentTimeMillis()
        val prototypeBusinesses = listOf(
            CachedBusinessEntity(
                id = "proto_biz_retail_01",
                name = "Dhaka Smart Mart (Prototype)",
                businessType = "Retail & Grocery",
                currencyCode = "BDT",
                subscriptionPlan = "Business Pro",
                roleName = "Owner",
                cachedAtEpochMs = now,
            ),
            CachedBusinessEntity(
                id = "proto_biz_wholesale_02",
                name = "Chattogram Trading Hub (Prototype)",
                businessType = "Wholesale & Distribution",
                currencyCode = "BDT",
                subscriptionPlan = "Enterprise",
                roleName = "Operations Manager",
                cachedAtEpochMs = now,
            ),
        )
        val prototypeBranches = listOf(
            CachedBranchEntity(
                id = "proto_br_dhk_gulshan",
                businessId = "proto_biz_retail_01",
                name = "Gulshan Flagship",
                code = "DHK-01",
                city = "Dhaka",
                isDefault = true,
                cachedAtEpochMs = now,
            ),
            CachedBranchEntity(
                id = "proto_br_dhk_dhanmondi",
                businessId = "proto_biz_retail_01",
                name = "Dhanmondi Outlet",
                code = "DHK-02",
                city = "Dhaka",
                isDefault = false,
                cachedAtEpochMs = now,
            ),
            CachedBranchEntity(
                id = "proto_br_ctg_agrabad",
                businessId = "proto_biz_wholesale_02",
                name = "Agrabad Depot",
                code = "CTG-01",
                city = "Chattogram",
                isDefault = true,
                cachedAtEpochMs = now,
            ),
            CachedBranchEntity(
                id = "proto_br_ctg_nasirabad",
                businessId = "proto_biz_wholesale_02",
                name = "Nasirabad Warehouse",
                code = "CTG-02",
                city = "Chattogram",
                isDefault = false,
                cachedAtEpochMs = now,
            ),
        )

        businessCacheDao.upsertBusinesses(prototypeBusinesses)
        businessCacheDao.upsertBranches(prototypeBranches)
        switchBusiness("proto_biz_retail_01")
    }

    override suspend fun clearAllTenantCaches() {
        tenantCacheCleaner.clearAllOnLogout()
        tenantContextProvider.clearTenant()
        preferencesRepository.clearTenantSelection()
    }

    private fun CachedBusinessEntity.toDomain(): BusinessSummary = BusinessSummary(
        id = id,
        name = name,
        businessType = businessType,
        currencyCode = currencyCode,
        subscriptionPlan = subscriptionPlan,
        roleName = roleName,
        permissions = if (roleName.equals("Owner", ignoreCase = true)) {
            setOf("*")
        } else {
            // Demonstrates backend-driven permission filtering when switching to non-owner role
            setOf(
                "dashboard.view",
                "products.*",
                "inventory.*",
                "pos.*",
                "sales.*",
                "purchases.*",
                "customers.*",
                "suppliers.*",
                "reports.view",
                "notifications.view",
                "profile.view",
            )
        },
    )

    private fun CachedBranchEntity.toDomain(): BranchSummary = BranchSummary(
        id = id,
        businessId = businessId,
        name = name,
        code = code,
        city = city,
        isDefault = isDefault,
    )
}
