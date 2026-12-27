package com.example.feature.catalog.data

import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.network.ApiConfig
import com.example.core.network.LaravelJson
import com.example.core.network.PageRequest
import com.example.core.network.PagedResponse
import com.example.core.network.SafeApiExecutor
import com.example.feature.catalog.data.remote.CatalogApiService
import com.example.feature.catalog.domain.CreateStockAdjustmentInput
import com.example.feature.catalog.domain.CreateStockTransferInput
import com.example.feature.catalog.domain.InventoryStockItem
import com.example.feature.catalog.domain.InventoryValuationSummary
import com.example.feature.catalog.domain.LowStockAlertItem
import com.example.feature.catalog.domain.StockMovementItem
import com.example.feature.catalog.domain.StockMutationInput
import com.example.feature.catalog.domain.StockOperationType
import com.example.feature.catalog.domain.StockWorkflowRecord
import com.example.feature.catalog.domain.WarehouseOption
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backend-authoritative Inventory repository wired to Laravel 13 Section 04 endpoints.
 * Never mutates stock quantities client-side and never supplies mock data for real inventory.
 */
@Singleton
class InventoryRepository @Inject constructor(
    private val catalogApiService: CatalogApiService,
    private val safeApiExecutor: SafeApiExecutor,
    private val apiConfig: ApiConfig,
) {

    suspend fun fetchWarehouses(): AppResult<List<WarehouseOption>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { catalogApiService.getInventoryOverview() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val dataMap = LaravelJson.unwrapDataMap(result.data)
                val rawWarehouses = LaravelJson.asList(dataMap["warehouses"])
                    ?.mapNotNull { LaravelJson.asMap(it) }
                    ?: LaravelJson.unwrapDataList(result.data)
                val warehouses = rawWarehouses.mapNotNull { w ->
                    val id = LaravelJson.stringOf(w, "id", "warehouse_id") ?: return@mapNotNull null
                    val name = LaravelJson.stringOf(w, "name", "warehouse_name") ?: "Warehouse #$id"
                    WarehouseOption(
                        id = id,
                        name = name,
                        code = LaravelJson.stringOf(w, "code") ?: "",
                    )
                }.distinctBy { it.id }
                AppResult.Success(warehouses)
            }
        }
    }

    suspend fun fetchStocks(
        warehouseId: String? = null,
        search: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): AppResult<PagedResponse<InventoryStockItem>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val filters = buildMap {
            warehouseId?.takeIf { it.isNotBlank() }?.let { put("warehouse_id", it) }
        }
        val query = PageRequest(page = page, perPage = perPage, search = search, filters = filters).toQueryMap()
        return when (val result = safeApiExecutor.execute { catalogApiService.getInventoryStocks(query) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapIndexed { index, map ->
                    val variantObj = LaravelJson.asMap(map["variant"])
                    val productObj = LaravelJson.asMap(map["product"]) ?: LaravelJson.asMap(variantObj?.get("product"))
                    val warehouseObj = LaravelJson.asMap(map["warehouse"])
                    val qty = LaravelJson.stringOf(map, "quantity", "available_quantity", "stock_quantity") ?: "0"
                    val alert = LaravelJson.stringOf(map, "alert_quantity")
                        ?: LaravelJson.stringOf(productObj, "alert_quantity")
                        ?: "0"
                    val qtyNum = qty.toDoubleOrNull() ?: 0.0
                    val alertNum = alert.toDoubleOrNull() ?: 0.0
                    InventoryStockItem(
                        id = LaravelJson.stringOf(map, "id") ?: "stk_$index",
                        variantId = LaravelJson.stringOf(variantObj, "id") ?: LaravelJson.stringOf(map, "variant_id") ?: "",
                        productName = LaravelJson.stringOf(productObj, "name")
                            ?: LaravelJson.stringOf(map, "product_name", "name")
                            ?: "Item #${index + 1}",
                        variantName = LaravelJson.stringOf(variantObj, "name")
                            ?: LaravelJson.stringOf(map, "variant_name")
                            ?: "",
                        sku = LaravelJson.stringOf(variantObj, "sku")
                            ?: LaravelJson.stringOf(map, "sku")
                            ?: "—",
                        warehouseId = LaravelJson.stringOf(warehouseObj, "id") ?: LaravelJson.stringOf(map, "warehouse_id") ?: "",
                        warehouseName = LaravelJson.stringOf(warehouseObj, "name")
                            ?: LaravelJson.stringOf(map, "warehouse_name")
                            ?: "Main Warehouse",
                        quantity = qty,
                        alertQuantity = alert,
                        isLowStock = LaravelJson.boolOf(map, "is_low_stock") ?: (alertNum > 0 && qtyNum <= alertNum),
                    )
                }
                AppResult.Success(CatalogRepository.parsePagedResponse(result.data, items, page, perPage))
            }
        }
    }

    suspend fun fetchMovements(
        warehouseId: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): AppResult<PagedResponse<StockMovementItem>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val filters = buildMap {
            warehouseId?.takeIf { it.isNotBlank() }?.let { put("warehouse_id", it) }
        }
        val query = PageRequest(page = page, perPage = perPage, filters = filters).toQueryMap()
        return when (val result = safeApiExecutor.execute { catalogApiService.getInventoryMovements(query) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapIndexed { index, map ->
                    val variantObj = LaravelJson.asMap(map["variant"])
                    val productObj = LaravelJson.asMap(map["product"]) ?: LaravelJson.asMap(variantObj?.get("product"))
                    val warehouseObj = LaravelJson.asMap(map["warehouse"])
                    StockMovementItem(
                        id = LaravelJson.stringOf(map, "id") ?: "mov_$index",
                        productName = LaravelJson.stringOf(productObj, "name")
                            ?: LaravelJson.stringOf(map, "product_name", "name")
                            ?: "Stock Movement #${index + 1}",
                        sku = LaravelJson.stringOf(variantObj, "sku") ?: LaravelJson.stringOf(map, "sku") ?: "",
                        warehouseName = LaravelJson.stringOf(warehouseObj, "name")
                            ?: LaravelJson.stringOf(map, "warehouse_name")
                            ?: "",
                        movementType = LaravelJson.stringOf(map, "type", "movement_type", "direction") ?: "movement",
                        quantityDelta = LaravelJson.stringOf(map, "quantity", "quantity_change", "delta") ?: "0",
                        balanceAfter = LaravelJson.stringOf(map, "balance_after", "running_balance", "stock_after") ?: "",
                        reference = LaravelJson.stringOf(map, "reference_no", "reference_type", "reference") ?: "",
                        note = LaravelJson.stringOf(map, "note", "reason") ?: "",
                        createdAt = LaravelJson.stringOf(map, "created_at", "moved_at") ?: "",
                    )
                }
                AppResult.Success(CatalogRepository.parsePagedResponse(result.data, items, page, perPage))
            }
        }
    }

    suspend fun fetchLowStockAlerts(
        warehouseId: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): AppResult<PagedResponse<LowStockAlertItem>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val filters = buildMap {
            warehouseId?.takeIf { it.isNotBlank() }?.let { put("warehouse_id", it) }
        }
        val query = PageRequest(page = page, perPage = perPage, filters = filters).toQueryMap()
        return when (val result = safeApiExecutor.execute { catalogApiService.getLowStock(query) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapIndexed { index, map ->
                    val variantObj = LaravelJson.asMap(map["variant"])
                    val productObj = LaravelJson.asMap(map["product"]) ?: LaravelJson.asMap(variantObj?.get("product"))
                    val warehouseObj = LaravelJson.asMap(map["warehouse"])
                    LowStockAlertItem(
                        id = LaravelJson.stringOf(map, "id") ?: "low_$index",
                        variantId = LaravelJson.stringOf(variantObj, "id") ?: LaravelJson.stringOf(map, "variant_id") ?: "",
                        productName = LaravelJson.stringOf(productObj, "name")
                            ?: LaravelJson.stringOf(map, "product_name", "name")
                            ?: "Low Stock Item",
                        sku = LaravelJson.stringOf(variantObj, "sku") ?: LaravelJson.stringOf(map, "sku") ?: "—",
                        warehouseName = LaravelJson.stringOf(warehouseObj, "name")
                            ?: LaravelJson.stringOf(map, "warehouse_name")
                            ?: "Warehouse",
                        currentStock = LaravelJson.stringOf(map, "quantity", "stock_quantity", "available_quantity") ?: "0",
                        alertLevel = LaravelJson.stringOf(map, "alert_quantity", "reorder_level") ?: "0",
                    )
                }
                AppResult.Success(CatalogRepository.parsePagedResponse(result.data, items, page, perPage))
            }
        }
    }

    suspend fun fetchValuation(warehouseId: String? = null): AppResult<InventoryValuationSummary> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val query = buildMap {
            warehouseId?.takeIf { it.isNotBlank() }?.let { put("warehouse_id", it) }
        }
        return when (val result = safeApiExecutor.execute { catalogApiService.getInventoryValuation(query) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val data = LaravelJson.unwrapDataMap(result.data)
                AppResult.Success(
                    InventoryValuationSummary(
                        totalValuation = LaravelJson.stringOf(data, "total_valuation", "total_value", "valuation") ?: "0.00",
                        totalUnits = LaravelJson.stringOf(data, "total_units", "total_quantity") ?: "0",
                        totalSkus = LaravelJson.stringOf(data, "total_skus", "sku_count", "products_count") ?: "0",
                        lowStockCount = LaravelJson.intOf(data, "low_stock_count") ?: 0,
                    ),
                )
            }
        }
    }

    suspend fun submitStockMutation(input: StockMutationInput): AppResult<String> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val qty = input.quantity.trim().toDoubleOrNull()
        if (qty == null || qty <= 0.0) {
            return AppResult.Error(
                ApiError.Validation(
                    message = "Quantity must be greater than zero.",
                    fieldErrors = mapOf("quantity" to listOf("Quantity must be greater than zero.")),
                ),
            )
        }
        val payload = buildMap<String, Any?> {
            put("warehouse_id", input.warehouseId)
            put("variant_id", input.variantId)
            put("quantity", input.quantity.trim())
            if (input.note.isNotBlank()) put("note", input.note.trim())
        }
        val result = safeApiExecutor.execute(isCriticalMutation = true) {
            when (input.operationType) {
                StockOperationType.STOCK_IN -> catalogApiService.submitStockIn(payload)
                StockOperationType.STOCK_OUT -> catalogApiService.submitStockOut(payload)
                StockOperationType.OPENING_STOCK -> catalogApiService.submitOpeningStock(payload)
            }
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(
                LaravelJson.stringOf(result.data, "message") ?: "Stock transaction posted by server.",
            )
        }
    }

    suspend fun fetchStockAdjustments(
        warehouseId: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): AppResult<PagedResponse<StockWorkflowRecord>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val filters = buildMap {
            warehouseId?.takeIf { it.isNotBlank() }?.let { put("warehouse_id", it) }
        }
        val query = PageRequest(page = page, perPage = perPage, filters = filters).toQueryMap()
        return when (val result = safeApiExecutor.execute { catalogApiService.getStockAdjustments(query) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapIndexed { idx, map ->
                    val warehouseObj = LaravelJson.asMap(map["warehouse"])
                    val itemsCount = LaravelJson.asList(map["items"])?.size ?: LaravelJson.intOf(map, "items_count") ?: 0
                    val ref = LaravelJson.stringOf(map, "reference_no", "adjustment_number") ?: "ADJ-${idx + 1}"
                    StockWorkflowRecord(
                        id = LaravelJson.stringOf(map, "id") ?: "adj_$idx",
                        referenceNo = ref,
                        title = LaravelJson.stringOf(map, "reason") ?: ref,
                        subtitle = LaravelJson.stringOf(warehouseObj, "name")
                            ?: LaravelJson.stringOf(map, "warehouse_name")
                            ?: "Warehouse",
                        status = LaravelJson.stringOf(map, "status") ?: "draft",
                        itemsSummary = "$itemsCount item(s)",
                        createdAt = LaravelJson.stringOf(map, "created_at") ?: "",
                    )
                }
                AppResult.Success(CatalogRepository.parsePagedResponse(result.data, items, page, perPage))
            }
        }
    }

    suspend fun createStockAdjustment(input: CreateStockAdjustmentInput): AppResult<String> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val payload = mapOf<String, Any?>(
            "warehouse_id" to input.warehouseId,
            "reason" to input.reason.trim(),
            "items" to listOf(
                mapOf<String, Any?>(
                    "variant_id" to input.variantId,
                    "quantity" to input.quantity.trim(),
                    "type" to input.adjustmentType,
                ),
            ),
        )
        return when (val res = safeApiExecutor.execute(isCriticalMutation = true) { catalogApiService.createStockAdjustment(payload) }) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(
                LaravelJson.stringOf(res.data, "message") ?: "Stock adjustment draft created.",
            )
        }
    }

    suspend fun postStockAdjustment(id: String): AppResult<String> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val res = safeApiExecutor.execute(isCriticalMutation = true) { catalogApiService.postStockAdjustment(id) }) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(
                LaravelJson.stringOf(res.data, "message") ?: "Stock adjustment posted.",
            )
        }
    }

    suspend fun cancelStockAdjustment(id: String): AppResult<String> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val res = safeApiExecutor.execute { catalogApiService.cancelStockAdjustment(id) }) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(
                LaravelJson.stringOf(res.data, "message") ?: "Stock adjustment cancelled.",
            )
        }
    }

    suspend fun fetchStockTransfers(
        warehouseId: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): AppResult<PagedResponse<StockWorkflowRecord>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val filters = buildMap {
            warehouseId?.takeIf { it.isNotBlank() }?.let { put("warehouse_id", it) }
        }
        val query = PageRequest(page = page, perPage = perPage, filters = filters).toQueryMap()
        return when (val result = safeApiExecutor.execute { catalogApiService.getStockTransfers(query) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapIndexed { idx, map ->
                    val fromObj = LaravelJson.asMap(map["from_warehouse"])
                    val toObj = LaravelJson.asMap(map["to_warehouse"])
                    val fromName = LaravelJson.stringOf(fromObj, "name") ?: "Origin"
                    val toName = LaravelJson.stringOf(toObj, "name") ?: "Destination"
                    val itemsCount = LaravelJson.asList(map["items"])?.size ?: LaravelJson.intOf(map, "items_count") ?: 0
                    val ref = LaravelJson.stringOf(map, "reference_no", "transfer_number") ?: "TRF-${idx + 1}"
                    StockWorkflowRecord(
                        id = LaravelJson.stringOf(map, "id") ?: "trf_$idx",
                        referenceNo = ref,
                        title = "$fromName → $toName",
                        subtitle = LaravelJson.stringOf(map, "note") ?: ref,
                        status = LaravelJson.stringOf(map, "status") ?: "draft",
                        itemsSummary = "$itemsCount item(s)",
                        createdAt = LaravelJson.stringOf(map, "created_at") ?: "",
                    )
                }
                AppResult.Success(CatalogRepository.parsePagedResponse(result.data, items, page, perPage))
            }
        }
    }

    suspend fun createStockTransfer(input: CreateStockTransferInput): AppResult<String> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        if (input.fromWarehouseId == input.toWarehouseId) {
            return AppResult.Error(
                ApiError.Validation(
                    message = "Source and destination warehouses must be different.",
                    fieldErrors = mapOf("to_warehouse_id" to listOf("Destination warehouse must differ from source.")),
                ),
            )
        }
        val payload = mapOf<String, Any?>(
            "from_warehouse_id" to input.fromWarehouseId,
            "to_warehouse_id" to input.toWarehouseId,
            "note" to input.note.trim(),
            "items" to listOf(
                mapOf<String, Any?>(
                    "variant_id" to input.variantId,
                    "quantity" to input.quantity.trim(),
                ),
            ),
        )
        return when (val res = safeApiExecutor.execute(isCriticalMutation = true) { catalogApiService.createStockTransfer(payload) }) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(
                LaravelJson.stringOf(res.data, "message") ?: "Stock transfer draft created.",
            )
        }
    }

    suspend fun postStockTransfer(id: String): AppResult<String> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val res = safeApiExecutor.execute(isCriticalMutation = true) { catalogApiService.postStockTransfer(id) }) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(
                LaravelJson.stringOf(res.data, "message") ?: "Stock transfer posted.",
            )
        }
    }

    suspend fun cancelStockTransfer(id: String): AppResult<String> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val res = safeApiExecutor.execute { catalogApiService.cancelStockTransfer(id) }) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(
                LaravelJson.stringOf(res.data, "message") ?: "Stock transfer cancelled.",
            )
        }
    }
}
