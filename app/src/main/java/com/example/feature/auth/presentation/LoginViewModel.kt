package com.example.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.network.NetworkMonitor
import com.example.feature.auth.domain.AuthFormValidator
import com.example.feature.auth.domain.AuthRepository
import com.example.feature.auth.domain.EmailValidationError
import com.example.feature.auth.domain.PasswordValidationError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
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
    val isOffline: Boolean = false,
    val isBackendConfigured: Boolean = false,
    val emailError: EmailValidationError? = null,
    val passwordError: PasswordValidationError? = null,
    val serverFieldErrors: Map<String, List<String>> = emptyMap(),
    val apiError: ApiError? = null,
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LoginUiState(
            isOffline = !networkMonitor.isOnline.value,
            isBackendConfigured = authRepository.isBackendConfigured,
        ),
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var activeSignInJob: Job? = null

    init {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                _uiState.update { it.copy(isOffline = !online) }
            }
        }
    }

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
        if (current.isSubmitting || activeSignInJob?.isActive == true) {
            return
        }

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

        if (!networkMonitor.isCurrentlyConnected()) {
            _uiState.update {
                it.copy(
                    isOffline = true,
                    apiError = ApiError.NetworkUnavailable(),
                )
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, apiError = null, serverFieldErrors = emptyMap()) }
        activeSignInJob = viewModelScope.launch {
            try {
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
            } finally {
                _uiState.update { if (it.isSubmitting) it.copy(isSubmitting = false) else it }
            }
        }
    }

    fun onEnterPrototypeMode() {
        if (_uiState.value.isSubmitting || activeSignInJob?.isActive == true) {
            return
        }
        _uiState.update { it.copy(isSubmitting = true, apiError = null) }
        activeSignInJob = viewModelScope.launch {
            try {
                authRepository.enterPrototypeInspectionSession()
            } finally {
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }
}
