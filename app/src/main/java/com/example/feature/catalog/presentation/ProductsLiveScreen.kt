package com.example.feature.catalog.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.ScmConfirmDialog
import com.example.core.designsystem.ScmDataTableCard
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmListSkeleton
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSearchBar
import com.example.core.designsystem.ScmSecondaryButton
import com.example.core.designsystem.ScmSectionHeader
import com.example.core.designsystem.ScmSnackbarTone
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.StatusTone
import com.example.feature.catalog.domain.BrandItem
import com.example.feature.catalog.domain.CategoryItem
import com.example.feature.catalog.domain.ProductSearchMode
import com.example.feature.catalog.domain.ProductSortOption
import com.example.feature.catalog.domain.ProductSummaryItem
import com.example.feature.catalog.domain.StockOperationType
import com.example.feature.catalog.domain.StockWorkflowRecord
import com.example.feature.shell.domain.ModuleId
import com.example.feature.shell.presentation.DesignPreviewCatalog
import com.example.ui.theme.ScmTheme

@Composable
fun ProductsLiveScreen(
    businessId: String?,
    currencyCode: String,
    isDesignPreview: Boolean,
    onOpenModule: (ModuleId) -> Unit,
    onShowSnackbar: (String, ScmSnackbarTone) -> Unit,
    initialTab: Int = 0,
    initialInventorySection: InventorySubSection = InventorySubSection.STOCKS,
    productsViewModel: ProductsViewModel = hiltViewModel(),
    inventoryViewModel: InventoryViewModel = hiltViewModel(),
) {
    val productsState by productsViewModel.uiState.collectAsStateWithLifecycle()
    val inventoryState by inventoryViewModel.uiState.collectAsStateWithLifecycle()
    val previewSpec = remember { DesignPreviewCatalog.specFor(ModuleId.PRODUCTS) }

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var editingProduct by remember { mutableStateOf<ProductSummaryItem?>(null) }
    var showProductEditor by remember { mutableStateOf(false) }
    var confirmDeleteProduct by remember { mutableStateOf<ProductSummaryItem?>(null) }

    var editingCategory by remember { mutableStateOf<CategoryItem?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var confirmDeleteCategory by remember { mutableStateOf<CategoryItem?>(null) }

    var editingBrand by remember { mutableStateOf<BrandItem?>(null) }
    var showBrandDialog by remember { mutableStateOf(false) }
    var confirmDeleteBrand by remember { mutableStateOf<BrandItem?>(null) }

    var activeStockMutation by remember { mutableStateOf<StockOperationType?>(null) }
    var showAdjustmentDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var pendingPostAdj by remember { mutableStateOf<StockWorkflowRecord?>(null) }
    var pendingCancelAdj by remember { mutableStateOf<StockWorkflowRecord?>(null) }
    var pendingPostTrf by remember { mutableStateOf<StockWorkflowRecord?>(null) }
    var pendingCancelTrf by remember { mutableStateOf<StockWorkflowRecord?>(null) }

    LaunchedEffect(businessId, isDesignPreview) {
        productsViewModel.initialize(businessId, isDesignPreview)
        inventoryViewModel.initialize(businessId, isDesignPreview, initialInventorySection)
    }

    productsState.selectedProduct?.let { detail ->
        ProductDetailSheet(
            product = detail,
            currencyCode = currencyCode,
            isLoadingDetail = productsState.isLoadingDetail,
            permissions = productsState.permissions,
            onEdit = {
                editingProduct = detail
                productsViewModel.dismissProductDetail()
                productsViewModel.clearFieldErrors()
                showProductEditor = true
            },
            onDelete = {
                confirmDeleteProduct = detail
                productsViewModel.dismissProductDetail()
            },
            onDismiss = productsViewModel::dismissProductDetail,
        )
    }

    if (showProductEditor) {
        ProductEditorDialog(
            initial = editingProduct,
            categories = productsState.categories,
            brands = productsState.brands,
            units = productsState.units,
            fieldErrors = productsState.fieldErrors,
            isSubmitting = productsState.isSubmitting,
            onDismiss = {
                showProductEditor = false
                editingProduct = null
            },
            onSave = { input ->
                val targetId = editingProduct?.id
                productsViewModel.saveProduct(targetId, input) { msg ->
                    showProductEditor = false
                    editingProduct = null
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    confirmDeleteProduct?.let { target ->
        ScmConfirmDialog(
            title = stringResource(R.string.action_delete_product),
            body = "Delete ${target.name} from the Laravel catalog?",
            isDestructive = true,
            onConfirm = {
                confirmDeleteProduct = null
                productsViewModel.deleteProduct(target.id) { msg ->
                    onShowSnackbar(msg, ScmSnackbarTone.WARNING)
                }
            },
            onDismiss = { confirmDeleteProduct = null },
        )
    }

    if (showCategoryDialog) {
        CategoryEditorDialog(
            initial = editingCategory,
            fieldErrors = productsState.fieldErrors,
            isSubmitting = productsState.isSubmitting,
            onDismiss = {
                showCategoryDialog = false
                editingCategory = null
            },
            onSave = { input ->
                val id = editingCategory?.id
                productsViewModel.saveCategory(id, input) { msg ->
                    showCategoryDialog = false
                    editingCategory = null
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    confirmDeleteCategory?.let { cat ->
        ScmConfirmDialog(
            title = "Delete Category",
            body = "Delete category ${cat.name}?",
            isDestructive = true,
            onConfirm = {
                confirmDeleteCategory = null
                productsViewModel.deleteCategory(cat.id) { msg -> onShowSnackbar(msg, ScmSnackbarTone.WARNING) }
            },
            onDismiss = { confirmDeleteCategory = null },
        )
    }

    if (showBrandDialog) {
        BrandEditorDialog(
            initial = editingBrand,
            fieldErrors = productsState.fieldErrors,
            isSubmitting = productsState.isSubmitting,
            onDismiss = {
                showBrandDialog = false
                editingBrand = null
            },
            onSave = { input ->
                val id = editingBrand?.id
                productsViewModel.saveBrand(id, input) { msg ->
                    showBrandDialog = false
                    editingBrand = null
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    confirmDeleteBrand?.let { brand ->
        ScmConfirmDialog(
            title = "Delete Brand",
            body = "Delete brand ${brand.name}?",
            isDestructive = true,
            onConfirm = {
                confirmDeleteBrand = null
                productsViewModel.deleteBrand(brand.id) { msg -> onShowSnackbar(msg, ScmSnackbarTone.WARNING) }
            },
            onDismiss = { confirmDeleteBrand = null },
        )
    }

    activeStockMutation?.let { opType ->
        StockMutationDialog(
            operationType = opType,
            warehouses = inventoryState.warehouses,
            defaultWarehouseId = inventoryState.selectedWarehouseId,
            fieldErrors = inventoryState.fieldErrors,
            isSubmitting = inventoryState.isSubmitting,
            onDismiss = { activeStockMutation = null },
            onSubmit = { input ->
                inventoryViewModel.submitStockMutation(input) { msg ->
                    activeStockMutation = null
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    if (showAdjustmentDialog) {
        CreateAdjustmentDialog(
            warehouses = inventoryState.warehouses,
            defaultWarehouseId = inventoryState.selectedWarehouseId,
            fieldErrors = inventoryState.fieldErrors,
            isSubmitting = inventoryState.isSubmitting,
            onDismiss = { showAdjustmentDialog = false },
            onSubmit = { input ->
                inventoryViewModel.createStockAdjustment(input) { msg ->
                    showAdjustmentDialog = false
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    if (showTransferDialog) {
        CreateTransferDialog(
            warehouses = inventoryState.warehouses,
            fieldErrors = inventoryState.fieldErrors,
            isSubmitting = inventoryState.isSubmitting,
            onDismiss = { showTransferDialog = false },
            onSubmit = { input ->
                inventoryViewModel.createStockTransfer(input) { msg ->
                    showTransferDialog = false
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    pendingPostAdj?.let { adj ->
        ScmConfirmDialog(
            title = stringResource(R.string.confirm_post_adjustment_title),
            body = "Post adjustment ${adj.referenceNo} on the backend? Stock balances will update via server ledger.",
            onConfirm = {
                pendingPostAdj = null
                inventoryViewModel.postStockAdjustment(adj.id) { msg -> onShowSnackbar(msg, ScmSnackbarTone.SUCCESS) }
            },
            onDismiss = { pendingPostAdj = null },
        )
    }

    pendingCancelAdj?.let { adj ->
        ScmConfirmDialog(
            title = "Cancel Stock Adjustment",
            body = "Cancel draft adjustment ${adj.referenceNo}?",
            isDestructive = true,
            onConfirm = {
                pendingCancelAdj = null
                inventoryViewModel.cancelStockAdjustment(adj.id) { msg -> onShowSnackbar(msg, ScmSnackbarTone.WARNING) }
            },
            onDismiss = { pendingCancelAdj = null },
        )
    }

    pendingPostTrf?.let { trf ->
        ScmConfirmDialog(
            title = stringResource(R.string.confirm_post_transfer_title),
            body = "Post transfer ${trf.referenceNo} (${trf.title})? Backend warehouses will be updated atomically.",
            onConfirm = {
                pendingPostTrf = null
                inventoryViewModel.postStockTransfer(trf.id) { msg -> onShowSnackbar(msg, ScmSnackbarTone.SUCCESS) }
            },
            onDismiss = { pendingPostTrf = null },
        )
    }

    pendingCancelTrf?.let { trf ->
        ScmConfirmDialog(
            title = "Cancel Stock Transfer",
            body = "Cancel draft transfer ${trf.referenceNo}?",
            isDestructive = true,
            onConfirm = {
                pendingCancelTrf = null
                inventoryViewModel.cancelStockTransfer(trf.id) { msg -> onShowSnackbar(msg, ScmSnackbarTone.WARNING) }
            },
            onDismiss = { pendingCancelTrf = null },
        )
    }

    val tabLabels = listOf(
        stringResource(R.string.mod_products),
        stringResource(R.string.mod_categories_brands),
        stringResource(R.string.mod_inventory),
    )

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(
            selectedTabIndex = activeTab,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            tabLabels.forEachIndexed { idx, label ->
                Tab(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    text = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("catalog_tab_$idx"),
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = ScmTheme.dimens.maxReadableContentWidth)
                    .testTag("products_shell_screen"),
                contentPadding = PaddingValues(ScmSpacing.md),
                verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
            ) {
                if (isDesignPreview) {
                    item {
                        ScmDataTableCard(
                            title = previewSpec.tableTitle,
                            columnHeaders = previewSpec.tableHeaders,
                            rows = previewSpec.tableRows,
                            badgeLabel = stringResource(R.string.preview_badge_sample),
                        )
                    }
                    return@LazyColumn
                }

                when (activeTab) {
                    0 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${productsState.totalProducts} ${stringResource(R.string.mod_products)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                if (productsState.permissions.canCreateProduct) {
                                    IconButton(
                                        onClick = {
                                            editingProduct = null
                                            productsViewModel.clearFieldErrors()
                                            showProductEditor = true
                                        },
                                        modifier = Modifier.testTag("products_add_button"),
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_create_product))
                                    }
                                }
                                IconButton(onClick = { productsViewModel.loadProducts(reset = true) }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_retry))
                                }
                            }
                        }

                        item {
                            ScmSearchBar(
                                query = productsState.filter.searchQuery,
                                onQueryChange = productsViewModel::updateSearchQuery,
                                placeholder = when (productsState.filter.searchMode) {
                                    ProductSearchMode.ALL -> stringResource(R.string.search_products_all)
                                    ProductSearchMode.SKU -> stringResource(R.string.search_products_sku)
                                    ProductSearchMode.BARCODE -> stringResource(R.string.search_products_barcode)
                                },
                                modifier = Modifier.testTag("products_search_bar"),
                            )
                        }

                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ProductSearchMode.entries, key = { it.name }) { mode ->
                                    FilterChip(
                                        selected = productsState.filter.searchMode == mode,
                                        onClick = { productsViewModel.updateSearchMode(mode) },
                                        label = { Text(mode.label) },
                                        modifier = Modifier.testTag("search_mode_${mode.name.lowercase()}"),
                                    )
                                }
                                items(ProductSortOption.entries, key = { it.name }) { sortOpt ->
                                    FilterChip(
                                        selected = productsState.filter.sortOption == sortOpt,
                                        onClick = { productsViewModel.updateSortOption(sortOpt) },
                                        label = { Text(sortOpt.label) },
                                        modifier = Modifier.testTag("sort_opt_${sortOpt.name.lowercase()}"),
                                    )
                                }
                            }
                        }

                        if (productsState.categories.isNotEmpty() || productsState.brands.isNotEmpty()) {
                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item(key = "filter_clear") {
                                        FilterChip(
                                            selected = productsState.filter.categoryId == null && productsState.filter.brandId == null,
                                            onClick = productsViewModel::clearFilters,
                                            label = { Text("All") },
                                        )
                                    }
                                    items(productsState.categories.take(8), key = { "fcat_${it.id}" }) { cat ->
                                        FilterChip(
                                            selected = productsState.filter.categoryId == cat.id,
                                            onClick = {
                                                productsViewModel.updateCategoryFilter(
                                                    if (productsState.filter.categoryId == cat.id) null else cat.id,
                                                )
                                            },
                                            label = { Text(cat.name) },
                                        )
                                    }
                                    items(productsState.brands.take(8), key = { "fbr_${it.id}" }) { brand ->
                                        FilterChip(
                                            selected = productsState.filter.brandId == brand.id,
                                            onClick = {
                                                productsViewModel.updateBrandFilter(
                                                    if (productsState.filter.brandId == brand.id) null else brand.id,
                                                )
                                            },
                                            label = { Text(brand.name) },
                                        )
                                    }
                                }
                            }
                        }

                        productsState.error?.let { err ->
                            item {
                                ScmErrorBanner(error = err, onRetry = { productsViewModel.loadProducts(reset = true) })
                            }
                        }

                        if (productsState.isLoading) {
                            item { ScmListSkeleton(itemCount = 4) }
                        } else if (productsState.products.isEmpty()) {
                            item {
                                ScmEmptyStateCard(
                                    icon = Icons.Rounded.Inventory2,
                                    title = stringResource(R.string.mod_products),
                                    description = stringResource(R.string.products_empty_live_body),
                                    actionLabel = if (productsState.permissions.canCreateProduct) {
                                        stringResource(R.string.action_create_product)
                                    } else null,
                                    onActionClick = {
                                        editingProduct = null
                                        showProductEditor = true
                                    },
                                )
                            }
                        } else {
                            items(productsState.products, key = { it.id }) { product ->
                                ScmProductCard(
                                    product = product,
                                    currencyCode = currencyCode,
                                    onClick = { productsViewModel.openProductDetail(product) },
                                )
                            }
                            item {
                                ScmPaginationBar(
                                    currentPage = productsState.currentPage,
                                    lastPage = productsState.lastPage,
                                    totalItems = productsState.totalProducts,
                                    isLoadingMore = productsState.isLoadingMore,
                                    onLoadMore = { productsViewModel.loadProducts(reset = false) },
                                )
                            }
                        }
                    }

                    1 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (productsState.permissions.canManageCategories) {
                                    ScmPrimaryButton(
                                        text = "Add Category",
                                        leadingIcon = Icons.Rounded.Category,
                                        onClick = {
                                            editingCategory = null
                                            productsViewModel.clearFieldErrors()
                                            showCategoryDialog = true
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("add_category_button"),
                                    )
                                }
                                if (productsState.permissions.canManageBrands) {
                                    ScmSecondaryButton(
                                        text = "Add Brand",
                                        leadingIcon = Icons.Rounded.Label,
                                        onClick = {
                                            editingBrand = null
                                            productsViewModel.clearFieldErrors()
                                            showBrandDialog = true
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("add_brand_button"),
                                    )
                                }
                            }
                        }

                        item { ScmSectionHeader(title = "Categories (${productsState.categories.size})") }
                        if (productsState.categories.isEmpty()) {
                            item {
                                ScmEmptyStateCard(
                                    icon = Icons.Rounded.Category,
                                    title = "No Categories",
                                    description = "Create categories to organize products and filter reports.",
                                )
                            }
                        } else {
                            items(productsState.categories, key = { "cat_${it.id}" }) { cat ->
                                ScmSurfaceCard(modifier = Modifier.testTag("category_card_${cat.id}")) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cat.name, style = MaterialTheme.typography.titleSmall)
                                            if (cat.description.isNotBlank()) {
                                                Text(cat.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            ScmStatusChip(
                                                label = if (cat.isActive) "Active" else "Inactive",
                                                tone = if (cat.isActive) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                                            )
                                        }
                                        if (productsState.permissions.canManageCategories) {
                                            Row {
                                                IconButton(onClick = {
                                                    editingCategory = cat
                                                    showCategoryDialog = true
                                                }) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit Category")
                                                }
                                                IconButton(onClick = { confirmDeleteCategory = cat }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Category", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item { ScmSectionHeader(title = "Brands (${productsState.brands.size})") }
                        if (productsState.brands.isEmpty()) {
                            item {
                                ScmEmptyStateCard(
                                    icon = Icons.Rounded.Label,
                                    title = "No Brands",
                                    description = "Create brands to group products by manufacturer.",
                                )
                            }
                        } else {
                            items(productsState.brands, key = { "br_${it.id}" }) { brand ->
                                ScmSurfaceCard(modifier = Modifier.testTag("brand_card_${brand.id}")) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(brand.name, style = MaterialTheme.typography.titleSmall)
                                            if (brand.description.isNotBlank()) {
                                                Text(brand.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            ScmStatusChip(
                                                label = if (brand.isActive) "Active" else "Inactive",
                                                tone = if (brand.isActive) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                                            )
                                        }
                                        if (productsState.permissions.canManageBrands) {
                                            Row {
                                                IconButton(onClick = {
                                                    editingBrand = brand
                                                    showBrandDialog = true
                                                }) {
                                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit Brand")
                                                }
                                                IconButton(onClick = { confirmDeleteBrand = brand }) {
                                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Brand", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> inventoryManagementItems(
                        state = inventoryState,
                        currencyCode = currencyCode,
                        onSelectWarehouse = inventoryViewModel::selectWarehouse,
                        onSelectSection = inventoryViewModel::selectSection,
                        onOpenStockOperation = { op ->
                            inventoryViewModel.clearFieldErrors()
                            activeStockMutation = op
                        },
                        onOpenCreateAdjustment = {
                            inventoryViewModel.clearFieldErrors()
                            showAdjustmentDialog = true
                        },
                        onOpenCreateTransfer = {
                            inventoryViewModel.clearFieldErrors()
                            showTransferDialog = true
                        },
                        onConfirmPostAdjustment = { pendingPostAdj = it },
                        onConfirmCancelAdjustment = { pendingCancelAdj = it },
                        onConfirmPostTransfer = { pendingPostTrf = it },
                        onConfirmCancelTransfer = { pendingCancelTrf = it },
                        onLoadMore = { inventoryViewModel.loadActiveSection(reset = false) },
                        onRetry = { inventoryViewModel.refreshAll() },
                    )
                }
            }
        }
    }
}
