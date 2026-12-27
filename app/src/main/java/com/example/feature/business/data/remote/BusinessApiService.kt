package com.example.feature.business.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

@JsonClass(generateAdapter = true)
data class CreateBusinessRequestDto(
    @Json(name = "name") val name: String,
    @Json(name = "business_type") val businessType: String,
    @Json(name = "country_code") val countryCode: String,
    @Json(name = "currency") val currency: String,
    @Json(name = "timezone") val timezone: String,
    @Json(name = "branch_name") val branchName: String,
)

@JsonClass(generateAdapter = true)
data class UpdateBusinessRequestDto(
    @Json(name = "name") val name: String,
    @Json(name = "legal_name") val legalName: String? = null,
    @Json(name = "business_type") val businessType: String,
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "email") val email: String? = null,
    @Json(name = "country_code") val countryCode: String,
    @Json(name = "currency") val currency: String,
    @Json(name = "timezone") val timezone: String,
    @Json(name = "tax_number") val taxNumber: String? = null,
    @Json(name = "address") val address: String? = null,
)

@JsonClass(generateAdapter = true)
data class UpsertBranchRequestDto(
    @Json(name = "name") val name: String,
    @Json(name = "code") val code: String,
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "address") val address: String? = null,
    @Json(name = "status") val status: String = "active",
)

/**
 * Exact Laravel 13 Business, Branch, and RBAC endpoints from the Smart Commerce Manager API v1 collection.
 */
interface BusinessApiService {

    @GET("businesses")
    suspend fun getBusinesses(): Map<String, Any?>

    @POST("businesses")
    suspend fun createBusiness(@Body request: CreateBusinessRequestDto): Map<String, Any?>

    @POST("businesses/{businessId}/switch")
    suspend fun switchBusiness(@Path("businessId") businessId: String): Map<String, Any?>

    @GET("business/current")
    suspend fun getCurrentBusiness(): Map<String, Any?>

    @PUT("business/current")
    suspend fun updateCurrentBusiness(@Body request: UpdateBusinessRequestDto): Map<String, Any?>

    @GET("business/permissions/summary")
    suspend fun getPermissionsSummary(): Map<String, Any?>

    @GET("business/branches")
    suspend fun getBranches(): Map<String, Any?>

    @POST("business/branches")
    suspend fun createBranch(@Body request: UpsertBranchRequestDto): Map<String, Any?>

    @PUT("business/branches/{branchId}")
    suspend fun updateBranch(
        @Path("branchId") branchId: String,
        @Body request: UpsertBranchRequestDto,
    ): Map<String, Any?>
}
