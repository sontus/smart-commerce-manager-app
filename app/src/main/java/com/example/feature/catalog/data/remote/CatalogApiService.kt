package com.example.feature.catalog.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.QueryMap

/**
 * Exact Laravel 13 Products, Categories, Brands, Units, Inventory, Stock Transfers,
 * and Stock Adjustments endpoints from the Smart Commerce Manager API v1 collection.
 */
interface CatalogApiService {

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

    @GET("categories")
    suspend fun getCategories(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("categories")
    suspend fun createCategory(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @GET("brands")
    suspend fun getBrands(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("brands")
    suspend fun createBrand(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @GET("units")
    suspend fun getUnits(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("inventory/stocks")
    suspend fun getInventoryStocks(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("inventory/low-stock")
    suspend fun getLowStock(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("inventory/movements")
    suspend fun getInventoryMovements(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("inventory/valuation")
    suspend fun getInventoryValuation(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("stock-transfers")
    suspend fun getStockTransfers(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("stock-transfers/{id}/post")
    suspend fun postStockTransfer(@Path("id") id: String): Map<String, Any?>

    @POST("stock-transfers/{id}/cancel")
    suspend fun cancelStockTransfer(@Path("id") id: String): Map<String, Any?>

    @GET("stock-adjustments")
    suspend fun getStockAdjustments(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("stock-adjustments/{id}/post")
    suspend fun postStockAdjustment(@Path("id") id: String): Map<String, Any?>

    @POST("stock-adjustments/{id}/cancel")
    suspend fun cancelStockAdjustment(@Path("id") id: String): Map<String, Any?>
}
