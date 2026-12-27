package com.example.feature.business.data.remote

import com.example.core.network.ApiHeaders
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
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

@JsonClass(generateAdapter = true)
data class AcceptInvitationRequestDto(
    @Json(name = "token") val token: String,
)

@JsonClass(generateAdapter = true)
data class CreateInvitationRequestDto(
    @Json(name = "email") val email: String,
    @Json(name = "role_id") val roleId: Long,
)

@JsonClass(generateAdapter = true)
data class UpdateMemberRequestDto(
    @Json(name = "role_id") val roleId: Long? = null,
    @Json(name = "status") val status: String,
    @Json(name = "branch_ids") val branchIds: List<Long> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class UpsertRoleRequestDto(
    @Json(name = "name") val name: String,
    @Json(name = "permissions") val permissions: List<String> = emptyList(),
)

/**
 * Complete 22-endpoint Laravel 13 Business, Branch, Members, Invitations, and RBAC service
 * matching Section 02 of the Smart Commerce Manager Postman API v1 collection.
 */
interface BusinessApiService {

    // --- Account-scoped business endpoints (no X-Business-ID header) ---

    @Headers("${ApiHeaders.SKIP_TENANT}: true")
    @GET("businesses")
    suspend fun getBusinesses(): Map<String, Any?>

    @Headers("${ApiHeaders.SKIP_TENANT}: true")
    @POST("businesses")
    suspend fun createBusiness(@Body request: CreateBusinessRequestDto): Map<String, Any?>

    @Headers("${ApiHeaders.SKIP_TENANT}: true")
    @POST("businesses/{businessId}/switch")
    suspend fun switchBusiness(@Path("businessId") businessId: String): Map<String, Any?>

    @Headers("${ApiHeaders.SKIP_TENANT}: true")
    @POST("business/invitations/accept")
    suspend fun acceptInvitation(@Body request: AcceptInvitationRequestDto): Map<String, Any?>

    // --- Tenant-scoped business settings & permissions (requires X-Business-ID) ---

    @GET("business/current")
    suspend fun getCurrentBusiness(): Map<String, Any?>

    @PUT("business/current")
    suspend fun updateCurrentBusiness(@Body request: UpdateBusinessRequestDto): Map<String, Any?>

    @GET("business/permissions/summary")
    suspend fun getPermissionsSummary(): Map<String, Any?>

    // --- Invitations (requires X-Business-ID) ---

    @GET("business/invitations")
    suspend fun getInvitations(): Map<String, Any?>

    @POST("business/invitations")
    suspend fun createInvitation(@Body request: CreateInvitationRequestDto): Map<String, Any?>

    @DELETE("business/invitations/{invitationId}")
    suspend fun deleteInvitation(@Path("invitationId") invitationId: String): Map<String, Any?>

    // --- Team Members (requires X-Business-ID) ---

    @GET("business/members")
    suspend fun getMembers(): Map<String, Any?>

    @PUT("business/members/{memberId}")
    suspend fun updateMember(
        @Path("memberId") memberId: String,
        @Body request: UpdateMemberRequestDto,
    ): Map<String, Any?>

    @DELETE("business/members/{memberId}/role")
    suspend fun removeMemberRole(@Path("memberId") memberId: String): Map<String, Any?>

    @DELETE("business/members/{memberId}")
    suspend fun removeMember(@Path("memberId") memberId: String): Map<String, Any?>

    // --- Roles & Templates (requires X-Business-ID) ---

    @GET("business/roles")
    suspend fun getRoles(): Map<String, Any?>

    @POST("business/roles/sync-templates")
    suspend fun syncRoleTemplates(): Map<String, Any?>

    @POST("business/roles")
    suspend fun createRole(@Body request: UpsertRoleRequestDto): Map<String, Any?>

    @PUT("business/roles/{roleId}")
    suspend fun updateRole(
        @Path("roleId") roleId: String,
        @Body request: UpsertRoleRequestDto,
    ): Map<String, Any?>

    @DELETE("business/roles/{roleId}")
    suspend fun deleteRole(@Path("roleId") roleId: String): Map<String, Any?>

    // --- Branches (requires X-Business-ID) ---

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
