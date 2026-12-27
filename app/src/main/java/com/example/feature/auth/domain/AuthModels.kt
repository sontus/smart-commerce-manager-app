package com.example.feature.auth.domain

import com.example.core.common.AppResult
import kotlinx.coroutines.flow.StateFlow

data class UserProfile(
    val id: String,
    val name: String,
    val email: String,
    val roleLabel: String,
    val phone: String? = null,
    val avatarUrl: String? = null,
    val createdAt: String? = null,
    val emailVerified: Boolean = false,
)

sealed interface AuthSessionState {
    data object Checking : AuthSessionState
    data class Unauthenticated(val sessionExpiredNotice: Boolean = false) : AuthSessionState
    data class Authenticated(
        val user: UserProfile,
        val isPrototypeSession: Boolean,
    ) : AuthSessionState
}

data class LoginValidationResult(
    val emailError: EmailValidationError? = null,
    val passwordError: PasswordValidationError? = null,
) {
    val isValid: Boolean get() = emailError == null && passwordError == null
}

enum class EmailValidationError { REQUIRED, INVALID_FORMAT }
enum class PasswordValidationError { REQUIRED, TOO_SHORT }

object AuthFormValidator {
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validate(email: String, password: String): LoginValidationResult {
        val trimmedEmail = email.trim()
        val emailError = when {
            trimmedEmail.isEmpty() -> EmailValidationError.REQUIRED
            !emailRegex.matches(trimmedEmail) -> EmailValidationError.INVALID_FORMAT
            else -> null
        }
        val passwordError = when {
            password.isEmpty() -> PasswordValidationError.REQUIRED
            password.length < 6 -> PasswordValidationError.TOO_SHORT
            else -> null
        }
        return LoginValidationResult(
            emailError = emailError,
            passwordError = passwordError,
        )
    }
}

interface AuthRepository {
    val sessionState: StateFlow<AuthSessionState>
    val isBackendConfigured: Boolean
    suspend fun restoreSession()
    suspend fun signIn(email: String, password: String): AppResult<UserProfile>
    suspend fun refreshProfile(): AppResult<UserProfile>
    suspend fun enterPrototypeInspectionSession()
    suspend fun signOut()
    suspend fun handleSessionExpired()
}
