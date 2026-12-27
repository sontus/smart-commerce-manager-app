package com.example.feature.business.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.designsystem.ScmDataListItem
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmListSkeleton
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSnackbarTone
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmTextField
import com.example.core.designsystem.StatusTone
import com.example.feature.business.domain.BranchSummary
import com.example.feature.business.domain.BusinessRepository
import com.example.feature.business.domain.UpsertBranchInput
import com.example.ui.theme.ScmTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BranchManagementUiState(
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val branches: List<BranchSummary> = emptyList(),
    val error: ApiError? = null,
)

@HiltViewModel
class BranchManagementViewModel @Inject constructor(
    private val businessRepository: BusinessRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BranchManagementUiState())
    val uiState: StateFlow<BranchManagementUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = businessRepository.refreshBranches()) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, branches = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, error = result.error) }
            }
        }
    }

    fun createBranch(input: UpsertBranchInput, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val result = businessRepository.createBranch(input)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refresh()
                    onSuccess("Branch ${result.data.name} created.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = result.error) }
            }
        }
    }

    fun updateBranch(branchId: String, input: UpsertBranchInput, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null) }
            when (val result = businessRepository.updateBranch(branchId, input)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refresh()
                    onSuccess("Branch ${result.data.name} updated.")
                }
                is AppResult.Error -> _uiState.update { it.copy(isSubmitting = false, error = result.error) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchManagementScreen(
    activeBranchId: String?,
    onSelectBranch: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onShowSnackbar: (String, ScmSnackbarTone) -> Unit,
    viewModel: BranchManagementViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editingBranch by remember { mutableStateOf<BranchSummary?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog || editingBranch != null) {
        BranchEditorDialog(
            initial = editingBranch,
            onDismiss = {
                showCreateDialog = false
                editingBranch = null
            },
            onSave = { input ->
                val target = editingBranch
                showCreateDialog = false
                editingBranch = null
                if (target == null) {
                    viewModel.createBranch(input) { msg -> onShowSnackbar(msg, ScmSnackbarTone.SUCCESS) }
                } else {
                    viewModel.updateBranch(target.id, input) { msg -> onShowSnackbar(msg, ScmSnackbarTone.SUCCESS) }
                }
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text(stringResource(R.string.mod_branch_management)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("branch_mgmt_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_retry))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("branch_create_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Branch")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = ScmTheme.dimens.maxReadableContentWidth)
                    .testTag("branch_management_screen"),
                contentPadding = PaddingValues(
                    start = ScmSpacing.md,
                    end = ScmSpacing.md,
                    top = ScmSpacing.md,
                    bottom = 88.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(ScmSpacing.sm),
            ) {
                state.error?.let { err ->
                    item { ScmErrorBanner(error = err, onRetry = viewModel::refresh) }
                }

                if (state.isLoading) {
                    item { ScmListSkeleton(itemCount = 4) }
                } else if (state.branches.isEmpty()) {
                    item {
                        ScmEmptyStateCard(
                            icon = Icons.Rounded.Storefront,
                            title = "No Branches Yet",
                            description = "Create your first branch to organize stock, POS terminals, and branch-level reports.",
                            actionLabel = "Add Branch",
                            onActionClick = { showCreateDialog = true },
                        )
                    }
                } else {
                    items(state.branches, key = { it.id }) { branch ->
                        val isActive = branch.id == activeBranchId
                        ScmDataListItem(
                            title = branch.name,
                            subtitle = listOf(branch.code, branch.phone, branch.address)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            leadingIcon = Icons.Rounded.Storefront,
                            trailingValue = branch.code,
                            statusLabel = if (isActive) stringResource(R.string.active_badge) else branch.status,
                            statusTone = if (isActive) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                            onClick = {
                                onSelectBranch(branch.id)
                                editingBranch = branch
                            },
                            modifier = Modifier.testTag("branch_item_${branch.id}"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BranchEditorDialog(
    initial: BranchSummary?,
    onDismiss: () -> Unit,
    onSave: (UpsertBranchInput) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var code by remember(initial) { mutableStateOf(initial?.code.orEmpty()) }
    var phone by remember(initial) { mutableStateOf(initial?.phone.orEmpty()) }
    var address by remember(initial) { mutableStateOf(initial?.address.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Create Branch" else "Edit Branch") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScmTextField(value = name, onValueChange = { name = it }, label = "Branch Name")
                ScmTextField(value = code, onValueChange = { code = it }, label = "Branch Code (e.g. DHK-03)")
                ScmTextField(value = phone, onValueChange = { phone = it }, label = "Phone")
                ScmTextField(value = address, onValueChange = { address = it }, label = "Address")
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = if (initial == null) "Create" else "Update",
                enabled = name.isNotBlank() && code.isNotBlank(),
                onClick = {
                    onSave(
                        UpsertBranchInput(
                            name = name,
                            code = code,
                            phone = phone,
                            address = address,
                            status = initial?.status ?: "active",
                        ),
                    )
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
