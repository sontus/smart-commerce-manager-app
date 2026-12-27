package com.example.feature.business.data

import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.database.BusinessCacheDao
import com.example.core.database.CachedBranchEntity
import com.example.core.database.CachedBusinessEntity
import com.example.core.database.TenantCacheCleaner
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.network.ApiConfig
import com.example.core.network.LaravelJson
import com.example.core.network.SafeApiExecutor
import com.example.core.network.TenantContextProvider
import com.example.feature.business.data.remote.BusinessApiService
import com.example.feature.business.data.remote.CreateBusinessRequestDto
import com.example.feature.business.data.remote.UpdateBusinessRequestDto
import com.example.feature.business.data.remote.UpsertBranchRequestDto
import com.example.feature.business.domain.BranchSummary
import com.example.feature.business.domain.BusinessDetails
import com.example.feature.business.domain.BusinessRepository
import com.example.feature.business.domain.BusinessSummary
import com.example.feature.business.domain.CreateBusinessInput
import com.example.feature.business.domain.UpdateBusinessInput
import com.example.feature.business.domain.UpsertBranchInput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BusinessRepositoryImpl @Inject constructor(
    private val businessCacheDao: BusinessCacheDao,
    private val tenantCacheCleaner: TenantCacheCleaner,
    private val preferencesRepository: AppPreferencesRepository,
    private val tenantContextProvider: TenantContextProvider,
    private val apiConfig: ApiConfig,
    private val businessApiService: BusinessApiService,
    private val safeApiExecutor: SafeApiExecutor,
) : BusinessRepository {

    private val switchMutex = Mutex()

    private val _activePermissions = MutableStateFlow<Set<String>>(emptySet())
    override val activePermissionsFlow: StateFlow<Set<String>> = _activePermissions.asStateFlow()

    private val _activeRole = MutableStateFlow<String?>(null)
    override val activeRoleFlow: StateFlow<String?> = _activeRole.asStateFlow()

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

        val response = safeApiExecutor.execute { businessApiService.getBusinesses() }
        return when (response) {
            is AppResult.Error -> response
            is AppResult.Success -> {
                val now = System.currentTimeMillis()
                val rawList = LaravelJson.unwrapDataList(response.data)
                val entities = rawList.mapNotNull { item -> parseBusinessEntity(item, now) }

                businessCacheDao.clearBusinesses()
                if (entities.isNotEmpty()) {
                    businessCacheDao.upsertBusinesses(entities)
                }

                val prefs = preferencesRepository.preferencesFlow.first()
                val currentSelection = prefs.activeBusinessId?.takeIf { id -> entities.any { it.id == id } }
                    ?: entities.firstOrNull()?.id

                if (currentSelection != null) {
                    tenantContextProvider.updateTenant(
                        businessId = currentSelection,
                        branchId = prefs.activeBranchId,
                    )
                    preferencesRepository.setActiveBusinessAndBranch(
                        businessId = currentSelection,
                        branchId = prefs.activeBranchId,
                    )
                    refreshBranches()
                    refreshPermissionsSummary()
                }
                AppResult.Success(entities.map { it.toDomain() })
            }
        }
    }

    override suspend fun switchBusiness(businessId: String): AppResult<Unit> = switchMutex.withLock {
        val trimmedId = businessId.trim()
        if (trimmedId.isBlank()) {
            return@withLock AppResult.Error(ApiError.Validation("Invalid business identifier."))
        }

        val currentBusinessId = tenantContextProvider.current().businessId
        val isPrototypeBusiness = trimmedId.startsWith("proto_")

        if (!isPrototypeBusiness && apiConfig.isConfigured) {
            val serverSwitch = safeApiExecutor.execute {
                businessApiService.switchBusiness(trimmedId)
            }
            if (serverSwitch is AppResult.Error) {
                return@withLock serverSwitch
            }
        }

        if (currentBusinessId != trimmedId) {
            // Mandatory cross-tenant isolation: immediately clear previous permissions & operational caches
            _activePermissions.value = emptySet()
            _activeRole.value = null
            tenantCacheCleaner.clearBusinessScopedOperationalData()
        }

        tenantContextProvider.updateTenant(businessId = trimmedId, branchId = null)

        if (!isPrototypeBusiness && apiConfig.isConfigured) {
            refreshBranches()
            refreshPermissionsSummary()
        }

        val branches = businessCacheDao.observeBranchesForBusiness(trimmedId).first()
        val defaultBranchId = branches.firstOrNull { it.isDefault }?.id ?: branches.firstOrNull()?.id

        tenantContextProvider.updateTenant(businessId = trimmedId, branchId = defaultBranchId)
        preferencesRepository.setActiveBusinessAndBranch(
            businessId = trimmedId,
            branchId = defaultBranchId,
        )
        AppResult.Success(Unit)
    }

    override suspend fun switchBranch(branchId: String?): AppResult<Unit> {
        val activeBusinessId = tenantContextProvider.current().businessId
            ?: preferencesRepository.preferencesFlow.first().activeBusinessId
            ?: return AppResult.Error(ApiError.Validation("No active business selected."))

        val normalizedBranchId = branchId?.trim()?.takeIf { it.isNotEmpty() }
        if (normalizedBranchId != null) {
            val knownBranches = businessCacheDao.observeBranchesForBusiness(activeBusinessId).first()
            if (knownBranches.isNotEmpty() && knownBranches.none { it.id == normalizedBranchId }) {
                return AppResult.Error(
                    ApiError.Forbidden("Selected branch does not belong to the active business."),
                )
            }
        }

        tenantContextProvider.updateTenant(businessId = activeBusinessId, branchId = normalizedBranchId)
        preferencesRepository.setActiveBusinessAndBranch(
            businessId = activeBusinessId,
            branchId = normalizedBranchId,
        )
        return AppResult.Success(Unit)
    }

    override suspend fun fetchCurrentBusinessDetails(): AppResult<BusinessDetails> {
        val activeId = tenantContextProvider.current().businessId
            ?: preferencesRepository.preferencesFlow.first().activeBusinessId
        if (activeId?.startsWith("proto_") == true || !apiConfig.isConfigured) {
            val cached = businessCacheDao.observeBusinesses().first().firstOrNull { it.id == activeId }
                ?: return AppResult.Error(ApiError.NotFound("Active business not found."))
            return AppResult.Success(
                BusinessDetails(
                    id = cached.id,
                    name = cached.name,
                    legalName = cached.name,
                    businessType = cached.businessType,
                    phone = "+880 1700-000000",
                    email = "ops@smartcommerce.local",
                    countryCode = "BD",
                    currency = cached.currencyCode,
                    timezone = "Asia/Dhaka",
                    taxNumber = "BIN-PREVIEW-01",
                    address = "Gulshan Avenue, Dhaka",
                    roleName = cached.roleName,
                    subscriptionPlan = cached.subscriptionPlan,
                ),
            )
        }

        return when (val result = safeApiExecutor.execute { businessApiService.getCurrentBusiness() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                val nestedBusiness = LaravelJson.asMap(map["business"]) ?: map
                AppResult.Success(parseBusinessDetails(nestedBusiness, activeId.orEmpty()))
            }
        }
    }

    override suspend fun createBusiness(input: CreateBusinessInput): AppResult<BusinessSummary> {
        if (!apiConfig.isConfigured) {
            return AppResult.Error(ApiError.BackendNotConfigured())
        }
        val result = safeApiExecutor.execute {
            businessApiService.createBusiness(
                CreateBusinessRequestDto(
                    name = input.name.trim(),
                    businessType = input.businessType.trim(),
                    countryCode = input.countryCode.trim(),
                    currency = input.currency.trim(),
                    timezone = input.timezone.trim(),
                    branchName = input.branchName.trim().ifEmpty { "Main Branch" },
                ),
            )
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val now = System.currentTimeMillis()
                val map = LaravelJson.unwrapDataMap(result.data)
                val entity = parseBusinessEntity(LaravelJson.asMap(map["business"]) ?: map, now)
                    ?: CachedBusinessEntity(
                        id = "biz_$now",
                        name = input.name.trim(),
                        businessType = input.businessType.trim(),
                        currencyCode = input.currency.trim(),
                        subscriptionPlan = "Standard",
                        roleName = "Owner",
                        cachedAtEpochMs = now,
                    )
                businessCacheDao.upsertBusinesses(listOf(entity))
                switchBusiness(entity.id)
                AppResult.Success(entity.toDomain())
            }
        }
    }

    override suspend fun updateCurrentBusiness(input: UpdateBusinessInput): AppResult<BusinessDetails> {
        if (!apiConfig.isConfigured) {
            return AppResult.Error(ApiError.BackendNotConfigured())
        }
        val result = safeApiExecutor.execute {
            businessApiService.updateCurrentBusiness(
                UpdateBusinessRequestDto(
                    name = input.name.trim(),
                    legalName = input.legalName.trim().ifEmpty { null },
                    businessType = input.businessType.trim(),
                    phone = input.phone.trim().ifEmpty { null },
                    email = input.email.trim().ifEmpty { null },
                    countryCode = input.countryCode.trim(),
                    currency = input.currency.trim(),
                    timezone = input.timezone.trim(),
                    taxNumber = input.taxNumber.trim().ifEmpty { null },
                    address = input.address.trim().ifEmpty { null },
                ),
            )
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val activeId = tenantContextProvider.current().businessId.orEmpty()
                val map = LaravelJson.unwrapDataMap(result.data)
                val details = parseBusinessDetails(LaravelJson.asMap(map["business"]) ?: map, activeId)
                val existing = businessCacheDao.observeBusinesses().first().firstOrNull { it.id == details.id }
                businessCacheDao.upsertBusinesses(
                    listOf(
                        CachedBusinessEntity(
                            id = details.id,
                            name = details.name,
                            businessType = details.businessType,
                            currencyCode = details.currency,
                            subscriptionPlan = existing?.subscriptionPlan ?: details.subscriptionPlan,
                            roleName = existing?.roleName ?: details.roleName,
                            cachedAtEpochMs = System.currentTimeMillis(),
                        ),
                    ),
                )
                AppResult.Success(details)
            }
        }
    }

    override suspend fun refreshBranches(): AppResult<List<BranchSummary>> {
        val activeBusinessId = tenantContextProvider.current().businessId
            ?: preferencesRepository.preferencesFlow.first().activeBusinessId
            ?: return AppResult.Error(ApiError.Validation("No active business selected."))

        if (activeBusinessId.startsWith("proto_") || !apiConfig.isConfigured) {
            val cached = businessCacheDao.observeBranchesForBusiness(activeBusinessId).first()
            return AppResult.Success(cached.map { it.toDomain() })
        }

        return when (val result = safeApiExecutor.execute { businessApiService.getBranches() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val now = System.currentTimeMillis()
                val entities = LaravelJson.unwrapDataList(result.data).mapNotNull { item ->
                    parseBranchEntity(item, activeBusinessId, now)
                }
                businessCacheDao.clearBranchesForBusiness(activeBusinessId)
                if (entities.isNotEmpty()) {
                    businessCacheDao.upsertBranches(entities)
                }
                AppResult.Success(entities.map { it.toDomain() })
            }
        }
    }

    override suspend fun createBranch(input: UpsertBranchInput): AppResult<BranchSummary> {
        val activeBusinessId = tenantContextProvider.current().businessId
            ?: preferencesRepository.preferencesFlow.first().activeBusinessId
            ?: return AppResult.Error(ApiError.Validation("No active business selected."))

        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())

        val result = safeApiExecutor.execute {
            businessApiService.createBranch(
                UpsertBranchRequestDto(
                    name = input.name.trim(),
                    code = input.code.trim(),
                    phone = input.phone.trim().ifEmpty { null },
                    address = input.address.trim().ifEmpty { null },
                    status = input.status.trim().ifEmpty { "active" },
                ),
            )
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val now = System.currentTimeMillis()
                val map = LaravelJson.unwrapDataMap(result.data)
                val entity = parseBranchEntity(LaravelJson.asMap(map["branch"]) ?: map, activeBusinessId, now)
                    ?: CachedBranchEntity(
                        id = "br_$now",
                        businessId = activeBusinessId,
                        name = input.name.trim(),
                        code = input.code.trim(),
                        city = input.address.trim(),
                        phone = input.phone.trim(),
                        address = input.address.trim(),
                        status = input.status,
                        isDefault = false,
                        cachedAtEpochMs = now,
                    )
                businessCacheDao.upsertBranches(listOf(entity))
                AppResult.Success(entity.toDomain())
            }
        }
    }

    override suspend fun updateBranch(branchId: String, input: UpsertBranchInput): AppResult<BranchSummary> {
        val activeBusinessId = tenantContextProvider.current().businessId
            ?: preferencesRepository.preferencesFlow.first().activeBusinessId
            ?: return AppResult.Error(ApiError.Validation("No active business selected."))

        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())

        val result = safeApiExecutor.execute {
            businessApiService.updateBranch(
                branchId = branchId,
                request = UpsertBranchRequestDto(
                    name = input.name.trim(),
                    code = input.code.trim(),
                    phone = input.phone.trim().ifEmpty { null },
                    address = input.address.trim().ifEmpty { null },
                    status = input.status.trim().ifEmpty { "active" },
                ),
            )
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val now = System.currentTimeMillis()
                val map = LaravelJson.unwrapDataMap(result.data)
                val entity = parseBranchEntity(LaravelJson.asMap(map["branch"]) ?: map, activeBusinessId, now)
                    ?: CachedBranchEntity(
                        id = branchId,
                        businessId = activeBusinessId,
                        name = input.name.trim(),
                        code = input.code.trim(),
                        city = input.address.trim(),
                        phone = input.phone.trim(),
                        address = input.address.trim(),
                        status = input.status,
                        isDefault = false,
                        cachedAtEpochMs = now,
                    )
                businessCacheDao.upsertBranches(listOf(entity))
                AppResult.Success(entity.toDomain())
            }
        }
    }

    override suspend fun refreshPermissionsSummary(): AppResult<Set<String>> {
        if (!apiConfig.isConfigured) return AppResult.Success(_activePermissions.value)
        return when (val result = safeApiExecutor.execute { businessApiService.getPermissionsSummary() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val data = LaravelJson.unwrapDataMap(result.data)
                val roleObj = LaravelJson.asMap(data["role"])
                val roleName = LaravelJson.stringOf(roleObj, "name", "display_name")
                    ?: LaravelJson.stringOf(data, "role_name", "role")
                val isOwner = LaravelJson.boolOf(data, "is_owner", "is_super_admin", "all_permissions") == true ||
                    roleName.equals("Owner", ignoreCase = true) ||
                    roleName.equals("Super Admin", ignoreCase = true)

                val directList = LaravelJson.stringListOf(data, "permissions", "effective_permissions", "granted")
                val nestedList = LaravelJson.asMap(data["permissions"])?.keys?.toList().orEmpty()
                val combined = buildSet {
                    if (isOwner) add("*")
                    addAll(directList)
                    addAll(nestedList)
                }
                _activeRole.value = roleName
                _activePermissions.value = combined
                AppResult.Success(_activePermissions.value)
            }
        }
    }

    override suspend fun seedPrototypeWorkspacesForUiInspection() {
        val now = System.currentTimeMillis()
        val prototypeBusinesses = listOf(
            CachedBusinessEntity(
                id = "proto_biz_retail_01",
                name = "Dhaka Smart Mart (Preview)",
                businessType = "Retail & Grocery",
                currencyCode = "BDT",
                subscriptionPlan = "Business Pro",
                roleName = "Owner",
                cachedAtEpochMs = now,
            ),
            CachedBusinessEntity(
                id = "proto_biz_wholesale_02",
                name = "Chattogram Trading Hub (Preview)",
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
                phone = "+880 1711-000101",
                address = "Road 71, Gulshan-2, Dhaka",
                status = "active",
                isDefault = true,
                cachedAtEpochMs = now,
            ),
            CachedBranchEntity(
                id = "proto_br_dhk_dhanmondi",
                businessId = "proto_biz_retail_01",
                name = "Dhanmondi Outlet",
                code = "DHK-02",
                city = "Dhaka",
                phone = "+880 1711-000102",
                address = "Satmasjid Road, Dhanmondi, Dhaka",
                status = "active",
                isDefault = false,
                cachedAtEpochMs = now,
            ),
            CachedBranchEntity(
                id = "proto_br_ctg_agrabad",
                businessId = "proto_biz_wholesale_02",
                name = "Agrabad Depot",
                code = "CTG-01",
                city = "Chattogram",
                phone = "+880 1811-000201",
                address = "Agrabad Commercial Area, Chattogram",
                status = "active",
                isDefault = true,
                cachedAtEpochMs = now,
            ),
            CachedBranchEntity(
                id = "proto_br_ctg_nasirabad",
                businessId = "proto_biz_wholesale_02",
                name = "Nasirabad Warehouse",
                code = "CTG-02",
                city = "Chattogram",
                phone = "+880 1811-000202",
                address = "CDA Avenue, Nasirabad, Chattogram",
                status = "active",
                isDefault = false,
                cachedAtEpochMs = now,
            ),
        )

        businessCacheDao.upsertBusinesses(prototypeBusinesses)
        businessCacheDao.upsertBranches(prototypeBranches)
        _activePermissions.value = setOf("*")
        _activeRole.value = "Owner"
        switchBusiness("proto_biz_retail_01")
    }

    override suspend fun clearAllTenantCaches() {
        tenantCacheCleaner.clearAllOnLogout()
        tenantContextProvider.clearTenant()
        preferencesRepository.clearTenantSelection()
        _activePermissions.value = emptySet()
        _activeRole.value = null
    }

    private fun parseBusinessEntity(map: Map<String, Any?>, now: Long): CachedBusinessEntity? {
        val id = LaravelJson.stringOf(map, "id", "business_id") ?: return null
        val name = LaravelJson.stringOf(map, "name", "business_name") ?: "Business #$id"
        val businessType = LaravelJson.stringOf(map, "business_type", "type") ?: "Retail"
        val currency = LaravelJson.stringOf(map, "currency", "currency_code") ?: "BDT"
        val subscriptionObj = LaravelJson.asMap(map["subscription"])
        val planObj = LaravelJson.asMap(subscriptionObj?.get("plan")) ?: LaravelJson.asMap(map["plan"])
        val planName = LaravelJson.stringOf(planObj, "name", "title")
            ?: LaravelJson.stringOf(map, "subscription_plan", "plan_name")
            ?: "Standard"
        val pivotObj = LaravelJson.asMap(map["pivot"])
        val roleObj = LaravelJson.asMap(map["role"])
        val roleName = LaravelJson.stringOf(roleObj, "name", "display_name")
            ?: LaravelJson.stringOf(map, "role_name", "role")
            ?: LaravelJson.stringOf(pivotObj, "role")
            ?: "Owner"

        return CachedBusinessEntity(
            id = id,
            name = name,
            businessType = businessType,
            currencyCode = currency,
            subscriptionPlan = planName,
            roleName = roleName,
            cachedAtEpochMs = now,
        )
    }

    private fun parseBusinessDetails(map: Map<String, Any?>, fallbackId: String): BusinessDetails =
        BusinessDetails(
            id = LaravelJson.stringOf(map, "id") ?: fallbackId,
            name = LaravelJson.stringOf(map, "name") ?: "",
            legalName = LaravelJson.stringOf(map, "legal_name") ?: "",
            businessType = LaravelJson.stringOf(map, "business_type") ?: "retail",
            phone = LaravelJson.stringOf(map, "phone") ?: "",
            email = LaravelJson.stringOf(map, "email") ?: "",
            countryCode = LaravelJson.stringOf(map, "country_code") ?: "BD",
            currency = LaravelJson.stringOf(map, "currency", "currency_code") ?: "BDT",
            timezone = LaravelJson.stringOf(map, "timezone") ?: "Asia/Dhaka",
            taxNumber = LaravelJson.stringOf(map, "tax_number") ?: "",
            address = LaravelJson.stringOf(map, "address") ?: "",
            roleName = _activeRole.value ?: LaravelJson.stringOf(map, "role_name", "role") ?: "Owner",
            subscriptionPlan = LaravelJson.stringOf(map, "subscription_plan", "plan_name") ?: "Active Plan",
        )

    private fun parseBranchEntity(
        map: Map<String, Any?>,
        businessId: String,
        now: Long,
    ): CachedBranchEntity? {
        val id = LaravelJson.stringOf(map, "id", "branch_id") ?: return null
        val name = LaravelJson.stringOf(map, "name") ?: "Branch #$id"
        val code = LaravelJson.stringOf(map, "code", "branch_code") ?: "BR-$id"
        val address = LaravelJson.stringOf(map, "address") ?: ""
        val city = LaravelJson.stringOf(map, "city") ?: address.substringBefore(",").ifBlank { "Main" }
        val phone = LaravelJson.stringOf(map, "phone") ?: ""
        val status = LaravelJson.stringOf(map, "status") ?: "active"
        val isDefault = LaravelJson.boolOf(map, "is_default", "is_primary", "is_main") ?: false

        return CachedBranchEntity(
            id = id,
            businessId = businessId,
            name = name,
            code = code,
            city = city,
            phone = phone,
            address = address,
            status = status,
            isDefault = isDefault,
            cachedAtEpochMs = now,
        )
    }

    private fun CachedBusinessEntity.toDomain(): BusinessSummary {
        val activeId = tenantContextProvider.current().businessId
        val liveGrants = _activePermissions.value
        val resolvedPermissions = when {
            id == activeId && liveGrants.isNotEmpty() -> liveGrants
            roleName.equals("Owner", ignoreCase = true) ||
                roleName.equals("Super Admin", ignoreCase = true) -> setOf("*")
            else -> setOf(
                "auth.session",
                "businesses.view",
                "branches.view",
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
        }
        return BusinessSummary(
            id = id,
            name = name,
            businessType = businessType,
            currencyCode = currencyCode,
            subscriptionPlan = subscriptionPlan,
            roleName = roleName,
            permissions = resolvedPermissions,
        )
    }

    private fun CachedBranchEntity.toDomain(): BranchSummary = BranchSummary(
        id = id,
        businessId = businessId,
        name = name,
        code = code,
        city = city,
        isDefault = isDefault,
        phone = phone,
        address = address,
        status = status,
    )
}
