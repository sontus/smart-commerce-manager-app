package com.example.feature.business

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.ApiError
import com.example.core.common.AppLanguage
import com.example.core.common.AppResult
import com.example.core.common.ThemeMode
import com.example.core.database.CachedBranchEntity
import com.example.core.database.CachedTenantRecordEntity
import com.example.core.database.SmartCommerceDatabase
import com.example.core.database.TenantCacheCleaner
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.network.ApiConfig
import com.example.core.network.ApiHeaders
import com.example.core.network.HttpErrorMapper
import com.example.core.network.SafeApiExecutor
import com.example.core.network.SanctumAuthInterceptor
import com.example.core.network.StandardHeadersInterceptor
import com.example.core.network.TenantContextInterceptor
import com.example.core.network.TenantContextProvider
import com.example.core.security.SecureTokenStorage
import com.example.core.security.SessionExpiryBus
import com.example.feature.business.data.BusinessRbacRepositoryImpl
import com.example.feature.business.data.BusinessRepositoryImpl
import com.example.feature.business.data.remote.BusinessApiService
import com.example.feature.business.domain.CreateInvitationInput
import com.example.feature.business.domain.UpdateMemberInput
import com.example.feature.business.domain.UpsertRoleInput
import com.example.navigation.BusinessSelectionGuardScreen
import com.example.ui.theme.SmartCommerceTheme
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BusinessTenantAndRbacTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var database: SmartCommerceDatabase
    private lateinit var tenantContext: TenantContextProvider
    private lateinit var tokenStorage: FakeTokenStorage
    private lateinit var prefsRepo: FakePrefsRepo
    private lateinit var apiConfig: ApiConfig
    private lateinit var businessRepo: BusinessRepositoryImpl
    private lateinit var rbacRepo: BusinessRbacRepositoryImpl

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()

        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SmartCommerceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tenantContext = TenantContextProvider()
        tokenStorage = FakeTokenStorage().apply { runBlocking { saveToken("sanctum_step04_token") } }
        prefsRepo = FakePrefsRepo()

        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val safeApiExecutor = SafeApiExecutor(
            errorMapper = HttpErrorMapper(moshi),
            sessionExpiryBus = SessionExpiryBus(),
        )
        apiConfig = ApiConfig(baseUrl = "https://daydream-vendor-pacify.ngrok-free.dev/api/v1/")

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .addInterceptor(StandardHeadersInterceptor(tenantContext))
            .addInterceptor(SanctumAuthInterceptor(tokenStorage))
            .addInterceptor(TenantContextInterceptor(tenantContext))
            .build()

        val apiService = Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(BusinessApiService::class.java)

        businessRepo = BusinessRepositoryImpl(
            businessCacheDao = database.businessCacheDao(),
            tenantCacheCleaner = TenantCacheCleaner(database),
            preferencesRepository = prefsRepo,
            tenantContextProvider = tenantContext,
            apiConfig = apiConfig,
            businessApiService = apiService,
            safeApiExecutor = safeApiExecutor,
        )

        rbacRepo = BusinessRbacRepositoryImpl(
            businessApiService = apiService,
            businessRepository = businessRepo,
            tenantContextProvider = tenantContext,
            apiConfig = apiConfig,
            safeApiExecutor = safeApiExecutor,
        )
    }

    @After
    fun tearDown() {
        database.close()
        server.shutdown()
    }

    @Test
    fun `switchBusiness aborts cleanly on 403 without wiping current tenant state or sending stale X-Business-ID`() = runBlocking {
        val requests = mutableListOf<RecordedRequest>()
        tenantContext.updateTenant("101", "11")
        database.tenantRecordCacheDao().upsertRecords(
            listOf(CachedTenantRecordEntity("101", "products", "sku_1", "{}", 10L)),
        )

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests += request
                return MockResponse()
                    .setResponseCode(403)
                    .setBody("""{"message":"Access denied for target business."}""")
            }
        }

        val result = businessRepo.switchBusiness("999")
        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).error is ApiError.Forbidden)

        // Current tenant and cache must remain intact
        assertEquals("101", tenantContext.current().businessId)
        assertEquals(1, database.tenantRecordCacheDao().observeRecords("101", "products").first().size)

        // POST /businesses/999/switch must omit X-Business-ID per Postman contract
        val switchReq = requests.first { it.path == "/api/v1/businesses/999/switch" }
        assertNull(switchReq.getHeader(ApiHeaders.BUSINESS_ID))
        assertEquals("Bearer sanctum_step04_token", switchReq.getHeader(ApiHeaders.AUTHORIZATION))
    }

    @Test
    fun `refreshPermissionsSummary never grants wildcard for non-owner with empty permissions`() = runBlocking {
        tenantContext.updateTenant("101", "11")
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                MockResponse()
                    .setResponseCode(200)
                    .setBody("""{"data":{"role":"Cashier","is_owner":false,"permissions":[]}}""")
        }

        val result = businessRepo.refreshPermissionsSummary()
        assertTrue(result is AppResult.Success)
        assertFalse(businessRepo.activePermissionsFlow.value.contains("*"))
        assertTrue(businessRepo.activePermissionsFlow.value.isEmpty())
        assertEquals("Cashier", businessRepo.activeRoleFlow.value)
    }

    @Test
    fun `switchBranch blocks selecting a branch that does not belong to active business`() = runBlocking {
        tenantContext.updateTenant("101", "11")
        database.businessCacheDao().upsertBranches(
            listOf(
                CachedBranchEntity("11", "101", "Main", "M-1", "Dhaka", "", "", "active", true, 1L),
                CachedBranchEntity("99", "202", "Other Biz Branch", "O-9", "Sylhet", "", "", "active", true, 1L),
            ),
        )

        val blocked = businessRepo.switchBranch("99")
        assertTrue(blocked is AppResult.Error)
        assertTrue((blocked as AppResult.Error).error is ApiError.Forbidden)
        assertEquals("11", tenantContext.current().branchId)

        val allowedAll = businessRepo.switchBranch(null)
        assertTrue(allowedAll is AppResult.Success)
        assertNull(tenantContext.current().branchId)
    }

    @Test
    fun `all 13 RBAC members, invitations, and roles endpoints honor exact paths and headers`() = runBlocking {
        tenantContext.updateTenant("101", "11")
        val recorded = mutableListOf<RecordedRequest>()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                recorded += request
                return when ("${request.method} ${request.path}") {
                    "GET /api/v1/business/members" -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":5,"user":{"id":20,"name":"Sadia Rahman","email":"sadia@biz.bd"},"role":{"id":2,"name":"Manager"},"status":"active","branch_ids":[11]}]}""",
                    )
                    "PUT /api/v1/business/members/5" -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":5,"name":"Sadia Rahman","email":"sadia@biz.bd","role_id":3,"role_name":"Accountant","status":"active"}}""",
                    )
                    "DELETE /api/v1/business/members/5/role" -> MockResponse().setResponseCode(200).setBody("""{"message":"Role cleared"}""")
                    "DELETE /api/v1/business/members/5" -> MockResponse().setResponseCode(200).setBody("""{"message":"Member removed"}""")
                    "GET /api/v1/business/invitations" -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":8,"email":"newstaff@biz.bd","role":{"id":2,"name":"Manager"},"status":"pending"}]}""",
                    )
                    "POST /api/v1/business/invitations" -> MockResponse().setResponseCode(201).setBody(
                        """{"data":{"id":9,"email":"cashier@biz.bd","role_id":3,"status":"pending"}}""",
                    )
                    "DELETE /api/v1/business/invitations/9" -> MockResponse().setResponseCode(200).setBody("""{"message":"Cancelled"}""")
                    "POST /api/v1/business/invitations/accept" -> MockResponse().setResponseCode(200).setBody("""{"message":"Joined business"}""")
                    "GET /api/v1/businesses" -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":101,"name":"Dhaka Mart","business_type":"retail","currency":"BDT","role":"Owner"}]}""",
                    )
                    "GET /api/v1/business/branches" -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                    "GET /api/v1/business/permissions/summary" -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"role":"Owner","is_owner":true,"permissions":["*"]}}""",
                    )
                    "GET /api/v1/business/roles" -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":2,"name":"Manager","permissions":["products.view","pos.access"],"members_count":2}]}""",
                    )
                    "POST /api/v1/business/roles/sync-templates" -> MockResponse().setResponseCode(200).setBody("""{"message":"Synced"}""")
                    "POST /api/v1/business/roles" -> MockResponse().setResponseCode(201).setBody(
                        """{"data":{"id":4,"name":"Auditor","permissions":["reports.view"]}}""",
                    )
                    "PUT /api/v1/business/roles/4" -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":4,"name":"Senior Auditor","permissions":["reports.view","accounting.view"]}}""",
                    )
                    "DELETE /api/v1/business/roles/4" -> MockResponse().setResponseCode(200).setBody("""{"message":"Deleted"}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val members = rbacRepo.fetchMembers()
        assertTrue(members is AppResult.Success && members.data.first().name == "Sadia Rahman")
        assertTrue(rbacRepo.updateMember("5", UpdateMemberInput(3L, "active", listOf(11L))) is AppResult.Success)
        assertTrue(rbacRepo.removeMemberRole("5") is AppResult.Success)
        assertTrue(rbacRepo.removeMember("5") is AppResult.Success)

        val invites = rbacRepo.fetchInvitations()
        assertTrue(invites is AppResult.Success && invites.data.first().email == "newstaff@biz.bd")
        assertTrue(rbacRepo.createInvitation(CreateInvitationInput("cashier@biz.bd", 3L)) is AppResult.Success)
        assertTrue(rbacRepo.cancelInvitation("9") is AppResult.Success)
        assertTrue(rbacRepo.acceptInvitation("valid_invite_tok_123") is AppResult.Success)

        val roles = rbacRepo.fetchRoles()
        assertTrue(roles is AppResult.Success && roles.data.first().name == "Manager")
        assertTrue(rbacRepo.syncRoleTemplates() is AppResult.Success)
        assertTrue(rbacRepo.createRole(UpsertRoleInput("Auditor", listOf("reports.view"))) is AppResult.Success)
        assertTrue(rbacRepo.updateRole("4", UpsertRoleInput("Senior Auditor", listOf("reports.view", "accounting.view"))) is AppResult.Success)
        assertTrue(rbacRepo.deleteRole("4") is AppResult.Success)

        // Verify /business/invitations/accept omitted X-Business-ID, while /business/members included X-Business-ID: 101
        val acceptReq = recorded.first { it.path == "/api/v1/business/invitations/accept" }
        assertNull(acceptReq.getHeader(ApiHeaders.BUSINESS_ID))

        val membersReq = recorded.first { it.path == "/api/v1/business/members" }
        assertEquals("101", membersReq.getHeader(ApiHeaders.BUSINESS_ID))
    }

    @Test
    fun `business selection guard screen supports accepting an invitation token`() {
        var submittedToken: String? = null
        composeRule.setContent {
            SmartCommerceTheme {
                BusinessSelectionGuardScreen(
                    businesses = emptyList(),
                    onSelectBusiness = {},
                    onSignOut = {},
                    onAcceptInvitation = { submittedToken = it },
                )
            }
        }

        composeRule.onNodeWithTag("guard_accept_invite_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("accept_invitation_token_input").performTextInput("inv_tok_987")
        composeRule.onNodeWithTag("accept_invitation_submit_button").performClick()
        composeRule.waitForIdle()

        assertEquals("inv_tok_987", submittedToken)
    }

    private class FakeTokenStorage : SecureTokenStorage {
        private var token: String? = null
        private val hasToken = MutableStateFlow(false)
        override val hasTokenFlow: Flow<Boolean> = hasToken
        override suspend fun saveToken(token: String) {
            this.token = token
            hasToken.value = true
        }
        override suspend fun getToken(): String? = token
        override fun getTokenBlocking(): String? = token
        override suspend fun clearToken() {
            token = null
            hasToken.value = false
        }
    }

    private class FakePrefsRepo : AppPreferencesRepository {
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
}
