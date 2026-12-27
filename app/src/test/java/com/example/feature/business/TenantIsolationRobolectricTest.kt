package com.example.feature.business

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppLanguage
import com.example.core.common.ThemeMode
import com.example.core.database.CachedTenantRecordEntity
import com.example.core.database.SmartCommerceDatabase
import com.example.core.database.TenantCacheCleaner
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.network.ApiConfig
import com.example.core.network.HttpErrorMapper
import com.example.core.network.SafeApiExecutor
import com.example.core.network.TenantContextProvider
import com.example.core.security.SessionExpiryBus
import com.example.feature.business.data.BusinessRepositoryImpl
import com.example.feature.business.data.remote.AcceptInvitationRequestDto
import com.example.feature.business.data.remote.BusinessApiService
import com.example.feature.business.data.remote.CreateBusinessRequestDto
import com.example.feature.business.data.remote.CreateInvitationRequestDto
import com.example.feature.business.data.remote.UpdateBusinessRequestDto
import com.example.feature.business.data.remote.UpdateMemberRequestDto
import com.example.feature.business.data.remote.UpsertBranchRequestDto
import com.example.feature.business.data.remote.UpsertRoleRequestDto
import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TenantIsolationRobolectricTest {

    private lateinit var database: SmartCommerceDatabase
    private lateinit var tenantContext: TenantContextProvider
    private lateinit var fakePrefs: InMemoryPreferencesRepository
    private lateinit var repository: BusinessRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SmartCommerceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tenantContext = TenantContextProvider()
        fakePrefs = InMemoryPreferencesRepository()
        repository = BusinessRepositoryImpl(
            businessCacheDao = database.businessCacheDao(),
            tenantCacheCleaner = TenantCacheCleaner(database),
            preferencesRepository = fakePrefs,
            tenantContextProvider = tenantContext,
            apiConfig = ApiConfig(baseUrl = ""),
            businessApiService = UnconfiguredBusinessApiStub(),
            safeApiExecutor = SafeApiExecutor(
                errorMapper = HttpErrorMapper(Moshi.Builder().build()),
                sessionExpiryBus = SessionExpiryBus(),
            ),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `switching active business atomically clears previous business cached records and updates X-Business-ID`() = runBlocking {
        repository.seedPrototypeWorkspacesForUiInspection()

        // Confirm initial business is active
        assertEquals("proto_biz_retail_01", tenantContext.current().businessId)
        assertEquals("proto_br_dhk_gulshan", tenantContext.current().branchId)

        // Store operational read-cache record belonging to Business 1
        database.tenantRecordCacheDao().upsertRecords(
            listOf(
                CachedTenantRecordEntity(
                    businessId = "proto_biz_retail_01",
                    recordType = "product_catalog",
                    recordKey = "sku_1001",
                    payloadJson = """{"name":"Rice 5kg"}""",
                    cachedAtEpochMs = 1_000L,
                ),
            ),
        )
        assertEquals(
            1,
            database.tenantRecordCacheDao().observeRecords("proto_biz_retail_01", "product_catalog").first().size,
        )

        // Switch to Business 2 -> must atomically purge operational cache and update tenant headers
        repository.switchBusiness("proto_biz_wholesale_02")

        assertEquals("proto_biz_wholesale_02", tenantContext.current().businessId)
        assertEquals("proto_br_ctg_agrabad", tenantContext.current().branchId)
        assertTrue(
            "Previous business operational cache must be completely wiped on switch",
            database.tenantRecordCacheDao().observeRecords("proto_biz_retail_01", "product_catalog").first().isEmpty(),
        )
    }

    private class InMemoryPreferencesRepository : AppPreferencesRepository {
        private val state = MutableStateFlow(AppPreferences())
        override val preferencesFlow: Flow<AppPreferences> = state
        override suspend fun setLanguage(language: AppLanguage) { state.value = state.value.copy(language = language) }
        override suspend fun setThemeMode(themeMode: ThemeMode) { state.value = state.value.copy(themeMode = themeMode) }
        override suspend fun setActiveBusinessAndBranch(businessId: String?, branchId: String?) {
            state.value = state.value.copy(activeBusinessId = businessId, activeBranchId = branchId)
        }
        override suspend fun setPendingFcmToken(token: String?) {
            state.value = state.value.copy(pendingFcmToken = token)
        }
        override suspend fun clearTenantSelection() {
            state.value = state.value.copy(activeBusinessId = null, activeBranchId = null)
        }
    }

    private class UnconfiguredBusinessApiStub : BusinessApiService {
        override suspend fun getBusinesses(): Map<String, Any?> = emptyMap()
        override suspend fun createBusiness(request: CreateBusinessRequestDto): Map<String, Any?> = emptyMap()
        override suspend fun switchBusiness(businessId: String): Map<String, Any?> = emptyMap()
        override suspend fun acceptInvitation(request: AcceptInvitationRequestDto): Map<String, Any?> = emptyMap()
        override suspend fun getCurrentBusiness(): Map<String, Any?> = emptyMap()
        override suspend fun updateCurrentBusiness(request: UpdateBusinessRequestDto): Map<String, Any?> = emptyMap()
        override suspend fun getPermissionsSummary(): Map<String, Any?> = emptyMap()
        override suspend fun getInvitations(): Map<String, Any?> = emptyMap()
        override suspend fun createInvitation(request: CreateInvitationRequestDto): Map<String, Any?> = emptyMap()
        override suspend fun deleteInvitation(invitationId: String): Map<String, Any?> = emptyMap()
        override suspend fun getMembers(): Map<String, Any?> = emptyMap()
        override suspend fun updateMember(memberId: String, request: UpdateMemberRequestDto): Map<String, Any?> = emptyMap()
        override suspend fun removeMemberRole(memberId: String): Map<String, Any?> = emptyMap()
        override suspend fun removeMember(memberId: String): Map<String, Any?> = emptyMap()
        override suspend fun getRoles(): Map<String, Any?> = emptyMap()
        override suspend fun syncRoleTemplates(): Map<String, Any?> = emptyMap()
        override suspend fun createRole(request: UpsertRoleRequestDto): Map<String, Any?> = emptyMap()
        override suspend fun updateRole(roleId: String, request: UpsertRoleRequestDto): Map<String, Any?> = emptyMap()
        override suspend fun deleteRole(roleId: String): Map<String, Any?> = emptyMap()
        override suspend fun getBranches(): Map<String, Any?> = emptyMap()
        override suspend fun createBranch(request: UpsertBranchRequestDto): Map<String, Any?> = emptyMap()
        override suspend fun updateBranch(branchId: String, request: UpsertBranchRequestDto): Map<String, Any?> = emptyMap()
    }
}
