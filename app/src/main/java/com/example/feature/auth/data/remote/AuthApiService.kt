package com.example.feature.auth.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.GET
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

    @POST("login")
    suspend fun login(@Body request: LoginRequestDto): Map<String, Any?>

    @GET("me")
    suspend fun me(): Map<String, Any?>

    @POST("logout")
    suspend fun logout(): Map<String, Any?>
}
