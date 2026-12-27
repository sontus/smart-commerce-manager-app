package com.example.feature.catalog.data

import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.network.ApiConfig
import com.example.core.network.LaravelJson
import com.example.core.network.PageRequest
import com.example.core.network.PagedResponse
import com.example.core.network.SafeApiExecutor
import com.example.feature.catalog.data.remote.CatalogApiService
import com.example.feature.catalog.domain.BrandItem
import com.example.feature.catalog.domain.CategoryItem
import com.example.feature.catalog.domain.ProductFilterState
import com.example.feature.catalog.domain.ProductSearchMode
import com.example.feature.catalog.domain.ProductSummaryItem
import com.example.feature.catalog.domain.ProductVariantItem
import com.example.feature.catalog.domain.SafeImageUrlValidator
import com.example.feature.catalog.domain.UnitItem
import com.example.feature.catalog.domain.UpsertBrandInput
import com.example.feature.catalog.domain.UpsertCategoryInput
import com.example.feature.catalog.domain.UpsertProductInput
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogRepository @Inject constructor(
    private val catalogApiService: CatalogApiService,
    private val safeApiExecutor: SafeApiExecutor,
    private val apiConfig: ApiConfig,
) {

    suspend fun fetchProducts(
        filter: ProductFilterState = ProductFilterState(),
        page: Int = 1,
        perPage: Int = 20,
    ): AppResult<PagedResponse<ProductSummaryItem>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())

        val extraFilters = buildMap<String, String> {
            val trimmedQuery = filter.searchQuery.trim()
            if (trimmedQuery.isNotEmpty()) {
                when (filter.searchMode) {
                    ProductSearchMode.SKU -> put("sku", trimmedQuery)
                    ProductSearchMode.BARCODE -> put("barcode", trimmedQuery)
                    ProductSearchMode.ALL -> Unit
                }
            }
            filter.categoryId?.takeIf { it.isNotBlank() }?.let { put("category_id", it) }
            filter.brandId?.takeIf { it.isNotBlank() }?.let { put("brand_id", it) }
            filter.activeOnly?.let { put("is_active", if (it) "1" else "0") }
        }

        val request = PageRequest(
            page = page,
            perPage = perPage,
            search = filter.searchQuery.trim().takeIf { it.isNotEmpty() && filter.searchMode == ProductSearchMode.ALL },
            sortBy = filter.sortOption.sortBy,
            sortDirection = filter.sortOption.direction,
            filters = extraFilters,
        )

        return when (val result = safeApiExecutor.execute { catalogApiService.getProducts(request.toQueryMap()) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapIndexed(::parseProduct)
                AppResult.Success(parsePagedResponse(result.data, items, page, perPage))
            }
        }
    }

    suspend fun fetchProductDetail(productId: String): AppResult<ProductSummaryItem> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { catalogApiService.getProduct(productId) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                val productMap = LaravelJson.asMap(map["product"]) ?: map
                AppResult.Success(parseProduct(0, productMap))
            }
        }
    }

    suspend fun createProduct(input: UpsertProductInput): AppResult<ProductSummaryItem> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val payload = buildProductPayload(input)
        return when (val result = safeApiExecutor.execute { catalogApiService.createProduct(payload) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                AppResult.Success(parseProduct(0, LaravelJson.asMap(map["product"]) ?: map))
            }
        }
    }

    suspend fun updateProduct(productId: String, input: UpsertProductInput): AppResult<ProductSummaryItem> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val payload = buildProductPayload(input)
        return when (val result = safeApiExecutor.execute { catalogApiService.updateProduct(productId, payload) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                AppResult.Success(parseProduct(0, LaravelJson.asMap(map["product"]) ?: map))
            }
        }
    }

    suspend fun deleteProduct(productId: String): AppResult<Unit> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { catalogApiService.deleteProduct(productId) }) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(Unit)
        }
    }

    suspend fun fetchCategories(): AppResult<List<CategoryItem>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { catalogApiService.getCategories() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapNotNull(::parseCategory)
                AppResult.Success(items)
            }
        }
    }

    suspend fun createCategory(input: UpsertCategoryInput): AppResult<CategoryItem> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val payload = buildMap<String, Any?> {
            put("name", input.name.trim())
            input.parentId?.let { put("parent_id", it) }
            if (input.description.isNotBlank()) put("description", input.description.trim())
            put("is_active", input.isActive)
        }
        return when (val result = safeApiExecutor.execute { catalogApiService.createCategory(payload) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                AppResult.Success(
                    parseCategory(LaravelJson.asMap(map["category"]) ?: map)
                        ?: CategoryItem(id = "cat_${System.currentTimeMillis()}", name = input.name.trim()),
                )
            }
        }
    }

    suspend fun updateCategory(categoryId: String, input: UpsertCategoryInput): AppResult<CategoryItem> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val payload = buildMap<String, Any?> {
            put("name", input.name.trim())
            input.parentId?.let { put("parent_id", it) }
            if (input.description.isNotBlank()) put("description", input.description.trim())
            put("is_active", input.isActive)
        }
        return when (val result = safeApiExecutor.execute { catalogApiService.updateCategory(categoryId, payload) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                AppResult.Success(
                    parseCategory(LaravelJson.asMap(map["category"]) ?: map)
                        ?: CategoryItem(id = categoryId, name = input.name.trim()),
                )
            }
        }
    }

    suspend fun deleteCategory(categoryId: String): AppResult<Unit> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { catalogApiService.deleteCategory(categoryId) }) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(Unit)
        }
    }

    suspend fun fetchBrands(): AppResult<List<BrandItem>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { catalogApiService.getBrands() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapNotNull(::parseBrand)
                AppResult.Success(items)
            }
        }
    }

    suspend fun createBrand(input: UpsertBrandInput): AppResult<BrandItem> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val payload = buildMap<String, Any?> {
            put("name", input.name.trim())
            if (input.description.isNotBlank()) put("description", input.description.trim())
            put("is_active", input.isActive)
        }
        return when (val result = safeApiExecutor.execute { catalogApiService.createBrand(payload) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                AppResult.Success(
                    parseBrand(LaravelJson.asMap(map["brand"]) ?: map)
                        ?: BrandItem(id = "brand_${System.currentTimeMillis()}", name = input.name.trim()),
                )
            }
        }
    }

    suspend fun updateBrand(brandId: String, input: UpsertBrandInput): AppResult<BrandItem> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val payload = buildMap<String, Any?> {
            put("name", input.name.trim())
            if (input.description.isNotBlank()) put("description", input.description.trim())
            put("is_active", input.isActive)
        }
        return when (val result = safeApiExecutor.execute { catalogApiService.updateBrand(brandId, payload) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val map = LaravelJson.unwrapDataMap(result.data)
                AppResult.Success(
                    parseBrand(LaravelJson.asMap(map["brand"]) ?: map)
                        ?: BrandItem(id = brandId, name = input.name.trim()),
                )
            }
        }
    }

    suspend fun deleteBrand(brandId: String): AppResult<Unit> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { catalogApiService.deleteBrand(brandId) }) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(Unit)
        }
    }

    suspend fun fetchUnits(): AppResult<List<UnitItem>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        return when (val result = safeApiExecutor.execute { catalogApiService.getUnits() }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val items = LaravelJson.unwrapDataList(result.data).mapNotNull { map ->
                    val id = LaravelJson.stringOf(map, "id") ?: return@mapNotNull null
                    UnitItem(
                        id = id,
                        name = LaravelJson.stringOf(map, "name") ?: "Unit #$id",
                        shortName = LaravelJson.stringOf(map, "short_name", "symbol") ?: "",
                        allowDecimal = LaravelJson.boolOf(map, "allow_decimal") ?: true,
                        isActive = LaravelJson.boolOf(map, "is_active") ?: true,
                    )
                }
                AppResult.Success(items)
            }
        }
    }

    private fun buildProductPayload(input: UpsertProductInput): Map<String, Any?> = buildMap {
        put("name", input.name.trim())
        put("product_type", input.productType.trim().ifEmpty { "standard" })
        put("track_inventory", input.trackInventory)
        put("is_active", input.isActive)
        input.categoryId?.let { put("category_id", it) }
        input.brandId?.let { put("brand_id", it) }
        input.unitId?.let { put("unit_id", it) }
        if (input.description.isNotBlank()) put("description", input.description.trim())
        if (input.sku.isNotBlank()) put("sku", input.sku.trim())
        if (input.barcode.isNotBlank()) put("barcode", input.barcode.trim())
        if (input.purchasePrice.isNotBlank()) put("purchase_price", input.purchasePrice.trim())
        if (input.sellingPrice.isNotBlank()) put("selling_price", input.sellingPrice.trim())
        if (input.wholesalePrice.isNotBlank()) put("wholesale_price", input.wholesalePrice.trim())
        if (input.alertQuantity.isNotBlank()) put("alert_quantity", input.alertQuantity.trim())
        if (input.weight.isNotBlank()) put("weight", input.weight.trim())
        SafeImageUrlValidator.sanitize(input.image)?.let { put("image", it) }
    }

    private fun parseProduct(index: Int, map: Map<String, Any?>): ProductSummaryItem {
        val id = LaravelJson.stringOf(map, "id") ?: "prod_$index"
        val categoryObj = LaravelJson.asMap(map["category"])
        val brandObj = LaravelJson.asMap(map["brand"])
        val unitObj = LaravelJson.asMap(map["unit"])

        val rawVariants = LaravelJson.asList(map["variants"])
            ?.mapNotNull { LaravelJson.asMap(it) }
            .orEmpty()
        val variants = rawVariants.mapIndexed { vIdx, vMap ->
            ProductVariantItem(
                id = LaravelJson.stringOf(vMap, "id", "variant_id") ?: "${id}_v$vIdx",
                name = LaravelJson.stringOf(vMap, "name", "variant_name", "title")
                    ?: LaravelJson.stringOf(vMap, "sku")
                    ?: "Variant ${vIdx + 1}",
                sku = LaravelJson.stringOf(vMap, "sku") ?: "",
                barcode = LaravelJson.stringOf(vMap, "barcode") ?: "",
                purchasePrice = LaravelJson.stringOf(vMap, "purchase_price", "cost_price") ?: "0.00",
                sellingPrice = LaravelJson.stringOf(vMap, "selling_price", "price") ?: "0.00",
                wholesalePrice = LaravelJson.stringOf(vMap, "wholesale_price") ?: "",
                stockQuantity = LaravelJson.stringOf(vMap, "stock_quantity", "available_stock", "quantity") ?: "0",
                isActive = LaravelJson.boolOf(vMap, "is_active") ?: true,
            )
        }
        val primaryVariant = variants.firstOrNull()

        return ProductSummaryItem(
            id = id,
            name = LaravelJson.stringOf(map, "name", "title") ?: "Unnamed Product",
            sku = LaravelJson.stringOf(map, "sku", "code") ?: primaryVariant?.sku.orEmpty().ifBlank { "—" },
            barcode = LaravelJson.stringOf(map, "barcode") ?: primaryVariant?.barcode.orEmpty(),
            categoryId = LaravelJson.stringOf(categoryObj, "id") ?: LaravelJson.stringOf(map, "category_id"),
            categoryName = LaravelJson.stringOf(categoryObj, "name") ?: LaravelJson.stringOf(map, "category_name").orEmpty(),
            brandId = LaravelJson.stringOf(brandObj, "id") ?: LaravelJson.stringOf(map, "brand_id"),
            brandName = LaravelJson.stringOf(brandObj, "name") ?: LaravelJson.stringOf(map, "brand_name").orEmpty(),
            unitId = LaravelJson.stringOf(unitObj, "id") ?: LaravelJson.stringOf(map, "unit_id"),
            unitName = LaravelJson.stringOf(unitObj, "short_name", "name") ?: LaravelJson.stringOf(map, "unit_name").orEmpty(),
            productType = LaravelJson.stringOf(map, "product_type") ?: "standard",
            description = LaravelJson.stringOf(map, "description") ?: "",
            purchasePrice = LaravelJson.stringOf(map, "purchase_price", "cost_price") ?: primaryVariant?.purchasePrice ?: "0.00",
            sellingPrice = LaravelJson.stringOf(map, "selling_price", "price", "retail_price") ?: primaryVariant?.sellingPrice ?: "0.00",
            wholesalePrice = LaravelJson.stringOf(map, "wholesale_price") ?: primaryVariant?.wholesalePrice.orEmpty(),
            weight = LaravelJson.stringOf(map, "weight") ?: "",
            alertQuantity = LaravelJson.stringOf(map, "alert_quantity") ?: "0",
            stockQuantity = LaravelJson.stringOf(map, "stock_quantity", "total_stock", "available_stock", "quantity")
                ?: primaryVariant?.stockQuantity ?: "0",
            imageUrl = SafeImageUrlValidator.sanitize(LaravelJson.stringOf(map, "image_url", "image", "thumbnail_url")),
            trackInventory = LaravelJson.boolOf(map, "track_inventory") ?: true,
            isActive = LaravelJson.boolOf(map, "is_active") ?: true,
            variants = variants,
        )
    }

    private fun parseCategory(map: Map<String, Any?>): CategoryItem? {
        val id = LaravelJson.stringOf(map, "id") ?: return null
        return CategoryItem(
            id = id,
            name = LaravelJson.stringOf(map, "name") ?: "Category #$id",
            parentId = LaravelJson.stringOf(map, "parent_id"),
            description = LaravelJson.stringOf(map, "description") ?: "",
            isActive = LaravelJson.boolOf(map, "is_active") ?: true,
            productsCount = LaravelJson.intOf(map, "products_count") ?: 0,
        )
    }

    private fun parseBrand(map: Map<String, Any?>): BrandItem? {
        val id = LaravelJson.stringOf(map, "id") ?: return null
        return BrandItem(
            id = id,
            name = LaravelJson.stringOf(map, "name") ?: "Brand #$id",
            description = LaravelJson.stringOf(map, "description") ?: "",
            isActive = LaravelJson.boolOf(map, "is_active") ?: true,
            productsCount = LaravelJson.intOf(map, "products_count") ?: 0,
        )
    }

    companion object {
        fun <T> parsePagedResponse(
            root: Map<String, Any?>,
            items: List<T>,
            requestedPage: Int,
            requestedPerPage: Int,
        ): PagedResponse<T> {
            val dataMap = LaravelJson.asMap(root["data"])
            val meta = LaravelJson.asMap(root["meta"])
                ?: LaravelJson.asMap(dataMap?.get("meta"))
                ?: dataMap
                ?: root

            val currentPage = LaravelJson.intOf(meta, "current_page", "page") ?: requestedPage
            val lastPage = LaravelJson.intOf(meta, "last_page", "total_pages") ?: currentPage
            val perPage = LaravelJson.intOf(meta, "per_page") ?: requestedPerPage
            val total = LaravelJson.intOf(meta, "total") ?: items.size
            return PagedResponse(
                items = items,
                currentPage = currentPage.coerceAtLeast(1),
                lastPage = lastPage.coerceAtLeast(currentPage.coerceAtLeast(1)),
                perPage = perPage.coerceAtLeast(1),
                total = total.coerceAtLeast(items.size),
            )
        }
    }
}
