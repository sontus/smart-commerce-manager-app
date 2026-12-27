package com.example.feature.catalog.domain

import com.example.core.common.PermissionChecker
import com.example.core.network.SortDirection

enum class ProductSearchMode(val label: String) {
    ALL("All"),
    SKU("SKU"),
    BARCODE("Barcode"),
}

enum class ProductSortOption(
    val label: String,
    val sortBy: String,
    val direction: SortDirection,
) {
    NEWEST("Newest", "created_at", SortDirection.DESC),
    NAME_ASC("Name A–Z", "name", SortDirection.ASC),
    PRICE_ASC("Price Low–High", "selling_price", SortDirection.ASC),
    PRICE_DESC("Price High–Low", "selling_price", SortDirection.DESC),
    STOCK_ASC("Lowest Stock", "stock_quantity", SortDirection.ASC),
}

data class ProductFilterState(
    val searchQuery: String = "",
    val searchMode: ProductSearchMode = ProductSearchMode.ALL,
    val categoryId: String? = null,
    val brandId: String? = null,
    val activeOnly: Boolean? = null,
    val sortOption: ProductSortOption = ProductSortOption.NEWEST,
)

data class ProductVariantItem(
    val id: String,
    val name: String,
    val sku: String,
    val barcode: String,
    val purchasePrice: String,
    val sellingPrice: String,
    val wholesalePrice: String,
    val stockQuantity: String,
    val isActive: Boolean = true,
)

data class ProductSummaryItem(
    val id: String,
    val name: String,
    val sku: String,
    val barcode: String,
    val categoryId: String? = null,
    val categoryName: String = "",
    val brandId: String? = null,
    val brandName: String = "",
    val unitId: String? = null,
    val unitName: String = "",
    val productType: String = "standard",
    val description: String = "",
    val purchasePrice: String = "0.00",
    val sellingPrice: String = "0.00",
    val wholesalePrice: String = "",
    val weight: String = "",
    val alertQuantity: String = "0",
    val stockQuantity: String = "0",
    val imageUrl: String? = null,
    val trackInventory: Boolean = true,
    val isActive: Boolean = true,
    val variants: List<ProductVariantItem> = emptyList(),
)

data class UpsertProductInput(
    val name: String,
    val categoryId: Long? = null,
    val brandId: Long? = null,
    val unitId: Long? = null,
    val description: String = "",
    val productType: String = "standard",
    val trackInventory: Boolean = true,
    val isActive: Boolean = true,
    val alertQuantity: String = "5",
    val image: String = "",
    val sku: String = "",
    val barcode: String = "",
    val purchasePrice: String = "0.00",
    val sellingPrice: String = "0.00",
    val wholesalePrice: String = "",
    val weight: String = "",
)

data class CategoryItem(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val description: String = "",
    val isActive: Boolean = true,
    val productsCount: Int = 0,
)

data class UpsertCategoryInput(
    val name: String,
    val parentId: Long? = null,
    val description: String = "",
    val isActive: Boolean = true,
)

data class BrandItem(
    val id: String,
    val name: String,
    val description: String = "",
    val isActive: Boolean = true,
    val productsCount: Int = 0,
)

data class UpsertBrandInput(
    val name: String,
    val description: String = "",
    val isActive: Boolean = true,
)

data class UnitItem(
    val id: String,
    val name: String,
    val shortName: String,
    val allowDecimal: Boolean = true,
    val isActive: Boolean = true,
)

data class WarehouseOption(
    val id: String,
    val name: String,
    val code: String = "",
)

data class InventoryStockItem(
    val id: String,
    val variantId: String,
    val productName: String,
    val variantName: String,
    val sku: String,
    val warehouseId: String,
    val warehouseName: String,
    val quantity: String,
    val alertQuantity: String,
    val isLowStock: Boolean,
)

data class StockMovementItem(
    val id: String,
    val productName: String,
    val sku: String,
    val warehouseName: String,
    val movementType: String,
    val quantityDelta: String,
    val balanceAfter: String,
    val reference: String,
    val note: String,
    val createdAt: String,
)

data class LowStockAlertItem(
    val id: String,
    val variantId: String,
    val productName: String,
    val sku: String,
    val warehouseName: String,
    val currentStock: String,
    val alertLevel: String,
)

data class InventoryValuationSummary(
    val totalValuation: String = "0.00",
    val totalUnits: String = "0",
    val totalSkus: String = "0",
    val lowStockCount: Int = 0,
)

data class StockWorkflowRecord(
    val id: String,
    val referenceNo: String,
    val title: String,
    val subtitle: String,
    val status: String,
    val itemsSummary: String,
    val createdAt: String,
) {
    val isDraftOrPending: Boolean
        get() = status.equals("draft", true) || status.equals("pending", true)
}

enum class StockOperationType {
    STOCK_IN,
    STOCK_OUT,
    OPENING_STOCK,
}

data class StockMutationInput(
    val operationType: StockOperationType,
    val warehouseId: Long,
    val variantId: Long,
    val quantity: String,
    val note: String = "",
)

data class CreateStockAdjustmentInput(
    val warehouseId: Long,
    val reason: String,
    val variantId: Long,
    val quantity: String,
    val adjustmentType: String = "increase",
)

data class CreateStockTransferInput(
    val fromWarehouseId: Long,
    val toWarehouseId: Long,
    val variantId: Long,
    val quantity: String,
    val note: String = "",
)

data class CatalogPermissions(
    val canCreateProduct: Boolean = false,
    val canEditProduct: Boolean = false,
    val canDeleteProduct: Boolean = false,
    val canManageCategories: Boolean = false,
    val canManageBrands: Boolean = false,
    val canOperateStock: Boolean = false,
    val canAdjustStock: Boolean = false,
    val canTransferStock: Boolean = false,
) {
    companion object {
        fun fromGranted(granted: Set<String>): CatalogPermissions = CatalogPermissions(
            canCreateProduct = PermissionChecker.hasAnyPermission(
                granted,
                listOf("products.create", "products.manage", "products.*"),
            ),
            canEditProduct = PermissionChecker.hasAnyPermission(
                granted,
                listOf("products.update", "products.edit", "products.manage", "products.*"),
            ),
            canDeleteProduct = PermissionChecker.hasAnyPermission(
                granted,
                listOf("products.delete", "products.destroy", "products.manage", "products.*"),
            ),
            canManageCategories = PermissionChecker.hasAnyPermission(
                granted,
                listOf("categories.create", "categories.manage", "categories.*", "products.manage", "products.*"),
            ),
            canManageBrands = PermissionChecker.hasAnyPermission(
                granted,
                listOf("brands.create", "brands.manage", "brands.*", "products.manage", "products.*"),
            ),
            canOperateStock = PermissionChecker.hasAnyPermission(
                granted,
                listOf("inventory.stock_in", "inventory.stock_out", "inventory.manage", "inventory.*"),
            ),
            canAdjustStock = PermissionChecker.hasAnyPermission(
                granted,
                listOf("inventory.adjust", "stock_adjustments.create", "stock_adjustments.*", "inventory.*"),
            ),
            canTransferStock = PermissionChecker.hasAnyPermission(
                granted,
                listOf("inventory.transfer", "stock_transfers.create", "stock_transfers.*", "inventory.*"),
            ),
        )
    }
}

object SafeImageUrlValidator {
    fun sanitize(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("https://", ignoreCase = true)) trimmed else null
    }
}
