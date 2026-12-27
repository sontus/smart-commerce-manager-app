package com.example.feature.dashboard.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.QueryMap

@JsonClass(generateAdapter = true)
data class DeviceTokenRequestDto(
    @Json(name = "token") val token: String,
    @Json(name = "platform") val platform: String = "android",
    @Json(name = "device_name") val deviceName: String? = null,
)

/**
 * Exact Laravel 13 Mobile Analytics, Alerts, Subscription, and Push Device Token endpoints.
 */
interface DashboardApiService {

    @GET("mobile/analytics/overview")
    suspend fun getAnalyticsOverview(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("mobile/analytics/sales")
    suspend fun getSalesAnalytics(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("mobile/analytics/purchases")
    suspend fun getPurchasesAnalytics(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("mobile/analytics/inventory")
    suspend fun getInventoryAnalytics(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("mobile/analytics/profitability")
    suspend fun getProfitabilityAnalytics(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("mobile/analytics/cash-flow")
    suspend fun getCashFlowAnalytics(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("mobile/analytics/customers")
    suspend fun getCustomersAnalytics(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("mobile/analytics/branches")
    suspend fun getBranchesAnalytics(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("mobile/analytics/alerts")
    suspend fun getAnalyticsAlerts(): Map<String, Any?>

    @GET("mobile/notifications/unread-count")
    suspend fun getUnreadNotificationCount(): Map<String, Any?>

    @GET("mobile/subscription/current")
    suspend fun getCurrentSubscription(): Map<String, Any?>

    @POST("mobile/notifications/device-tokens")
    suspend fun registerDeviceToken(@Body request: DeviceTokenRequestDto): Map<String, Any?>

    @HTTP(method = "DELETE", path = "mobile/notifications/device-tokens", hasBody = true)
    suspend fun unregisterDeviceToken(@Body request: DeviceTokenRequestDto): Map<String, Any?>
}
