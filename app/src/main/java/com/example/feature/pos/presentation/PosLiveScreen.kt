package com.example.feature.pos.presentation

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
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.example.core.network.ApiConfig
import com.example.core.network.LaravelJson
import com.example.core.network.SafeApiExecutor
import com.example.feature.pos.data.remote.PosApiService
import com.example.feature.shell.domain.ModuleCategory
import com.example.feature.shell.domain.ModuleId
import com.example.feature.shell.presentation.DesignPreviewCatalog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ScmTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class PosProductOption(
    val id: String,
    val name: String,
    val sku: String,
    val unitPrice: String,
    val availableStock: String,
)

data class PosCartLine(
    val product: PosProductOption,
    val quantity: Int,
)

data class PosServerCalculation(
    val subtotal: String,
    val taxAmount: String,
    val discountAmount: String,
    val grandTotal: String,
)

data class PosBootstrapData(
    val defaultWarehouseId: String?,
    val defaultFinancialAccountId: String?,
)

@Singleton
class PosRepository @Inject constructor(
    private val posApiService: PosApiService,
    private val safeApiExecutor: SafeApiExecutor,
    private val apiConfig: ApiConfig,
) {
    suspend fun bootstrap(branchId: String?): AppResult<PosBootstrapData> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val query = buildMap { branchId?.let { put("branch_id", it) } }
        return when (val result = safeApiExecutor.execute { posApiService.getPosBootstrap(query) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val data = LaravelJson.unwrapDataMap(result.data)
                val warehouses = LaravelJson.asList(data["warehouses"]).orEmpty().mapNotNull { LaravelJson.asMap(it) }
                val accounts = LaravelJson.asList(data["financial_accounts"])
                    ?: LaravelJson.asList(data["payment_accounts"])
                    ?: emptyList()
                val firstAccount = accounts.mapNotNull { LaravelJson.asMap(it) }.firstOrNull()
                AppResult.Success(
                    PosBootstrapData(
                        defaultWarehouseId = LaravelJson.stringOf(data, "default_warehouse_id", "warehouse_id")
                            ?: LaravelJson.stringOf(warehouses.firstOrNull(), "id"),
                        defaultFinancialAccountId = LaravelJson.stringOf(data, "default_financial_account_id", "financial_account_id")
                            ?: LaravelJson.stringOf(firstAccount, "id"),
                    ),
                )
            }
        }
    }

    suspend fun searchProducts(search: String, branchId: String?): AppResult<List<PosProductOption>> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val query = buildMap {
            if (search.isNotBlank()) put("search", search.trim())
            branchId?.takeIf { it.isNotBlank() }?.let { put("branch_id", it) }
        }
        return when (val result = safeApiExecutor.execute { posApiService.getPosProducts(query) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val list = LaravelJson.unwrapDataList(result.data).mapIndexed { idx, map ->
                    PosProductOption(
                        id = LaravelJson.stringOf(map, "id", "product_id") ?: "pos_$idx",
                        name = LaravelJson.stringOf(map, "name", "product_name") ?: "Product #${idx + 1}",
                        sku = LaravelJson.stringOf(map, "sku", "code") ?: "—",
                        unitPrice = LaravelJson.stringOf(map, "selling_price", "unit_price", "price") ?: "0.00",
                        availableStock = LaravelJson.stringOf(map, "available_stock", "stock_quantity", "stock") ?: "—",
                    )
                }
                AppResult.Success(list)
            }
        }
    }

    suspend fun calculateCartServerSide(
        branchId: String?,
        warehouseId: String?,
        lines: List<PosCartLine>,
    ): AppResult<PosServerCalculation> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val payload = buildMap<String, Any?> {
            branchId?.toIntOrNull()?.let { put("branch_id", it) }
            warehouseId?.toIntOrNull()?.let { put("warehouse_id", it) }
            put("strict_stock", true)
            put(
                "items",
                lines.map { line ->
                    mapOf(
                        "product_id" to (line.product.id.toIntOrNull() ?: line.product.id),
                        "quantity" to line.quantity.toString(),
                        "unit_price" to line.product.unitPrice,
                    )
                },
            )
        }
        return when (val result = safeApiExecutor.execute { posApiService.calculateCart(payload) }) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val data = LaravelJson.unwrapDataMap(result.data)
                val totals = LaravelJson.asMap(data["totals"]) ?: data
                AppResult.Success(
                    PosServerCalculation(
                        subtotal = LaravelJson.stringOf(totals, "subtotal", "sub_total") ?: "0.00",
                        taxAmount = LaravelJson.stringOf(totals, "tax_amount", "tax_total", "tax") ?: "0.00",
                        discountAmount = LaravelJson.stringOf(totals, "discount_amount", "discount_total", "discount") ?: "0.00",
                        grandTotal = LaravelJson.stringOf(totals, "grand_total", "total_amount", "total", "payable_amount") ?: "0.00",
                    ),
                )
            }
        }
    }

    suspend fun checkoutOnline(
        branchId: String?,
        warehouseId: String?,
        financialAccountId: String?,
        paymentMethod: String,
        payableAmount: String,
        lines: List<PosCartLine>,
    ): AppResult<String> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val payload = buildMap<String, Any?> {
            branchId?.toIntOrNull()?.let { put("branch_id", it) }
            warehouseId?.toIntOrNull()?.let { put("warehouse_id", it) }
            put("customer_id", null)
            put(
                "items",
                lines.map { line ->
                    mapOf(
                        "product_id" to (line.product.id.toIntOrNull() ?: line.product.id),
                        "quantity" to line.quantity.toString(),
                        "unit_price" to line.product.unitPrice,
                    )
                },
            )
            put(
                "payments",
                listOf(
                    buildMap<String, Any?> {
                        financialAccountId?.toIntOrNull()?.let { put("financial_account_id", it) }
                        put("payment_method", paymentMethod)
                        put("amount", payableAmount)
                    },
                ),
            )
        }
        // Critical mutation flag ensures timeouts produce ApiError.UncertainOutcome, never fake success
        return when (
            val result = safeApiExecutor.execute(isCriticalMutation = true) {
                posApiService.checkout(payload)
            }
        ) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val data = LaravelJson.unwrapDataMap(result.data)
                val saleObj = LaravelJson.asMap(data["sale"]) ?: data
                val invoiceNo = LaravelJson.stringOf(saleObj, "invoice_number", "reference", "sale_number", "id")
                    ?: "Confirmed"
                AppResult.Success(invoiceNo)
            }
        }
    }
}

data class PosUiState(
    val isLoading: Boolean = false,
    val isCalculating: Boolean = false,
    val isCheckingOut: Boolean = false,
    val searchQuery: String = "",
    val products: List<PosProductOption> = emptyList(),
    val cart: List<PosCartLine> = emptyList(),
    val paymentMethod: String = "cash",
    val warehouseId: String? = null,
    val financialAccountId: String? = null,
    val serverCalculation: PosServerCalculation? = null,
    val lastConfirmedInvoice: String? = null,
    val error: ApiError? = null,
)

@HiltViewModel
class PosViewModel @Inject constructor(
    private val posRepository: PosRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PosUiState())
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

    fun initialize(businessId: String?, branchId: String?, isDesignPreview: Boolean) {
        if (isDesignPreview || businessId.isNullOrBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val boot = posRepository.bootstrap(branchId)
            if (boot is AppResult.Success) {
                _uiState.update {
                    it.copy(
                        warehouseId = boot.data.defaultWarehouseId,
                        financialAccountId = boot.data.defaultFinancialAccountId,
                    )
                }
            }
            when (val res = posRepository.searchProducts(_uiState.value.searchQuery, branchId)) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, products = res.data) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, error = res.error) }
            }
        }
    }

    fun onSearchChanged(query: String, businessId: String?, branchId: String?, isDesignPreview: Boolean) {
        _uiState.update { it.copy(searchQuery = query) }
        if (isDesignPreview || businessId.isNullOrBlank()) return
        viewModelScope.launch {
            when (val res = posRepository.searchProducts(query, branchId)) {
                is AppResult.Success -> _uiState.update { it.copy(products = res.data, error = null) }
                is AppResult.Error -> _uiState.update { it.copy(error = res.error) }
            }
        }
    }

    fun addOrIncrement(product: PosProductOption, branchId: String?) {
        _uiState.update { current ->
            val existing = current.cart.firstOrNull { it.product.id == product.id }
            val updated = if (existing == null) {
                current.cart + PosCartLine(product, 1)
            } else {
                current.cart.map { if (it.product.id == product.id) it.copy(quantity = it.quantity + 1) else it }
            }
            current.copy(cart = updated, serverCalculation = null, error = null)
        }
        calculateWithServer(branchId)
    }

    fun decrement(productId: String, branchId: String?) {
        _uiState.update { current ->
            val updated = current.cart.mapNotNull { line ->
                if (line.product.id != productId) line
                else if (line.quantity > 1) line.copy(quantity = line.quantity - 1)
                else null
            }
            current.copy(cart = updated, serverCalculation = null, error = null)
        }
        if (_uiState.value.cart.isNotEmpty()) {
            calculateWithServer(branchId)
        }
    }

    fun selectPaymentMethod(method: String) {
        _uiState.update { it.copy(paymentMethod = method) }
    }

    fun calculateWithServer(branchId: String?) {
        val state = _uiState.value
        if (state.cart.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCalculating = true, error = null) }
            when (val res = posRepository.calculateCartServerSide(branchId, state.warehouseId, state.cart)) {
                is AppResult.Success -> _uiState.update { it.copy(isCalculating = false, serverCalculation = res.data) }
                is AppResult.Error -> _uiState.update { it.copy(isCalculating = false, error = res.error) }
            }
        }
    }

    fun confirmCheckout(branchId: String?, onConfirmed: (String) -> Unit) {
        val state = _uiState.value
        val calc = state.serverCalculation
        if (state.cart.isEmpty() || calc == null) {
            calculateWithServer(branchId)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingOut = true, error = null) }
            val res = posRepository.checkoutOnline(
                branchId = branchId,
                warehouseId = state.warehouseId,
                financialAccountId = state.financialAccountId,
                paymentMethod = state.paymentMethod,
                payableAmount = calc.grandTotal,
                lines = state.cart,
            )
            when (res) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isCheckingOut = false,
                            cart = emptyList(),
                            serverCalculation = null,
                            lastConfirmedInvoice = res.data,
                        )
                    }
                    onConfirmed("Sale confirmed on server: ${res.data}")
                }
                is AppResult.Error -> {
                    // Never clear cart or fake success on uncertain or failed checkout!
                    _uiState.update { it.copy(isCheckingOut = false, error = res.error) }
                }
            }
        }
    }
}

@Composable
fun PosLiveScreen(
    businessId: String?,
    branchId: String?,
    currencyCode: String,
    isDesignPreview: Boolean,
    onOpenModule: (ModuleId) -> Unit,
    onShowSnackbar: (String, ScmSnackbarTone) -> Unit,
    viewModel: PosViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val salesModules = remember { ModuleId.entries.filter { it.category == ModuleCategory.SALES_POS } }
    val previewSpec = remember { DesignPreviewCatalog.specFor(ModuleId.POS) }
    var showCheckoutConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(businessId, branchId, isDesignPreview) {
        viewModel.initialize(businessId, branchId, isDesignPreview)
    }

    if (showCheckoutConfirm && state.serverCalculation != null) {
        ScmConfirmDialog(
            title = "Confirm Online POS Sale?",
            body = "Server-calculated total: $currencyCode ${state.serverCalculation?.grandTotal} via ${state.paymentMethod.uppercase()}. Protected by Idempotency-Key.",
            confirmLabel = "Complete Sale",
            onConfirm = {
                showCheckoutConfirm = false
                viewModel.confirmCheckout(branchId) { msg ->
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
            onDismiss = { showCheckoutConfirm = false },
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
                .testTag("pos_shell_screen"),
            contentPadding = PaddingValues(ScmSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.mod_pos),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ScmStatusChip(
                            label = stringResource(R.string.pos_online_only_badge),
                            tone = StatusTone.PRIMARY,
                            icon = Icons.Rounded.PointOfSale,
                        )
                    }
                    IconButton(onClick = { viewModel.initialize(businessId, branchId, isDesignPreview) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_retry))
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(salesModules, key = { it.key }) { module ->
                        AssistChip(
                            onClick = { onOpenModule(module) },
                            label = { Text(stringResource(module.titleRes)) },
                            leadingIcon = { Icon(module.icon, contentDescription = null) },
                            modifier = Modifier.testTag("pos_module_${module.key}"),
                        )
                    }
                }
            }

            if (isDesignPreview) {
                item {
                    ScmEmptyStateCard(
                        icon = Icons.Rounded.PointOfSale,
                        title = stringResource(R.string.pos_empty_title),
                        description = stringResource(R.string.pos_empty_body),
                        badgeLabel = stringResource(R.string.preview_badge_sample),
                        badgeTone = StatusTone.WARNING,
                    )
                }
                item {
                    ScmDataTableCard(
                        title = previewSpec.tableTitle,
                        columnHeaders = previewSpec.tableHeaders,
                        rows = previewSpec.tableRows,
                        badgeLabel = stringResource(R.string.preview_badge_sample),
                    )
                }
            } else {
                state.error?.let { err ->
                    item {
                        ScmErrorBanner(
                            error = err,
                            onRetry = { viewModel.initialize(businessId, branchId, false) },
                        )
                    }
                }

                state.lastConfirmedInvoice?.let { inv ->
                    item {
                        ScmSurfaceCard {
                            ScmStatusChip(label = "Confirmed: $inv", tone = StatusTone.SUCCESS)
                        }
                    }
                }

                if (state.cart.isNotEmpty()) {
                    item {
                        ScmSurfaceCard(modifier = Modifier.testTag("pos_cart_card")) {
                            Text(text = "Active Cart (${state.cart.sumOf { it.quantity }} items)", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            state.cart.forEach { line ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(line.product.name, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            "$currencyCode ${line.product.unitPrice}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { viewModel.decrement(line.product.id, branchId) }) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                                        }
                                        Text("${line.quantity}", style = MaterialTheme.typography.titleSmall)
                                        IconButton(onClick = { viewModel.addOrIncrement(line.product, branchId) }) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("cash", "card", "mobile_banking").forEach { method ->
                                    FilterChip(
                                        selected = state.paymentMethod == method,
                                        onClick = { viewModel.selectPaymentMethod(method) },
                                        label = { Text(method.replace("_", " ").uppercase()) },
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val calc = state.serverCalculation
                            if (calc != null) {
                                Text(
                                    text = "Server Total: $currencyCode ${calc.grandTotal} (Tax: ${calc.taxAmount}, Discount: ${calc.discountAmount})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                ScmPrimaryButton(
                                    text = "Checkout ($currencyCode ${calc.grandTotal})",
                                    leadingIcon = Icons.Rounded.ShoppingCartCheckout,
                                    isLoading = state.isCheckingOut,
                                    onClick = { showCheckoutConfirm = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pos_checkout_button"),
                                )
                            } else {
                                ScmSecondaryButton(
                                    text = if (state.isCalculating) "Calculating with Laravel…" else "Calculate Server Total",
                                    onClick = { viewModel.calculateWithServer(branchId) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                item {
                    ScmSearchBar(
                        query = state.searchQuery,
                        onQueryChange = { q -> viewModel.onSearchChanged(q, businessId, branchId, false) },
                        placeholder = "Search POS product name, SKU, or barcode",
                        modifier = Modifier.testTag("pos_search_bar"),
                    )
                }

                if (state.isLoading) {
                    item { ScmListSkeleton(itemCount = 4) }
                } else if (state.products.isEmpty()) {
                    item {
                        ScmEmptyStateCard(
                            icon = Icons.Rounded.PointOfSale,
                            title = "No POS Products Available",
                            description = "Add products or verify stock in your active branch to start selling.",
                        )
                    }
                } else {
                    item { ScmSectionHeader(title = "POS Catalog (${state.products.size})") }
                    items(state.products, key = { it.id }) { prod ->
                        ScmSurfaceCard(onClick = { viewModel.addOrIncrement(prod, branchId) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prod.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "SKU: ${prod.sku} · Stock: ${prod.availableStock}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "$currencyCode ${prod.unitPrice}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
