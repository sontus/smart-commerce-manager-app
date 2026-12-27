package com.example.feature.catalog.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.feature.business.domain.BusinessRepository
import com.example.feature.catalog.data.InventoryRepository
import com.example.feature.catalog.domain.CatalogPermissions
import com.example.feature.catalog.domain.CreateStockAdjustmentInput
import com.example.feature.catalog.domain.CreateStockTransferInput
import com.example.feature.catalog.domain.InventoryStockItem
import com.example.feature.catalog.domain.InventoryValuationSummary
import com.example.feature.catalog.domain.LowStockAlertItem
import com.example.feature.catalog.domain.StockMovementItem
import com.example.feature.catalog.domain.StockMutationInput
import com.example.feature.catalog.domain.StockWorkflowRecord
import com.example.feature.catalog.domain.WarehouseOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

enum class InventorySubSection(val index: Int) {
    STOCKS(0),
    LOW_STOCK(1),
    MOVEMENTS(2),
    ADJUSTMENTS(3),
    TRANSFERS(4),
}

data class InventoryUiState(
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isSubmitting: Boolean = false,
    val selectedSection: InventorySubSection = InventorySubSection.STOCKS,
    val warehouses: List<WarehouseOption> = emptyList(),
    val selectedWarehouseId: String? = null,
    val valuation: InventoryValuationSummary? = null,
    val stocks: List<InventoryStockItem> = emptyList(),
    val lowStockAlerts: List<LowStockAlertItem> = emptyList(),
    val movements: List<StockMovementItem> = emptyList(),
    val adjustments: List<StockWorkflowRecord> = emptyList(),
    val transfers: List<StockWorkflowRecord> = emptyList(),
    val currentPage: Int = 1,
    val lastPage: Int = 1,
    val totalRecords: Int = 0,
    val permissions: CatalogPermissions = CatalogPermissions(),
    val error: ApiError? = null,
    val fieldErrors: Map<String, List<String>> = emptyMap(),
)

@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val inventoryRepository: InventoryRepository,
    private val businessRepository: BusinessRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InventoryUiState())
    val uiState: StateFlow<InventoryUiState> = _uiState.asStateFlow()

    private val mutationLock = AtomicBoolean(false)
    private var activeBusinessId: String? = null

    init {
        viewModelScope.launch {
            businessRepository.activePermissionsFlow.collect { granted ->
                _uiState.update { it.copy(permissions = CatalogPermissions.fromGranted(granted)) }
            }
        }
    }

    fun initialize(businessId: String?, isDesignPreview: Boolean, initialSection: InventorySubSection? = null) {
        if (initialSection != null) {
            _uiState.update { it.copy(selectedSection = initialSection) }
        }
        if (isDesignPreview || businessId.isNullOrBlank()) return
        val changed = activeBusinessId != businessId
        activeBusinessId = businessId
        if (changed || _uiState.value.warehouses.isEmpty()) {
            refreshAll(resetWarehouse = changed)
        }
    }

    fun selectSection(section: InventorySubSection) {
        _uiState.update { it.copy(selectedSection = section, error = null) }
        loadActiveSection(reset = true)
    }

    fun selectWarehouse(warehouseId: String?) {
        _uiState.update { it.copy(selectedWarehouseId = warehouseId, error = null) }
        refreshValuationAndActiveSection()
    }

    fun clearFieldErrors() {
        _uiState.update { it.copy(fieldErrors = emptyMap(), error = null) }
    }

    fun refreshAll(resetWarehouse: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    error = null,
                    selectedWarehouseId = if (resetWarehouse) null else it.selectedWarehouseId,
                )
            }
            val whDeferred = async { inventoryRepository.fetchWarehouses() }
            val valDeferred = async { inventoryRepository.fetchValuation(_uiState.value.selectedWarehouseId) }
            val whResult = whDeferred.await()
            val valResult = valDeferred.await()

            _uiState.update { state ->
                state.copy(
                    warehouses = (whResult as? AppResult.Success)?.data ?: state.warehouses,
                    valuation = (valResult as? AppResult.Success)?.data ?: state.valuation,
                )
            }
            loadActiveSection(reset = true)
        }
    }

    private fun refreshValuationAndActiveSection() {
        viewModelScope.launch {
            val valResult = inventoryRepository.fetchValuation(_uiState.value.selectedWarehouseId)
            if (valResult is AppResult.Success) {
                _uiState.update { it.copy(valuation = valResult.data) }
            }
            loadActiveSection(reset = true)
        }
    }

    fun loadActiveSection(reset: Boolean = true) {
        val current = _uiState.value
        val targetPage = if (reset) 1 else current.currentPage + 1
        if (!reset && (current.isLoadingMore || current.currentPage >= current.lastPage)) return

        viewModelScope.launch {
            _uiState.update {
                if (reset) it.copy(isLoading = true, error = null) else it.copy(isLoadingMore = true, error = null)
            }
            val whId = _uiState.value.selectedWarehouseId
            when (_uiState.value.selectedSection) {
                InventorySubSection.STOCKS -> {
                    when (val res = inventoryRepository.fetchStocks(warehouseId = whId, page = targetPage)) {
                        is AppResult.Success -> _uiState.update { s ->
                            val merged = if (reset) res.data.items else (s.stocks + res.data.items).distinctBy { it.id }
                            s.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                stocks = merged,
                                currentPage = res.data.currentPage,
                                lastPage = res.data.lastPage,
                                totalRecords = res.data.total,
                            )
                        }
                        is AppResult.Error -> _uiState.update { it.copy(isLoading = false, isLoadingMore = false, error = res.error) }
                    }
                }
                InventorySubSection.LOW_STOCK -> {
                    when (val res = inventoryRepository.fetchLowStockAlerts(warehouseId = whId, page = targetPage)) {
                        is AppResult.Success -> _uiState.update { s ->
                            val merged = if (reset) res.data.items else (s.lowStockAlerts + res.data.items).distinctBy { it.id }
                            s.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                lowStockAlerts = merged,
                                currentPage = res.data.currentPage,
                                lastPage = res.data.lastPage,
                                totalRecords = res.data.total,
                            )
                        }
                        is AppResult.Error -> _uiState.update { it.copy(isLoading = false, isLoadingMore = false, error = res.error) }
                    }
                }
                InventorySubSection.MOVEMENTS -> {
                    when (val res = inventoryRepository.fetchMovements(warehouseId = whId, page = targetPage)) {
                        is AppResult.Success -> _uiState.update { s ->
                            val merged = if (reset) res.data.items else (s.movements + res.data.items).distinctBy { it.id }
                            s.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                movements = merged,
                                currentPage = res.data.currentPage,
                                lastPage = res.data.lastPage,
                                totalRecords = res.data.total,
                            )
                        }
                        is AppResult.Error -> _uiState.update { it.copy(isLoading = false, isLoadingMore = false, error = res.error) }
                    }
                }
                InventorySubSection.ADJUSTMENTS -> {
                    when (val res = inventoryRepository.fetchStockAdjustments(warehouseId = whId, page = targetPage)) {
                        is AppResult.Success -> _uiState.update { s ->
                            val merged = if (reset) res.data.items else (s.adjustments + res.data.items).distinctBy { it.id }
                            s.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                adjustments = merged,
                                currentPage = res.data.currentPage,
                                lastPage = res.data.lastPage,
                                totalRecords = res.data.total,
                            )
                        }
                        is AppResult.Error -> _uiState.update { it.copy(isLoading = false, isLoadingMore = false, error = res.error) }
                    }
                }
                InventorySubSection.TRANSFERS -> {
                    when (val res = inventoryRepository.fetchStockTransfers(warehouseId = whId, page = targetPage)) {
                        is AppResult.Success -> _uiState.update { s ->
                            val merged = if (reset) res.data.items else (s.transfers + res.data.items).distinctBy { it.id }
                            s.copy(
                                isLoading = false,
                                isLoadingMore = false,
                                transfers = merged,
                                currentPage = res.data.currentPage,
                                lastPage = res.data.lastPage,
                                totalRecords = res.data.total,
                            )
                        }
                        is AppResult.Error -> _uiState.update { it.copy(isLoading = false, isLoadingMore = false, error = res.error) }
                    }
                }
            }
        }
    }

    fun submitStockMutation(input: StockMutationInput, onSuccess: (String) -> Unit) {
        runGuardedMutation(
            action = { inventoryRepository.submitStockMutation(input) },
            onSuccess = onSuccess,
        )
    }

    fun createStockAdjustment(input: CreateStockAdjustmentInput, onSuccess: (String) -> Unit) {
        runGuardedMutation(
            action = { inventoryRepository.createStockAdjustment(input) },
            onSuccess = onSuccess,
        )
    }

    fun postStockAdjustment(id: String, onSuccess: (String) -> Unit) {
        runGuardedMutation(
            action = { inventoryRepository.postStockAdjustment(id) },
            onSuccess = onSuccess,
        )
    }

    fun cancelStockAdjustment(id: String, onSuccess: (String) -> Unit) {
        runGuardedMutation(
            action = { inventoryRepository.cancelStockAdjustment(id) },
            onSuccess = onSuccess,
        )
    }

    fun createStockTransfer(input: CreateStockTransferInput, onSuccess: (String) -> Unit) {
        runGuardedMutation(
            action = { inventoryRepository.createStockTransfer(input) },
            onSuccess = onSuccess,
        )
    }

    fun postStockTransfer(id: String, onSuccess: (String) -> Unit) {
        runGuardedMutation(
            action = { inventoryRepository.postStockTransfer(id) },
            onSuccess = onSuccess,
        )
    }

    fun cancelStockTransfer(id: String, onSuccess: (String) -> Unit) {
        runGuardedMutation(
            action = { inventoryRepository.cancelStockTransfer(id) },
            onSuccess = onSuccess,
        )
    }

    private fun runGuardedMutation(
        action: suspend () -> AppResult<String>,
        onSuccess: (String) -> Unit,
    ) {
        if (!mutationLock.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isSubmitting = true, error = null, fieldErrors = emptyMap()) }
                when (val res = action()) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        refreshValuationAndActiveSection()
                        onSuccess(res.data)
                    }
                    is AppResult.Error -> {
                        val fields = (res.error as? ApiError.Validation)?.fieldErrors.orEmpty()
                        _uiState.update { it.copy(isSubmitting = false, error = res.error, fieldErrors = fields) }
                    }
                }
            } finally {
                mutationLock.set(false)
            }
        }
    }
}
