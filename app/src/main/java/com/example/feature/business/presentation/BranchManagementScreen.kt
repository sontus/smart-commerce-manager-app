package com.example.feature.business.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmListSkeleton
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSearchBar
import com.example.core.designsystem.ScmSnackbarTone
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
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
    val searchQuery: String = "",
    val error: ApiError? = null,
    val fieldErrors: Map<String, List<String>> = emptyMap(),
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

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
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
            _uiState.update { it.copy(isSubmitting = true, error = null, fieldErrors = emptyMap()) }
            when (val result = businessRepository.createBranch(input)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refresh()
                    onSuccess("Branch ${result.data.name} created.")
                }
                is AppResult.Error -> {
                    val fields = (result.error as? ApiError.Validation)?.fieldErrors.orEmpty()
                    _uiState.update { it.copy(isSubmitting = false, error = result.error, fieldErrors = fields) }
                }
            }
        }
    }

    fun updateBranch(branchId: String, input: UpsertBranchInput, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, error = null, fieldErrors = emptyMap()) }
            when (val result = businessRepository.updateBranch(branchId, input)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    refresh()
                    onSuccess("Branch ${result.data.name} updated.")
                }
                is AppResult.Error -> {
                    val fields = (result.error as? ApiError.Validation)?.fieldErrors.orEmpty()
                    _uiState.update { it.copy(isSubmitting = false, error = result.error, fieldErrors = fields) }
                }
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

    val filteredBranches = remember(state.branches, state.searchQuery) {
        val q = state.searchQuery.trim()
        if (q.isEmpty()) {
            state.branches
        } else {
            state.branches.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.code.contains(q, ignoreCase = true) ||
                    it.address.contains(q, ignoreCase = true)
            }
        }
    }

    if (showCreateDialog || editingBranch != null) {
        BranchEditorDialog(
            initial = editingBranch,
            fieldErrors = state.fieldErrors,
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
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("branch_create_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.action_add_branch))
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
                item {
                    ScmSearchBar(
                        query = state.searchQuery,
                        onQueryChange = viewModel::onSearchQueryChanged,
                        placeholder = stringResource(R.string.branch_search_placeholder),
                        modifier = Modifier.testTag("branch_search_bar"),
                    )
                }

                state.error?.let { err ->
                    item { ScmErrorBanner(error = err, onRetry = viewModel::refresh) }
                }

                if (state.isLoading) {
                    item { ScmListSkeleton(itemCount = 4) }
                } else if (filteredBranches.isEmpty()) {
                    item {
                        ScmEmptyStateCard(
                            icon = Icons.Rounded.Storefront,
                            title = stringResource(R.string.branches_empty_title),
                            description = stringResource(R.string.branches_empty_body),
                            actionLabel = stringResource(R.string.action_add_branch),
                            onActionClick = { showCreateDialog = true },
                        )
                    }
                } else {
                    items(filteredBranches, key = { it.id }) { branch ->
                        val isActive = branch.id == activeBranchId
                        ScmSurfaceCard(
                            onClick = { onSelectBranch(branch.id) },
                            modifier = Modifier.testTag("branch_item_${branch.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = branch.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    val meta = listOf(branch.code, branch.phone, branch.address)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (isActive) {
                                            ScmStatusChip(
                                                label = stringResource(R.string.active_badge),
                                                tone = StatusTone.SUCCESS,
                                                icon = Icons.Rounded.CheckCircle,
                                            )
                                        }
                                        ScmStatusChip(
                                            label = branch.status,
                                            tone = if (branch.status.equals("active", true)) {
                                                StatusTone.PRIMARY
                                            } else {
                                                StatusTone.WARNING
                                            },
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { editingBranch = branch },
                                    modifier = Modifier.testTag("branch_edit_${branch.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.action_edit_branch),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BranchEditorDialog(
    initial: BranchSummary?,
    fieldErrors: Map<String, List<String>>,
    onDismiss: () -> Unit,
    onSave: (UpsertBranchInput) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var code by remember(initial) { mutableStateOf(initial?.code.orEmpty()) }
    var phone by remember(initial) { mutableStateOf(initial?.phone.orEmpty()) }
    var address by remember(initial) { mutableStateOf(initial?.address.orEmpty()) }
    var status by remember(initial) { mutableStateOf(initial?.status?.ifBlank { "active" } ?: "active") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) {
                    stringResource(R.string.action_add_branch)
                } else {
                    stringResource(R.string.action_edit_branch)
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScmTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.field_branch_name),
                    errorText = fieldErrors["name"]?.firstOrNull(),
                )
                ScmTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = stringResource(R.string.field_branch_code),
                    errorText = fieldErrors["code"]?.firstOrNull(),
                )
                ScmTextField(value = phone, onValueChange = { phone = it }, label = "Phone")
                ScmTextField(value = address, onValueChange = { address = it }, label = "Address")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("active", "inactive").forEach { opt ->
                        FilterChip(
                            selected = status.equals(opt, ignoreCase = true),
                            onClick = { status = opt },
                            label = { Text(opt.replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = if (initial == null) stringResource(R.string.action_create) else stringResource(R.string.action_save),
                enabled = name.isNotBlank() && code.isNotBlank(),
                onClick = {
                    onSave(
                        UpsertBranchInput(
                            name = name,
                            code = code,
                            phone = phone,
                            address = address,
                            status = status,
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
