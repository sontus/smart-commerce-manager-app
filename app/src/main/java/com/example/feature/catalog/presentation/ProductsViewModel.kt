package com.example.feature.catalog.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.feature.business.domain.BusinessRepository
import com.example.feature.catalog.data.CatalogRepository
import com.example.feature.catalog.domain.BrandItem
import com.example.feature.catalog.domain.CatalogPermissions
import com.example.feature.catalog.domain.CategoryItem
import com.example.feature.catalog.domain.ProductFilterState
import com.example.feature.catalog.domain.ProductSearchMode
import com.example.feature.catalog.domain.ProductSortOption
import com.example.feature.catalog.domain.ProductSummaryItem
import com.example.feature.catalog.domain.UnitItem
import com.example.feature.catalog.domain.UpsertBrandInput
import com.example.feature.catalog.domain.UpsertCategoryInput
import com.example.feature.catalog.domain.UpsertProductInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

data class ProductsUiState(
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val isSubmitting: Boolean = false,
    val filter: ProductFilterState = ProductFilterState(),
    val products: List<ProductSummaryItem> = emptyList(),
    val currentPage: Int = 1,
    val lastPage: Int = 1,
    val totalProducts: Int = 0,
    val selectedProduct: ProductSummaryItem? = null,
    val categories: List<CategoryItem> = emptyList(),
    val brands: List<BrandItem> = emptyList(),
    val units: List<UnitItem> = emptyList(),
    val permissions: CatalogPermissions = CatalogPermissions(),
    val error: ApiError? = null,
    val fieldErrors: Map<String, List<String>> = emptyMap(),
)

@HiltViewModel
class ProductsViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val businessRepository: BusinessRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProductsUiState())
    val uiState: StateFlow<ProductsUiState> = _uiState.asStateFlow()

    private val mutationLock = AtomicBoolean(false)
    private var activeBusinessId: String? = null

    init {
        viewModelScope.launch {
            businessRepository.activePermissionsFlow.collect { granted ->
                _uiState.update { it.copy(permissions = CatalogPermissions.fromGranted(granted)) }
            }
        }
    }

    fun initialize(businessId: String?, isDesignPreview: Boolean) {
        if (isDesignPreview || businessId.isNullOrBlank()) return
        val businessChanged = activeBusinessId != businessId
        activeBusinessId = businessId
        if (businessChanged || _uiState.value.products.isEmpty()) {
            loadReferenceData()
            loadProducts(reset = true)
        }
    }

    fun loadReferenceData() {
        viewModelScope.launch {
            val catDeferred = async { catalogRepository.fetchCategories() }
            val brandDeferred = async { catalogRepository.fetchBrands() }
            val unitDeferred = async { catalogRepository.fetchUnits() }
            val cats = (catDeferred.await() as? AppResult.Success)?.data
            val brands = (brandDeferred.await() as? AppResult.Success)?.data
            val units = (unitDeferred.await() as? AppResult.Success)?.data
            _uiState.update { state ->
                state.copy(
                    categories = cats ?: state.categories,
                    brands = brands ?: state.brands,
                    units = units ?: state.units,
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(filter = it.filter.copy(searchQuery = query)) }
        loadProducts(reset = true)
    }

    fun updateSearchMode(mode: ProductSearchMode) {
        _uiState.update { it.copy(filter = it.filter.copy(searchMode = mode)) }
        if (_uiState.value.filter.searchQuery.isNotBlank()) {
            loadProducts(reset = true)
        }
    }

    fun updateCategoryFilter(categoryId: String?) {
        _uiState.update { it.copy(filter = it.filter.copy(categoryId = categoryId)) }
        loadProducts(reset = true)
    }

    fun updateBrandFilter(brandId: String?) {
        _uiState.update { it.copy(filter = it.filter.copy(brandId = brandId)) }
        loadProducts(reset = true)
    }

    fun updateActiveFilter(activeOnly: Boolean?) {
        _uiState.update { it.copy(filter = it.filter.copy(activeOnly = activeOnly)) }
        loadProducts(reset = true)
    }

    fun updateSortOption(sortOption: ProductSortOption) {
        _uiState.update { it.copy(filter = it.filter.copy(sortOption = sortOption)) }
        loadProducts(reset = true)
    }

    fun clearFilters() {
        _uiState.update { it.copy(filter = ProductFilterState()) }
        loadProducts(reset = true)
    }

    fun loadProducts(reset: Boolean = true) {
        val current = _uiState.value
        val targetPage = if (reset) 1 else current.currentPage + 1
        if (!reset && (current.isLoadingMore || current.currentPage >= current.lastPage)) return

        viewModelScope.launch {
            _uiState.update {
                if (reset) it.copy(isLoading = true, error = null) else it.copy(isLoadingMore = true, error = null)
            }
            when (val result = catalogRepository.fetchProducts(filter = _uiState.value.filter, page = targetPage)) {
                is AppResult.Success -> {
                    val paged = result.data
                    _uiState.update { state ->
                        val merged = if (reset) {
                            paged.items
                        } else {
                            (state.products + paged.items).distinctBy { it.id }
                        }
                        state.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            products = merged,
                            currentPage = paged.currentPage,
                            lastPage = paged.lastPage,
                            totalProducts = paged.total,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, isLoadingMore = false, error = result.error) }
                }
            }
        }
    }

    fun openProductDetail(product: ProductSummaryItem) {
        _uiState.update { it.copy(selectedProduct = product, isLoadingDetail = true) }
        viewModelScope.launch {
            when (val res = catalogRepository.fetchProductDetail(product.id)) {
                is AppResult.Success -> _uiState.update { it.copy(selectedProduct = res.data, isLoadingDetail = false) }
                is AppResult.Error -> _uiState.update { it.copy(isLoadingDetail = false, error = res.error) }
            }
        }
    }

    fun dismissProductDetail() {
        _uiState.update { it.copy(selectedProduct = null) }
    }

    fun clearFieldErrors() {
        _uiState.update { it.copy(fieldErrors = emptyMap(), error = null) }
    }

    fun saveProduct(
        productId: String?,
        input: UpsertProductInput,
        onSuccess: (String) -> Unit,
    ) {
        if (!mutationLock.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isSubmitting = true, error = null, fieldErrors = emptyMap()) }
                val res = if (productId == null) {
                    catalogRepository.createProduct(input)
                } else {
                    catalogRepository.updateProduct(productId, input)
                }
                when (res) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(isSubmitting = false, selectedProduct = if (productId != null) res.data else it.selectedProduct) }
                        loadProducts(reset = true)
                        onSuccess(if (productId == null) "Product ${res.data.name} created." else "Product ${res.data.name} updated.")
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

    fun deleteProduct(productId: String, onSuccess: (String) -> Unit) {
        if (!mutationLock.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isSubmitting = true, error = null) }
                when (val res = catalogRepository.deleteProduct(productId)) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(isSubmitting = false, selectedProduct = null) }
                        loadProducts(reset = true)
                        onSuccess("Product deleted.")
                    }
                    is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
                }
            } finally {
                mutationLock.set(false)
            }
        }
    }

    fun saveCategory(categoryId: String?, input: UpsertCategoryInput, onSuccess: (String) -> Unit) {
        if (!mutationLock.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isSubmitting = true, error = null, fieldErrors = emptyMap()) }
                val res = if (categoryId == null) {
                    catalogRepository.createCategory(input)
                } else {
                    catalogRepository.updateCategory(categoryId, input)
                }
                when (res) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        loadReferenceData()
                        onSuccess(if (categoryId == null) "Category created." else "Category updated.")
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

    fun deleteCategory(categoryId: String, onSuccess: (String) -> Unit) {
        if (!mutationLock.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isSubmitting = true, error = null) }
                when (val res = catalogRepository.deleteCategory(categoryId)) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        loadReferenceData()
                        onSuccess("Category deleted.")
                    }
                    is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
                }
            } finally {
                mutationLock.set(false)
            }
        }
    }

    fun saveBrand(brandId: String?, input: UpsertBrandInput, onSuccess: (String) -> Unit) {
        if (!mutationLock.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isSubmitting = true, error = null, fieldErrors = emptyMap()) }
                val res = if (brandId == null) {
                    catalogRepository.createBrand(input)
                } else {
                    catalogRepository.updateBrand(brandId, input)
                }
                when (res) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        loadReferenceData()
                        onSuccess(if (brandId == null) "Brand created." else "Brand updated.")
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

    fun deleteBrand(brandId: String, onSuccess: (String) -> Unit) {
        if (!mutationLock.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isSubmitting = true, error = null) }
                when (val res = catalogRepository.deleteBrand(brandId)) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(isSubmitting = false) }
                        loadReferenceData()
                        onSuccess("Brand deleted.")
                    }
                    is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = res.error) }
                }
            } finally {
                mutationLock.set(false)
            }
        }
    }
}
