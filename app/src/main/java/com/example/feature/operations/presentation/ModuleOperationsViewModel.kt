package com.example.feature.operations.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.feature.operations.data.ModuleOperationSnapshot
import com.example.feature.operations.data.OperationsRepository
import com.example.feature.operations.data.QuickCreateKind
import com.example.feature.shell.domain.ModuleId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ModuleOperationsUiState(
    val isLoading: Boolean = false,
    val isActing: Boolean = false,
    val searchQuery: String = "",
    val snapshot: ModuleOperationSnapshot? = null,
    val error: ApiError? = null,
)

@HiltViewModel
class ModuleOperationsViewModel @Inject constructor(
    private val operationsRepository: OperationsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ModuleOperationsUiState())
    val uiState: StateFlow<ModuleOperationsUiState> = _uiState.asStateFlow()

    fun load(module: ModuleId, isDesignPreview: Boolean, search: String = _uiState.value.searchQuery) {
        _uiState.update { it.copy(searchQuery = search, error = null) }
        if (isDesignPreview) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val res = operationsRepository.loadModuleData(module, search)) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, snapshot = res.data) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, error = res.error) }
            }
        }
    }

    fun performAction(
        module: ModuleId,
        recordId: String,
        actionLabel: String,
        onSuccess: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActing = true, error = null) }
            when (val res = operationsRepository.performRecordAction(module, recordId, actionLabel)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isActing = false) }
                    load(module, isDesignPreview = false)
                    onSuccess(res.data)
                }
                is AppResult.Error -> _uiState.update { it.copy(isActing = false, error = res.error) }
            }
        }
    }

    fun punchAttendance(isCheckIn: Boolean, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActing = true, error = null) }
            when (val res = operationsRepository.punchAttendance(isCheckIn)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isActing = false) }
                    load(ModuleId.ATTENDANCE, isDesignPreview = false)
                    onSuccess(res.data)
                }
                is AppResult.Error -> _uiState.update { it.copy(isActing = false, error = res.error) }
            }
        }
    }

    fun markAllNotificationsRead(onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActing = true, error = null) }
            when (val res = operationsRepository.markAllNotificationsRead()) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isActing = false) }
                    load(ModuleId.NOTIFICATIONS, isDesignPreview = false)
                    onSuccess(res.data)
                }
                is AppResult.Error -> _uiState.update { it.copy(isActing = false, error = res.error) }
            }
        }
    }

    fun quickCreate(
        module: ModuleId,
        kind: QuickCreateKind,
        primary: String,
        secondary: String,
        tertiary: String,
        onSuccess: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isActing = true, error = null) }
            when (val res = operationsRepository.submitQuickCreate(kind, primary, secondary, tertiary)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isActing = false) }
                    load(module, isDesignPreview = false)
                    onSuccess(res.data)
                }
                is AppResult.Error -> _uiState.update { it.copy(isActing = false, error = res.error) }
            }
        }
    }
}
