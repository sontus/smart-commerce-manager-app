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
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.designsystem.ScmDataListItem
import com.example.core.designsystem.ScmDataTableCard
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmListSkeleton
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSearchBar
import com.example.core.designsystem.ScmSectionHeader
import com.example.core.designsystem.ScmSnackbarTone
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmTextField
import com.example.core.designsystem.StatusTone
import com.example.core.network.ApiConfig
import com.example.core.network.LaravelJson
import com.example.core.network.PageRequest
import com.example.core.network.SafeApiExecutor
import com.example.feature.catalog.data.remote.CatalogApiService
import com.example.feature.shell.domain.ModuleCategory
import com.example.feature.shell.domain.ModuleId
import com.example.feature.shell.presentation.DesignPreviewCatalog
import com.example.ui.theme.ScmTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class ProductSummaryItem(
    val id: String,
    val name: String,
    val sku: String,
    val barcode: String,
    val sellingPrice: String,
    val stockQuantity: String,
    val isActive: Boolean,
)

data class CreateProductInput(
    val name: String,
    val sku: String,
    val barcode: String,
    val purchasePrice: String,
    val sellingPrice: String,
    val alertQuantity: String,
)

@Singleton
class CatalogRepository @Inject constructor(
    private val catalogApiService: CatalogApiService,
    private val safeApiExecutor: SafeApiExecutor,
    private val apiConfig: ApiConfig,
) {
    suspend fun fetchProducts(search: String? = null, page: Int = 1): AppResult<List<ProductSummaryItem>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val query = PageRequest(page = page, perPage = 30, search = search).toQueryMap()
        return when (val result = safeApiExecutor.execute { catalogApiService.getProducts(query) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val list = LaravelJson.unwrapDataList(result.data).mapIndexed { index, map ->
                    ProductSummaryItem(
                        id = LaravelJson.stringOf(map, "id") ?: "prod_$index",
                        name = LaravelJson.stringOf(map, "name", "title") ?: "Unnamed Product",
                        sku = LaravelJson.stringOf(map, "sku", "code") ?: "—",
                        barcode = LaravelJson.stringOf(map, "barcode") ?: "",
                        sellingPrice = LaravelJson.stringOf(map, "selling_price", "price", "retail_price") ?: "0.00",
                        stockQuantity = LaravelJson.stringOf(map, "stock_quantity", "total_stock", "available_stock", "quantity") ?: "—",
                        isActive = LaravelJson.boolOf(map, "is_active") ?: true,
                    )
                }
                AppResult.Success(list)
            }
        }
    }

    suspend fun createProduct(input: CreateProductInput): AppResult<Unit> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val payload = buildMap<String, Any?> {
            put("name", input.name.trim())
            put("product_type", "standard")
            put("track_inventory", true)
            put("is_active", true)
            if (input.sku.isNotBlank()) put("sku", input.sku.trim())
            if (input.barcode.isNotBlank()) put("barcode", input.barcode.trim())
            if (input.purchasePrice.isNotBlank()) put("purchase_price", input.purchasePrice.trim())
            if (input.sellingPrice.isNotBlank()) put("selling_price", input.sellingPrice.trim())
            if (input.alertQuantity.isNotBlank()) put("alert_quantity", input.alertQuantity.trim())
        }
        return when (val result = safeApiExecutor.execute { catalogApiService.createProduct(payload) }) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(Unit)
        }
    }
}

data class ProductsUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val searchQuery: String = "",
    val products: List<ProductSummaryItem> = emptyList(),
    val error: ApiError? = null,
)

@HiltViewModel
class ProductsViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProductsUiState())
    val uiState: StateFlow<ProductsUiState> = _uiState.asStateFlow()

    fun loadProducts(businessId: String?, isDesignPreview: Boolean, query: String = _uiState.value.searchQuery) {
        _uiState.update { it.copy(searchQuery = query, error = null) }
        if (isDesignPreview || businessId.isNullOrBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = catalogRepository.fetchProducts(search = query)) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, products = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, error = result.error) }
            }
        }
    }

    fun createProduct(
        input: CreateProductInput,
        businessId: String?,
        onSuccess: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val result = catalogRepository.createProduct(input)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    loadProducts(businessId = businessId, isDesignPreview = false)
                    onSuccess("Product ${input.name} saved.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = result.error) }
            }
        }
    }
}

@Composable
fun ProductsLiveScreen(
    businessId: String?,
    currencyCode: String,
    isDesignPreview: Boolean,
    onOpenModule: (ModuleId) -> Unit,
    onShowSnackbar: (String, ScmSnackbarTone) -> Unit,
    viewModel: ProductsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val catalogModules = remember {
        ModuleId.entries.filter { it.category == ModuleCategory.CATALOG_INVENTORY }
    }
    val previewSpec = remember { DesignPreviewCatalog.specFor(ModuleId.PRODUCTS) }
    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(businessId, isDesignPreview) {
        viewModel.loadProducts(businessId, isDesignPreview)
    }

    if (showCreateDialog) {
        CreateProductDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { input ->
                showCreateDialog = false
                if (isDesignPreview) {
                    onShowSnackbar("Design preview mode — sign in to save live products.", ScmSnackbarTone.INFO)
                } else {
                    viewModel.createProduct(input, businessId) { msg ->
                        onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                    }
                }
            },
        )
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
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.mod_products),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { showCreateDialog = true }, modifier = Modifier.testTag("products_add_button")) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Product")
                    }
                    IconButton(onClick = { viewModel.loadProducts(businessId, isDesignPreview) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_retry))
                    }
                }
            }

            item {
                ScmSearchBar(
                    query = state.searchQuery,
                    onQueryChange = { q -> viewModel.loadProducts(businessId, isDesignPreview, q) },
                    placeholder = stringResource(R.string.action_search),
                    modifier = Modifier.testTag("products_search_bar"),
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(catalogModules, key = { it.key }) { module ->
                        AssistChip(
                            onClick = { onOpenModule(module) },
                            label = { Text(stringResource(module.titleRes)) },
                            leadingIcon = { Icon(module.icon, contentDescription = null) },
                            modifier = Modifier.testTag("module_row_${module.key}"),
                        )
                    }
                }
            }

            if (isDesignPreview) {
                item {
                    ScmDataTableCard(
                        title = previewSpec.tableTitle,
                        columnHeaders = previewSpec.tableHeaders,
                        rows = previewSpec.tableRows.filter {
                            state.searchQuery.isBlank() ||
                                it.primaryCell.contains(state.searchQuery.trim(), ignoreCase = true)
                        },
                        badgeLabel = stringResource(R.string.preview_badge_sample),
                    )
                }
            } else {
                state.error?.let { err ->
                    item {
                        ScmErrorBanner(
                            error = err,
                            onRetry = { viewModel.loadProducts(businessId, false) },
                        )
                    }
                }

                if (state.isLoading) {
                    item { ScmListSkeleton(itemCount = 4) }
                } else if (state.products.isEmpty()) {
                    item {
                        ScmEmptyStateCard(
                            icon = Icons.Rounded.Inventory2,
                            title = stringResource(R.string.mod_products),
                            description = "No products returned from the Laravel backend for this search.",
                            actionLabel = "Add Product",
                            onActionClick = { showCreateDialog = true },
                        )
                    }
                } else {
                    item {
                        ScmSectionHeader(title = "${state.products.size} Products")
                    }
                    items(state.products, key = { it.id }) { prod ->
                        ScmDataListItem(
                            title = prod.name,
                            subtitle = "SKU: ${prod.sku} · Stock: ${prod.stockQuantity}",
                            leadingIcon = Icons.Rounded.Inventory2,
                            trailingValue = "$currencyCode ${prod.sellingPrice}",
                            statusLabel = if (prod.isActive) "Active" else "Inactive",
                            statusTone = if (prod.isActive) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateProductDialog(
    onDismiss: () -> Unit,
    onSave: (CreateProductInput) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var purchasePrice by remember { mutableStateOf("") }
    var sellingPrice by remember { mutableStateOf("") }
    var alertQty by remember { mutableStateOf("5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Product") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ScmTextField(value = name, onValueChange = { name = it }, label = "Product Name")
                ScmTextField(value = sku, onValueChange = { sku = it }, label = "SKU")
                ScmTextField(value = barcode, onValueChange = { barcode = it }, label = "Barcode (Optional)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScmTextField(value = purchasePrice, onValueChange = { purchasePrice = it }, label = "Cost Price", modifier = Modifier.weight(1f))
                    ScmTextField(value = sellingPrice, onValueChange = { sellingPrice = it }, label = "Selling Price", modifier = Modifier.weight(1f))
                }
                ScmTextField(value = alertQty, onValueChange = { alertQty = it }, label = "Low Stock Alert Qty")
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = "Save",
                enabled = name.isNotBlank() && sellingPrice.isNotBlank(),
                onClick = {
                    onSave(
                        CreateProductInput(
                            name = name,
                            sku = sku,
                            barcode = barcode,
                            purchasePrice = purchasePrice.ifBlank { "0.00" },
                            sellingPrice = sellingPrice,
                            alertQuantity = alertQty,
                        ),
                    )
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
