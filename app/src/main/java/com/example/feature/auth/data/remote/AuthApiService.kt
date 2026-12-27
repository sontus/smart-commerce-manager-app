package com.example.feature.auth.data.remote

import com.example.core.network.ApiHeaders
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class LoginRequestDto(
    @Json(name = "email") val email: String,
    @Json(name = "password") val password: String,
    @Json(name = "device_name") val deviceName: String,
)

/**
 * Exact Laravel 13 Sanctum authentication endpoints from the Smart Commerce Manager API v1 collection.
 */
interface AuthApiService {

    @Headers(
        "${ApiHeaders.SKIP_AUTH}: true",
        "${ApiHeaders.SKIP_TENANT}: true",
    )
    @POST("login")
    suspend fun login(@Body request: LoginRequestDto): Map<String, Any?>

    @Headers("${ApiHeaders.SKIP_TENANT}: true")
    @GET("me")
    suspend fun me(): Map<String, Any?>

    @Headers("${ApiHeaders.SKIP_TENANT}: true")
    @POST("logout")
    suspend fun logout(): Map<String, Any?>
}
