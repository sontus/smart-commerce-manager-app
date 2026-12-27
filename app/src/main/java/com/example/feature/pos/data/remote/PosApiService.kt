package com.example.feature.pos.data.remote

import com.example.core.network.ApiHeaders
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.QueryMap

/**
 * Exact Laravel 13 Online-Only POS, Sales, Invoices, and Sales Returns endpoints.
 * Critical checkout mutations enforce automatic Idempotency-Key headers via OkHttp interceptor.
 */
interface PosApiService {

    @GET("pos/bootstrap")
    suspend fun getPosBootstrap(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("pos/products")
    suspend fun getPosProducts(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("pos/products/scan")
    suspend fun scanProduct(@QueryMap query: Map<String, String>): Map<String, Any?>

    @GET("pos/customers")
    suspend fun getPosCustomers(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("pos/cart/calculate")
    suspend fun calculateCart(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @Headers("${ApiHeaders.REQUIRE_IDEMPOTENCY}: true")
    @POST("pos/checkout")
    suspend fun checkout(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @GET("sales")
    suspend fun getSales(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("sales/{saleId}/confirm")
    suspend fun confirmSale(@Path("saleId") saleId: String): Map<String, Any?>

    @POST("sales/{saleId}/cancel")
    suspend fun cancelSale(@Path("saleId") saleId: String): Map<String, Any?>

    @GET("sales/{saleId}/invoice")
    suspend fun getSaleInvoice(@Path("saleId") saleId: String): Map<String, Any?>

    @GET("sale-returns")
    suspend fun getSaleReturns(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>
}
