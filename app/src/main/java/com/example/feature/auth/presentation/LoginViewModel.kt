package com.example.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.feature.auth.domain.AuthFormValidator
import com.example.feature.auth.domain.AuthRepository
import com.example.feature.auth.domain.EmailValidationError
import com.example.feature.auth.domain.PasswordValidationError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isSubmitting: Boolean = false,
    val isBackendConfigured: Boolean = false,
    val emailError: EmailValidationError? = null,
    val passwordError: PasswordValidationError? = null,
    val serverFieldErrors: Map<String, List<String>> = emptyMap(),
    val apiError: ApiError? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LoginUiState(isBackendConfigured = authRepository.isBackendConfigured),
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                email = value,
                emailError = null,
                apiError = null,
                serverFieldErrors = state.serverFieldErrors - "email",
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                password = value,
                passwordError = null,
                apiError = null,
                serverFieldErrors = state.serverFieldErrors - "password",
            )
        }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onSignInClicked() {
        val current = _uiState.value
        val validation = AuthFormValidator.validate(current.email, current.password)
        if (!validation.isValid) {
            _uiState.update {
                it.copy(
                    emailError = validation.emailError,
                    passwordError = validation.passwordError,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, apiError = null, serverFieldErrors = emptyMap()) }
            when (val result = authRepository.signIn(current.email.trim(), current.password)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, password = "") }
                }
                is AppResult.Error -> {
                    val fieldErrors = (result.error as? ApiError.Validation)?.fieldErrors.orEmpty()
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            apiError = result.error,
                            serverFieldErrors = fieldErrors,
                        )
                    }
                }
            }
        }
    }

    fun onEnterPrototypeMode() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, apiError = null) }
            authRepository.enterPrototypeInspectionSession()
            _uiState.update { it.copy(isSubmitting = false) }
        }
    }
}
