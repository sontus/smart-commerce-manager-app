package com.example.feature.catalog

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.core.common.ApiError
import com.example.core.common.AppResult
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
import com.example.feature.catalog.data.CatalogRepository
import com.example.feature.catalog.data.InventoryRepository
import com.example.feature.catalog.data.remote.CatalogApiService
import com.example.feature.catalog.domain.CatalogPermissions
import com.example.feature.catalog.domain.CreateStockAdjustmentInput
import com.example.feature.catalog.domain.CreateStockTransferInput
import com.example.feature.catalog.domain.ProductFilterState
import com.example.feature.catalog.domain.ProductSearchMode
import com.example.feature.catalog.domain.ProductSortOption
import com.example.feature.catalog.domain.ProductSummaryItem
import com.example.feature.catalog.domain.ProductVariantItem
import com.example.feature.catalog.domain.SafeImageUrlValidator
import com.example.feature.catalog.domain.StockMutationInput
import com.example.feature.catalog.domain.StockOperationType
import com.example.feature.catalog.domain.StockWorkflowRecord
import com.example.feature.catalog.domain.UpsertBrandInput
import com.example.feature.catalog.domain.UpsertCategoryInput
import com.example.feature.catalog.domain.UpsertProductInput
import com.example.feature.catalog.domain.WarehouseOption
import com.example.feature.catalog.presentation.ScmPaginationBar
import com.example.feature.catalog.presentation.ScmProductCard
import com.example.feature.catalog.presentation.ScmVariantSelectorRow
import com.example.feature.catalog.presentation.ScmWarehouseFilterStrip
import com.example.feature.catalog.presentation.ScmWorkflowRecordCard
import com.example.ui.theme.SmartCommerceTheme
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class ProductAndInventoryStep05Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var server: MockWebServer
    private lateinit var tenantContext: TenantContextProvider
    private lateinit var catalogRepository: CatalogRepository
    private lateinit var inventoryRepository: InventoryRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()

        tenantContext = TenantContextProvider().apply {
            updateTenant(businessId = "biz_42", branchId = "branch_7")
        }
        val tokenStorage = InMemoryTokenStorage("sanctum_step05_token")
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val safeApiExecutor = SafeApiExecutor(
            errorMapper = HttpErrorMapper(moshi),
            sessionExpiryBus = SessionExpiryBus(),
        )
        val apiConfig = ApiConfig(baseUrl = "https://daydream-vendor-pacify.ngrok-free.dev/api/v1/")

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .addInterceptor(StandardHeadersInterceptor(tenantContext))
            .addInterceptor(SanctumAuthInterceptor(tokenStorage))
            .addInterceptor(TenantContextInterceptor(tenantContext))
            .addInterceptor(IdempotencyInterceptor())
            .build()

        val apiService = Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(CatalogApiService::class.java)

        catalogRepository = CatalogRepository(apiService, safeApiExecutor, apiConfig)
        inventoryRepository = InventoryRepository(apiService, safeApiExecutor, apiConfig)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    // ── 1. Products API: Server-side Pagination, Search (SKU/Barcode), Filters & Sort ──

    @Test
    fun fetchProducts_sendsPaginationSkuFiltersAndSort_andParsesMeta() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "data": [
                        {
                          "id": 101,
                          "name": "Arabica Espresso Beans 1kg",
                          "sku": "COF-ARB-1K",
                          "barcode": "8801234567890",
                          "selling_price": "1450.00",
                          "purchase_price": "980.00",
                          "stock_quantity": "24",
                          "alert_quantity": "5",
                          "image_url": "https://cdn.example.com/beans.jpg",
                          "is_active": true,
                          "category": { "id": 3, "name": "Beverages" },
                          "brand": { "id": 8, "name": "RoastLab" }
                        }
                      ],
                      "meta": {
                        "current_page": 1,
                        "last_page": 3,
                        "per_page": 20,
                        "total": 45
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val filter = ProductFilterState(
            searchQuery = "COF-ARB-1K",
            searchMode = ProductSearchMode.SKU,
            categoryId = "3",
            brandId = "8",
            activeOnly = true,
            sortOption = ProductSortOption.PRICE_DESC,
        )
        val result = catalogRepository.fetchProducts(filter = filter, page = 1, perPage = 20)
        assertTrue(result is AppResult.Success)
        val paged = (result as AppResult.Success).data
        assertEquals(1, paged.currentPage)
        assertEquals(3, paged.lastPage)
        assertEquals(45, paged.total)
        assertTrue(paged.hasNextPage)
        assertEquals(1, paged.items.size)
        assertEquals("Arabica Espresso Beans 1kg", paged.items.first().name)
        assertEquals("https://cdn.example.com/beans.jpg", paged.items.first().imageUrl)

        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertEquals("biz_42", req.getHeader(ApiHeaders.BUSINESS_ID))
        assertEquals("Bearer sanctum_step05_token", req.getHeader(ApiHeaders.AUTHORIZATION))
        val url = req.requestUrl!!
        assertEquals("1", url.queryParameter("page"))
        assertEquals("20", url.queryParameter("per_page"))
        assertEquals("COF-ARB-1K", url.queryParameter("sku"))
        assertNull(url.queryParameter("search"))
        assertEquals("3", url.queryParameter("category_id"))
        assertEquals("8", url.queryParameter("brand_id"))
        assertEquals("1", url.queryParameter("is_active"))
        assertEquals("selling_price", url.queryParameter("sort_by"))
        assertEquals("desc", url.queryParameter("sort_dir"))
    }

    @Test
    fun fetchProducts_barcodeSearch_sendsBarcodeQueryParam() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":[],"meta":{"current_page":1,"last_page":1,"total":0}}"""))

        val result = catalogRepository.fetchProducts(
            filter = ProductFilterState(searchQuery = "8801234567890", searchMode = ProductSearchMode.BARCODE),
        )
        assertTrue(result is AppResult.Success)
        val url = server.takeRequest().requestUrl!!
        assertEquals("8801234567890", url.queryParameter("barcode"))
        assertNull(url.queryParameter("sku"))
    }

    @Test
    fun fetchProductDetail_parsesVariantsAndDropsNonHttpsImage() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "data": {
                        "id": 55,
                        "name": "Cotton Polo",
                        "sku": "POLO-BASE",
                        "image_url": "http://insecure.example.com/polo.png",
                        "variants": [
                          { "id": 501, "name": "Medium / Navy", "sku": "POLO-M-NVY", "barcode": "111222", "selling_price": "890.00", "stock_quantity": "14" },
                          { "id": 502, "name": "Large / Emerald", "sku": "POLO-L-EMR", "barcode": "111333", "selling_price": "920.00", "stock_quantity": "6" }
                        ]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val res = catalogRepository.fetchProductDetail("55")
        assertTrue(res is AppResult.Success)
        val detail = (res as AppResult.Success).data
        assertNull(detail.imageUrl)
        assertEquals(2, detail.variants.size)
        assertEquals("POLO-L-EMR", detail.variants[1].sku)
    }

    @Test
    fun createProduct_returnsStructured422ValidationFieldErrors() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(422)
                .setBody(
                    """
                    {
                      "message": "The sku has already been taken.",
                      "errors": {
                        "sku": ["The sku has already been taken."],
                        "selling_price": ["Selling price must be numeric."]
                      }
                    }
                    """.trimIndent(),
                ),
        )

        val res = catalogRepository.createProduct(
            UpsertProductInput(name = "Duplicate Item", sku = "DUP-01", sellingPrice = "abc"),
        )
        assertTrue(res is AppResult.Error)
        val err = (res as AppResult.Error).error
        assertTrue(err is ApiError.Validation)
        val validation = err as ApiError.Validation
        assertEquals("The sku has already been taken.", validation.fieldErrors["sku"]?.first())
        assertEquals("Selling price must be numeric.", validation.fieldErrors["selling_price"]?.first())
    }

    @Test
    fun categoryAndBrandCrud_hitExactLaravelEndpoints() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"data":{"id":9,"name":"Electronics","is_active":true}}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":{"id":9,"name":"Consumer Electronics","is_active":true}}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"message":"Deleted"}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"data":{"id":4,"name":"NordicTech","is_active":true}}"""))

        val createdCat = catalogRepository.createCategory(UpsertCategoryInput(name = "Electronics"))
        assertTrue(createdCat is AppResult.Success)
        assertEquals("9", (createdCat as AppResult.Success).data.id)
        assertEquals("POST", server.takeRequest().method)

        val updatedCat = catalogRepository.updateCategory("9", UpsertCategoryInput(name = "Consumer Electronics"))
        assertTrue(updatedCat is AppResult.Success)
        val putReq = server.takeRequest()
        assertEquals("PUT", putReq.method)
        assertTrue(putReq.path!!.endsWith("/categories/9"))

        val deletedCat = catalogRepository.deleteCategory("9")
        assertTrue(deletedCat is AppResult.Success)
        val delReq = server.takeRequest()
        assertEquals("DELETE", delReq.method)
        assertTrue(delReq.path!!.endsWith("/categories/9"))

        val createdBrand = catalogRepository.createBrand(UpsertBrandInput(name = "NordicTech"))
        assertTrue(createdBrand is AppResult.Success)
        val brandReq = server.takeRequest()
        assertEquals("POST", brandReq.method)
        assertTrue(brandReq.path!!.endsWith("/brands"))
    }

    // ── 2. Inventory API: Warehouses, Stocks, Low Stock, Movements, Valuation, Posting Workflows ──

    @Test
    fun inventoryReads_fetchWarehousesStocksLowStockMovementsAndValuation() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":{"warehouses":[{"id":7,"name":"Dhaka Central","code":"WH-DHK"},{"id":8,"name":"Chattogram Hub","code":"WH-CTG"}]}}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[{"id":1,"quantity":"3","alert_quantity":"10","variant":{"id":501,"name":"1kg","sku":"COF-1K","product":{"name":"Arabica"}},"warehouse":{"id":7,"name":"Dhaka Central"}}],"meta":{"current_page":1,"last_page":2,"total":25}}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[{"id":1,"quantity":"3","alert_quantity":"10","sku":"COF-1K","product_name":"Arabica","warehouse_name":"Dhaka Central"}],"meta":{"current_page":1,"last_page":1,"total":1}}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[{"id":90,"type":"stock_in","quantity":"+20","balance_after":"23","reference_no":"IN-009","product_name":"Arabica","warehouse_name":"Dhaka Central"}],"meta":{"current_page":1,"last_page":1,"total":1}}""",
            ),
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":{"total_valuation":"125400.00","total_units":"412","total_skus":"38","low_stock_count":4}}""",
            ),
        )

        val whRes = inventoryRepository.fetchWarehouses()
        assertTrue(whRes is AppResult.Success)
        assertEquals(2, (whRes as AppResult.Success).data.size)
        assertTrue(server.takeRequest().path!!.endsWith("/inventory"))

        val stocksRes = inventoryRepository.fetchStocks(warehouseId = "7", page = 1)
        assertTrue(stocksRes is AppResult.Success)
        val stockItem = (stocksRes as AppResult.Success).data.items.first()
        assertTrue(stockItem.isLowStock)
        assertEquals("3", stockItem.quantity)
        val stockReq = server.takeRequest()
        assertEquals("7", stockReq.requestUrl!!.queryParameter("warehouse_id"))

        val lowRes = inventoryRepository.fetchLowStockAlerts(warehouseId = "7")
        assertTrue(lowRes is AppResult.Success)
        assertEquals(1, (lowRes as AppResult.Success).data.items.size)
        assertTrue(server.takeRequest().path!!.contains("/inventory/low-stock"))

        val movRes = inventoryRepository.fetchMovements(warehouseId = "7")
        assertTrue(movRes is AppResult.Success)
        assertEquals("stock_in", (movRes as AppResult.Success).data.items.first().movementType)
        assertTrue(server.takeRequest().path!!.contains("/inventory/movements"))

        val valRes = inventoryRepository.fetchValuation(warehouseId = "7")
        assertTrue(valRes is AppResult.Success)
        assertEquals("125400.00", (valRes as AppResult.Success).data.totalValuation)
        assertEquals(4, valRes.data.lowStockCount)
        assertTrue(server.takeRequest().path!!.contains("/inventory/valuation"))
    }

    @Test
    fun stockMutation_rejectsNonPositiveQuantityClientSide_andAttachesIdempotencyKeyWhenValid() = runBlocking {
        val invalidRes = inventoryRepository.submitStockMutation(
            StockMutationInput(
                operationType = StockOperationType.STOCK_IN,
                warehouseId = 7L,
                variantId = 501L,
                quantity = "0",
            ),
        )
        assertTrue(invalidRes is AppResult.Error)
        assertTrue((invalidRes as AppResult.Error).error is ApiError.Validation)
        assertEquals(0, server.requestCount)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"message":"Stock in posted"}"""))
        val validRes = inventoryRepository.submitStockMutation(
            StockMutationInput(
                operationType = StockOperationType.STOCK_IN,
                warehouseId = 7L,
                variantId = 501L,
                quantity = "15",
                note = "Supplier shipment #88",
            ),
        )
        assertTrue(validRes is AppResult.Success)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertTrue(req.path!!.endsWith("/inventory/stock-in"))
        assertNotNull(req.getHeader(ApiHeaders.IDEMPOTENCY_KEY))
        assertNull(req.getHeader(ApiHeaders.REQUIRE_IDEMPOTENCY))
        assertEquals("biz_42", req.getHeader(ApiHeaders.BUSINESS_ID))
    }

    @Test
    fun stockAdjustmentAndTransferWorkflows_enforceSameWarehouseGuardAndAttachIdempotency() = runBlocking {
        // Same-warehouse transfer must fail client-side validation before hitting network
        val sameWarehouseRes = inventoryRepository.createStockTransfer(
            CreateStockTransferInput(
                fromWarehouseId = 7L,
                toWarehouseId = 7L,
                variantId = 501L,
                quantity = "5",
            ),
        )
        assertTrue(sameWarehouseRes is AppResult.Error)
        assertTrue((sameWarehouseRes as AppResult.Error).error is ApiError.Validation)
        assertEquals(0, server.requestCount)

        // Adjustment create + post + cancel
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"message":"Adjustment draft created"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"message":"Adjustment posted"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"message":"Adjustment cancelled"}"""))
        // Transfer create + post
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"message":"Transfer draft created"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"message":"Transfer posted"}"""))

        assertTrue(
            inventoryRepository.createStockAdjustment(
                CreateStockAdjustmentInput(warehouseId = 7L, reason = "Cycle count", variantId = 501L, quantity = "2"),
            ) is AppResult.Success,
        )
        val adjCreateReq = server.takeRequest()
        assertTrue(adjCreateReq.path!!.endsWith("/stock-adjustments"))
        assertNotNull(adjCreateReq.getHeader(ApiHeaders.IDEMPOTENCY_KEY))

        assertTrue(inventoryRepository.postStockAdjustment("12") is AppResult.Success)
        val adjPostReq = server.takeRequest()
        assertTrue(adjPostReq.path!!.endsWith("/stock-adjustments/12/post"))
        assertNotNull(adjPostReq.getHeader(ApiHeaders.IDEMPOTENCY_KEY))

        assertTrue(inventoryRepository.cancelStockAdjustment("12") is AppResult.Success)
        assertTrue(server.takeRequest().path!!.endsWith("/stock-adjustments/12/cancel"))

        assertTrue(
            inventoryRepository.createStockTransfer(
                CreateStockTransferInput(fromWarehouseId = 7L, toWarehouseId = 8L, variantId = 501L, quantity = "5"),
            ) is AppResult.Success,
        )
        val trfCreateReq = server.takeRequest()
        assertTrue(trfCreateReq.path!!.endsWith("/stock-transfers"))
        assertNotNull(trfCreateReq.getHeader(ApiHeaders.IDEMPOTENCY_KEY))

        assertTrue(inventoryRepository.postStockTransfer("19") is AppResult.Success)
        val trfPostReq = server.takeRequest()
        assertTrue(trfPostReq.path!!.endsWith("/stock-transfers/19/post"))
        assertNotNull(trfPostReq.getHeader(ApiHeaders.IDEMPOTENCY_KEY))
    }

    // ── 3. Security & Permission Unit Tests ──

    @Test
    fun catalogPermissions_enforceLeastPrivilege() {
        val empty = CatalogPermissions.fromGranted(emptySet())
        assertFalse(empty.canCreateProduct)
        assertFalse(empty.canDeleteProduct)
        assertFalse(empty.canOperateStock)
        assertFalse(empty.canAdjustStock)
        assertFalse(empty.canTransferStock)

        val scoped = CatalogPermissions.fromGranted(setOf("products.create", "inventory.transfer"))
        assertTrue(scoped.canCreateProduct)
        assertFalse(scoped.canDeleteProduct)
        assertFalse(scoped.canOperateStock)
        assertTrue(scoped.canTransferStock)

        val full = CatalogPermissions.fromGranted(setOf("*"))
        assertTrue(full.canCreateProduct)
        assertTrue(full.canEditProduct)
        assertTrue(full.canDeleteProduct)
        assertTrue(full.canManageCategories)
        assertTrue(full.canManageBrands)
        assertTrue(full.canOperateStock)
        assertTrue(full.canAdjustStock)
        assertTrue(full.canTransferStock)
    }

    @Test
    fun safeImageUrlValidator_allowsOnlyHttpsUrls() {
        assertEquals("https://cdn.example.com/p.jpg", SafeImageUrlValidator.sanitize("  https://cdn.example.com/p.jpg "))
        assertNull(SafeImageUrlValidator.sanitize("http://cdn.example.com/p.jpg"))
        assertNull(SafeImageUrlValidator.sanitize("javascript:alert(1)"))
        assertNull(SafeImageUrlValidator.sanitize("file:///etc/passwd"))
        assertNull(SafeImageUrlValidator.sanitize("   "))
        assertNull(SafeImageUrlValidator.sanitize(null))
    }

    // ── 4. Reusable Compose UI Component Tests ──

    @Test
    fun productCardAndVariantSelector_renderAndHandleSelection() {
        var clickedProduct = false
        var selectedVariantId by mutableStateOf("v1")
        val variants = listOf(
            ProductVariantItem("v1", "250g", "COF-250", "111", "300", "450.00", "", "12"),
            ProductVariantItem("v2", "1kg", "COF-1K", "222", "900", "1450.00", "", "4"),
        )
        val product = ProductSummaryItem(
            id = "p101",
            name = "Arabica Beans",
            sku = "COF-BASE",
            barcode = "880123",
            categoryName = "Beverages",
            sellingPrice = "450.00",
            stockQuantity = "3",
            alertQuantity = "5",
            variants = variants,
        )

        composeRule.setContent {
            SmartCommerceTheme {
                androidx.compose.foundation.layout.Column {
                    ScmProductCard(
                        product = product,
                        currencyCode = "BDT",
                        onClick = { clickedProduct = true },
                    )
                    ScmVariantSelectorRow(
                        variants = variants,
                        selectedVariantId = selectedVariantId,
                        currencyCode = "BDT",
                        onSelectVariant = { selectedVariantId = it.id },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("product_card_p101").assertIsDisplayed().performClick()
        assertTrue(clickedProduct)

        composeRule.onNodeWithTag("variant_chip_v2").assertIsDisplayed().performClick()
        assertEquals("v2", selectedVariantId)
    }

    @Test
    fun warehouseFilterPaginationAndWorkflowCard_respectPermissionsAndCallbacks() {
        var selectedWarehouse: String? = null
        var loadedMore = false
        var postedId: String? = null
        val warehouses = listOf(WarehouseOption("7", "Dhaka Central"), WarehouseOption("8", "Chattogram"))
        val draftRecord = StockWorkflowRecord(
            id = "adj_12",
            referenceNo = "ADJ-012",
            title = "Cycle Count Correction",
            subtitle = "Dhaka Central",
            status = "draft",
            itemsSummary = "2 item(s)",
            createdAt = "2026-12-26",
        )
        val postedRecord = draftRecord.copy(id = "adj_13", status = "posted")

        composeRule.setContent {
            SmartCommerceTheme {
                androidx.compose.foundation.layout.Column {
                    ScmWarehouseFilterStrip(
                        warehouses = warehouses,
                        selectedWarehouseId = selectedWarehouse,
                        onSelectWarehouse = { selectedWarehouse = it },
                    )
                    ScmPaginationBar(
                        currentPage = 1,
                        lastPage = 3,
                        totalItems = 50,
                        isLoadingMore = false,
                        onLoadMore = { loadedMore = true },
                    )
                    ScmWorkflowRecordCard(
                        record = draftRecord,
                        canExecuteWorkflow = true,
                        isSubmitting = false,
                        onPost = { postedId = draftRecord.id },
                        onCancel = {},
                    )
                    ScmWorkflowRecordCard(
                        record = postedRecord,
                        canExecuteWorkflow = true,
                        isSubmitting = false,
                        onPost = {},
                        onCancel = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("warehouse_chip_7").performClick()
        assertEquals("7", selectedWarehouse)

        composeRule.onNodeWithTag("pagination_load_more").performClick()
        assertTrue(loadedMore)

        composeRule.onNodeWithTag("workflow_post_adj_12").assertIsDisplayed().performClick()
        assertEquals("adj_12", postedId)

        // Already posted record must NOT display Post & Confirm button
        composeRule.onNodeWithTag("workflow_post_adj_13").assertDoesNotExist()
        composeRule.onNodeWithText("posted").assertIsDisplayed()
    }

    private class InMemoryTokenStorage(private var token: String?) : SecureTokenStorage {
        private val hasToken = MutableStateFlow(!token.isNullOrBlank())
        override val hasTokenFlow: Flow<Boolean> = hasToken

        override suspend fun saveToken(token: String) {
            this.token = token
            hasToken.value = token.isNotBlank()
        }

        override suspend fun getToken(): String? = token
        override fun getTokenBlocking(): String? = token

        override suspend fun clearToken() {
            token = null
            hasToken.value = false
        }
    }
}
