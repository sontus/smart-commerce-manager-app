package com.example.feature

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.ApiError
import com.example.core.common.AppLanguage
import com.example.core.common.AppResult
import com.example.core.common.ThemeMode
import com.example.core.database.CachedTenantRecordEntity
import com.example.core.database.SmartCommerceDatabase
import com.example.core.database.TenantCacheCleaner
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.AppPreferencesRepository
import com.example.core.network.ApiConfig
import com.example.core.network.ApiHeaders
import com.example.core.network.HttpErrorMapper
import com.example.core.network.IdempotencyInterceptor
import com.example.core.network.SafeApiExecutor
import com.example.core.network.SanctumAuthInterceptor
import com.example.core.network.StandardHeadersInterceptor
import com.example.core.network.TenantContextInterceptor
import com.example.core.network.TenantContextProvider
import com.example.core.security.SecureTokenStorage
import com.example.core.security.SessionExpiryBus
import com.example.feature.auth.data.AuthRepositoryImpl
import com.example.feature.auth.data.remote.AuthApiService
import com.example.feature.auth.domain.AuthSessionState
import com.example.feature.business.data.BusinessRepositoryImpl
import com.example.feature.business.data.remote.BusinessApiService
import com.example.feature.catalog.data.remote.CatalogApiService
import com.example.feature.dashboard.data.DashboardRepositoryImpl
import com.example.feature.dashboard.data.remote.DashboardApiService
import com.example.feature.operations.data.OperationsRepository
import com.example.feature.operations.data.QuickCreateKind
import com.example.feature.operations.data.remote.OperationsApiService
import com.example.feature.pos.data.remote.PosApiService
import com.example.feature.pos.presentation.PosCartLine
import com.example.feature.pos.presentation.PosProductOption
import com.example.feature.pos.presentation.PosRepository
import com.example.feature.shell.domain.ModuleId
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
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiveApiIntegrationTest {

    private lateinit var server: MockWebServer
    private lateinit var database: SmartCommerceDatabase
    private lateinit var tenantContext: TenantContextProvider
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var prefsRepo: InMemoryPrefsRepo
    private lateinit var safeApiExecutor: SafeApiExecutor
    private lateinit var retrofit: Retrofit
    private lateinit var apiConfig: ApiConfig

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()

        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SmartCommerceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tenantContext = TenantContextProvider()
        tokenStorage = InMemoryTokenStorage()
        prefsRepo = InMemoryPrefsRepo()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        safeApiExecutor = SafeApiExecutor(
            errorMapper = HttpErrorMapper(moshi),
            sessionExpiryBus = SessionExpiryBus(),
        )

        val baseUrl = server.url("/api/v1/").toString()
        apiConfig = ApiConfig(baseUrl = "https://daydream-vendor-pacify.ngrok-free.dev/api/v1/")

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .writeTimeout(2, TimeUnit.SECONDS)
            .addInterceptor(StandardHeadersInterceptor(tenantContext))
            .addInterceptor(SanctumAuthInterceptor(tokenStorage))
            .addInterceptor(TenantContextInterceptor(tenantContext))
            .addInterceptor(IdempotencyInterceptor())
            .build()

        retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        server.shutdown()
    }

    @Test
    fun `live sanctum login hydrates businesses, branches, permissions and supports server-backed business switch`() = runBlocking {
        val requests = mutableListOf<RecordedRequest>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests += request
                return when {
                    request.path == "/api/v1/login" && request.method == "POST" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "data": {
                                "token": "sanctum_live_token_abc",
                                "user": { "id": 10, "name": "Nadia Karim", "email": "nadia@smartcommerce.dev", "role": "Owner" }
                              }
                            }
                            """.trimIndent(),
                        )
                    request.path == "/api/v1/businesses" && request.method == "GET" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "data": [
                                { "id": 101, "name": "Dhaka Retail Co", "business_type": "retail", "currency": "BDT", "role": "Owner", "subscription_plan": "Enterprise" },
                                { "id": 202, "name": "Chattogram Wholesale", "business_type": "wholesale", "currency": "BDT", "role": "Manager", "subscription_plan": "Pro" }
                              ]
                            }
                            """.trimIndent(),
                        )
                    request.path == "/api/v1/business/branches" && request.method == "GET" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "data": [
                                { "id": 11, "name": "Gulshan Flagship", "code": "GUL-01", "address": "Dhaka", "is_default": true }
                              ]
                            }
                            """.trimIndent(),
                        )
                    request.path == "/api/v1/business/permissions/summary" && request.method == "GET" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "data": {
                                "role": "Owner",
                                "permissions": ["dashboard.view", "pos.access", "products.view", "accounting.view"]
                              }
                            }
                            """.trimIndent(),
                        )
                    request.path == "/api/v1/businesses/202/switch" && request.method == "POST" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"message":"Switched"}""")
                    request.path == "/api/v1/logout" && request.method == "POST" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"message":"Logged out"}""")
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val businessRepo = BusinessRepositoryImpl(
            businessCacheDao = database.businessCacheDao(),
            tenantCacheCleaner = TenantCacheCleaner(database),
            preferencesRepository = prefsRepo,
            tenantContextProvider = tenantContext,
            apiConfig = apiConfig,
            businessApiService = retrofit.create(BusinessApiService::class.java),
            safeApiExecutor = safeApiExecutor,
        )
        val authRepo = AuthRepositoryImpl(
            tokenStorage = tokenStorage,
            businessRepository = businessRepo,
            preferencesRepository = prefsRepo,
            tenantContextProvider = tenantContext,
            apiConfig = apiConfig,
            authApiService = retrofit.create(AuthApiService::class.java),
            dashboardApiService = retrofit.create(DashboardApiService::class.java),
            safeApiExecutor = safeApiExecutor,
        )

        val loginResult = authRepo.signIn("nadia@smartcommerce.dev", "secret123")
        assertTrue(loginResult is AppResult.Success)
        assertEquals("sanctum_live_token_abc", tokenStorage.getToken())
        assertTrue(authRepo.sessionState.value is AuthSessionState.Authenticated)
        assertEquals("101", tenantContext.current().businessId)
        assertTrue(businessRepo.activePermissionsFlow.value.contains("pos.access"))

        // Verify /login never sent stale Authorization or X-Business-ID headers
        val loginReq = requests.first { it.path == "/api/v1/login" }
        assertEquals(null, loginReq.getHeader(ApiHeaders.AUTHORIZATION))
        assertEquals(null, loginReq.getHeader(ApiHeaders.BUSINESS_ID))

        // Verify GET /me current-user profile retrieval
        val profileRes = authRepo.refreshProfile()
        assertTrue(profileRes is AppResult.Success)
        assertTrue(requests.any { it.path == "/api/v1/me" && it.getHeader(ApiHeaders.AUTHORIZATION) == "Bearer sanctum_live_token_abc" })

        // Seed operational record under business 101 and switch to 202 -> must call POST /businesses/202/switch and purge cache
        database.tenantRecordCacheDao().upsertRecords(
            listOf(CachedTenantRecordEntity("101", "products", "p1", "{}", 1L)),
        )
        val switchResult = businessRepo.switchBusiness("202")
        assertTrue(switchResult is AppResult.Success)
        assertEquals("202", tenantContext.current().businessId)
        assertTrue(database.tenantRecordCacheDao().observeRecords("101", "products").first().isEmpty())
        assertTrue(requests.any { it.path == "/api/v1/businesses/202/switch" && it.method == "POST" })

        authRepo.signOut()
        assertTrue(authRepo.sessionState.value is AuthSessionState.Unauthenticated)
        assertTrue(requests.any { it.path == "/api/v1/logout" && it.method == "POST" })
    }

    @Test
    fun `401 during session restore clears encrypted token, wipes tenant cache, and flags session expiration`() = runBlocking {
        tokenStorage.saveToken("expired_sanctum_token")
        database.tenantRecordCacheDao().upsertRecords(
            listOf(CachedTenantRecordEntity("101", "products", "p1", "{}", 1L)),
        )
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return MockResponse()
                    .setResponseCode(401)
                    .setBody("""{"message":"Unauthenticated."}""")
            }
        }

        val businessRepo = BusinessRepositoryImpl(
            businessCacheDao = database.businessCacheDao(),
            tenantCacheCleaner = TenantCacheCleaner(database),
            preferencesRepository = prefsRepo,
            tenantContextProvider = tenantContext,
            apiConfig = apiConfig,
            businessApiService = retrofit.create(BusinessApiService::class.java),
            safeApiExecutor = safeApiExecutor,
        )
        val authRepo = AuthRepositoryImpl(
            tokenStorage = tokenStorage,
            businessRepository = businessRepo,
            preferencesRepository = prefsRepo,
            tenantContextProvider = tenantContext,
            apiConfig = apiConfig,
            authApiService = retrofit.create(AuthApiService::class.java),
            dashboardApiService = retrofit.create(DashboardApiService::class.java),
            safeApiExecutor = safeApiExecutor,
        )

        authRepo.restoreSession()

        assertEquals(null, tokenStorage.getToken())
        assertTrue(database.tenantRecordCacheDao().observeRecords("101", "products").first().isEmpty())
        val state = authRepo.sessionState.value as AuthSessionState.Unauthenticated
        assertTrue(state.sessionExpiredNotice)
    }

    @Test
    fun `dashboard repository degrades gracefully when optional alerts or subscription return 403`() = runBlocking {
        tokenStorage.saveToken("live_token")
        tenantContext.updateTenant("101", "11")

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when {
                    request.path?.startsWith("/api/v1/mobile/analytics/overview") == true -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"today_sales":"48500","orders_count":32,"net_profit":"12400"}}""")
                    request.path?.startsWith("/api/v1/mobile/analytics/alerts") == true -> MockResponse()
                        .setResponseCode(403)
                        .setBody("""{"message":"Forbidden"}""")
                    request.path?.startsWith("/api/v1/mobile/notifications/unread-count") == true -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"unread_count":7}}""")
                    request.path?.startsWith("/api/v1/mobile/subscription/current") == true -> MockResponse()
                        .setResponseCode(403)
                        .setBody("""{"message":"Subscription access restricted"}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val dashboardRepo = DashboardRepositoryImpl(
            dashboardApiService = retrofit.create(DashboardApiService::class.java),
            safeApiExecutor = safeApiExecutor,
            apiConfig = apiConfig,
        )

        val result = dashboardRepo.fetchDashboardSummary(branchId = "11")
        assertTrue(result is AppResult.Success)
        val summary = (result as AppResult.Success).data
        assertEquals(7, summary.unreadNotifications)
        assertTrue(summary.metrics.isNotEmpty())
        assertTrue(summary.alerts.isEmpty())
    }

    @Test
    fun `online POS checkout sends Idempotency-Key header and maps timeout to UncertainOutcome`() = runBlocking {
        tokenStorage.saveToken("live_token")
        tenantContext.updateTenant("101", "11")

        var capturedIdempotencyKey: String? = null
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when {
                    request.path == "/api/v1/pos/cart/calculate" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"totals":{"subtotal":"1000.00","tax_amount":"50.00","discount_amount":"0.00","grand_total":"1050.00"}}}""")
                    request.path == "/api/v1/pos/checkout" && capturedIdempotencyKey == null -> {
                        capturedIdempotencyKey = request.getHeader(ApiHeaders.IDEMPOTENCY_KEY)
                        MockResponse()
                            .setResponseCode(201)
                            .setBody("""{"data":{"sale_number":"POS-2026-0091"}}""")
                    }
                    else -> MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE)
                }
            }
        }

        val posRepo = PosRepository(
            posApiService = retrofit.create(PosApiService::class.java),
            safeApiExecutor = safeApiExecutor,
            apiConfig = apiConfig,
        )
        val lines = listOf(
            PosCartLine(
                product = PosProductOption("55", "Premium Tea 500g", "TEA-500", "500.00", "20"),
                quantity = 2,
            ),
        )

        val calcRes = posRepo.calculateCartServerSide("11", "1", lines)
        assertTrue(calcRes is AppResult.Success)
        assertEquals("1050.00", (calcRes as AppResult.Success).data.grandTotal)

        val checkoutRes = posRepo.checkoutOnline(
            branchId = "11",
            warehouseId = "1",
            financialAccountId = "3",
            paymentMethod = "cash",
            payableAmount = "1050.00",
            lines = lines,
        )
        assertTrue(checkoutRes is AppResult.Success)
        assertEquals("POS-2026-0091", (checkoutRes as AppResult.Success).data)
        assertNotNull("POS checkout must include Idempotency-Key header", capturedIdempotencyKey)

        // Second checkout simulates socket timeout -> must return UncertainOutcome, never silently retry
        val timeoutRes = posRepo.checkoutOnline(
            branchId = "11",
            warehouseId = "1",
            financialAccountId = "3",
            paymentMethod = "cash",
            payableAmount = "1050.00",
            lines = lines,
        )
        assertTrue(timeoutRes is AppResult.Error)
        assertTrue((timeoutRes as AppResult.Error).error is ApiError.UncertainOutcome)
    }

    @Test
    fun `operations repository wires accounting reversal, attendance punch, notification read, and customer creation`() = runBlocking {
        tokenStorage.saveToken("live_token")
        tenantContext.updateTenant("101", "11")
        val seenPaths = mutableListOf<String>()

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                seenPaths += "${request.method} ${request.path}"
                return when {
                    request.path?.startsWith("/api/v1/accounting/journals") == true && request.method == "GET" ->
                        MockResponse().setResponseCode(200).setBody(
                            """{"data":[{"id":77,"reference_no":"JRN-0077","description":"Cash Sales","total_debit":"5000","status":"posted"}]}""",
                        )
                    request.path == "/api/v1/accounting/journals/77/reverse" && request.method == "POST" ->
                        MockResponse().setResponseCode(200).setBody("""{"message":"Reversed"}""")
                    request.path == "/api/v1/attendance/check-in" && request.method == "POST" ->
                        MockResponse().setResponseCode(200).setBody("""{"message":"Checked in"}""")
                    request.path == "/api/v1/mobile/notifications/99/read" && request.method == "POST" ->
                        MockResponse().setResponseCode(200).setBody("""{"message":"Read"}""")
                    request.path == "/api/v1/customers" && request.method == "POST" ->
                        MockResponse().setResponseCode(201).setBody("""{"data":{"id":301,"name":"Ayesha Traders"}}""")
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val opsRepo = OperationsRepository(
            catalogApi = retrofit.create(CatalogApiService::class.java),
            posApi = retrofit.create(PosApiService::class.java),
            opsApi = retrofit.create(OperationsApiService::class.java),
            safeApiExecutor = safeApiExecutor,
            apiConfig = apiConfig,
        )

        val journals = opsRepo.loadModuleData(ModuleId.ACCOUNTING)
        assertTrue(journals is AppResult.Success)
        assertEquals("Reverse", (journals as AppResult.Success).data.records.first().primaryActionLabel)

        val revRes = opsRepo.performRecordAction(ModuleId.ACCOUNTING, "77", "Reverse")
        assertTrue(revRes is AppResult.Success)

        val punchRes = opsRepo.punchAttendance(isCheckIn = true)
        assertTrue(punchRes is AppResult.Success)

        val readRes = opsRepo.performRecordAction(ModuleId.NOTIFICATIONS, "99", "Mark Read")
        assertTrue(readRes is AppResult.Success)

        val createCustomerRes = opsRepo.submitQuickCreate(
            kind = QuickCreateKind.CUSTOMER,
            primaryField = "Ayesha Traders",
            secondaryField = "+8801711000000",
            tertiaryField = "ayesha@traders.bd",
        )
        assertTrue(createCustomerRes is AppResult.Success)

        assertTrue(seenPaths.contains("POST /api/v1/accounting/journals/77/reverse"))
        assertTrue(seenPaths.contains("POST /api/v1/attendance/check-in"))
        assertTrue(seenPaths.contains("POST /api/v1/mobile/notifications/99/read"))
        assertTrue(seenPaths.contains("POST /api/v1/customers"))
    }

    private class InMemoryTokenStorage : SecureTokenStorage {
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

    private class InMemoryPrefsRepo : AppPreferencesRepository {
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
