package com.example.feature.catalog.data.remote

import com.example.core.network.ApiHeaders
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.QueryMap

/**
 * Complete 35-endpoint Laravel 13 Products, Categories, Brands, Units, Inventory,
 * Stock Adjustments, and Stock Transfers API contract matching Sections 03 & 04
 * of the Smart Commerce Manager Postman API v1 collection.
 */
interface CatalogApiService {

    // --- Products (Section 03) ---

    @GET("products")
    suspend fun getProducts(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("products")
    suspend fun createProduct(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @GET("products/{productId}")
    suspend fun getProduct(@Path("productId") productId: String): Map<String, Any?>

    @PUT("products/{productId}")
    suspend fun updateProduct(
        @Path("productId") productId: String,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Map<String, Any?>

    @DELETE("products/{productId}")
    suspend fun deleteProduct(@Path("productId") productId: String): Map<String, Any?>

    // --- Categories (Section 03) ---

    @GET("categories")
    suspend fun getCategories(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("categories")
    suspend fun createCategory(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @PUT("categories/{categoryId}")
    suspend fun updateCategory(
        @Path("categoryId") categoryId: String,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Map<String, Any?>

    @DELETE("categories/{categoryId}")
    suspend fun deleteCategory(@Path("categoryId") categoryId: String): Map<String, Any?>

    // --- Brands (Section 03) ---

    @GET("brands")
    suspend fun getBrands(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("brands")
    suspend fun createBrand(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @PUT("brands/{brandId}")
    suspend fun updateBrand(
        @Path("brandId") brandId: String,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Map<String, Any?>

    @DELETE("brands/{brandId}")
    suspend fun deleteBrand(@Path("brandId") brandId: String): Map<String, Any?>

    // --- Units (Section 03) ---

    @GET("units")
    suspend fun getUnits(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("units")
    suspend fun createUnit(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @PUT("units/{unitId}")
    suspend fun updateUnit(
        @Path("unitId") unitId: String,
        @Body payload: Map<String, @JvmSuppressWildcards Any?>,
    ): Map<String, Any?>

    @DELETE("units/{unitId}")
    suspend fun deleteUnit(@Path("unitId") unitId: String): Map<String, Any?>

    // --- Inventory & Warehouses (Section 04) ---

    @GET("inventory")
    suspend fun getInventoryOverview(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("inventory/stocks")
    suspend fun getInventoryStocks(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @Headers("${ApiHeaders.REQUIRE_IDEMPOTENCY}: true")
    @POST("inventory/opening-stock")
    suspend fun submitOpeningStock(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @Headers("${ApiHeaders.REQUIRE_IDEMPOTENCY}: true")
    @POST("inventory/stock-in")
    suspend fun submitStockIn(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @Headers("${ApiHeaders.REQUIRE_IDEMPOTENCY}: true")
    @POST("inventory/stock-out")
    suspend fun submitStockOut(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @GET("inventory/movements")
    suspend fun getInventoryMovements(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("inventory/low-stock")
    suspend fun getLowStock(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("inventory/valuation")
    suspend fun getInventoryValuation(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    // --- Stock Adjustments (Section 04) ---

    @GET("stock-adjustments")
    suspend fun getStockAdjustments(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @Headers("${ApiHeaders.REQUIRE_IDEMPOTENCY}: true")
    @POST("stock-adjustments")
    suspend fun createStockAdjustment(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @GET("stock-adjustments/{id}")
    suspend fun getStockAdjustment(@Path("id") id: String): Map<String, Any?>

    @Headers("${ApiHeaders.REQUIRE_IDEMPOTENCY}: true")
    @POST("stock-adjustments/{id}/post")
    suspend fun postStockAdjustment(@Path("id") id: String): Map<String, Any?>

    @POST("stock-adjustments/{id}/cancel")
    suspend fun cancelStockAdjustment(@Path("id") id: String): Map<String, Any?>

    // --- Stock Transfers (Section 04) ---

    @GET("stock-transfers")
    suspend fun getStockTransfers(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @Headers("${ApiHeaders.REQUIRE_IDEMPOTENCY}: true")
    @POST("stock-transfers")
    suspend fun createStockTransfer(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @GET("stock-transfers/{id}")
    suspend fun getStockTransfer(@Path("id") id: String): Map<String, Any?>

    @Headers("${ApiHeaders.REQUIRE_IDEMPOTENCY}: true")
    @POST("stock-transfers/{id}/post")
    suspend fun postStockTransfer(@Path("id") id: String): Map<String, Any?>

    @POST("stock-transfers/{id}/cancel")
    suspend fun cancelStockTransfer(@Path("id") id: String): Map<String, Any?>
}
