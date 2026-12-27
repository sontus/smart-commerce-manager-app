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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.core.designsystem.ScmConfirmDialog
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmListSkeleton
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSecondaryButton
import com.example.core.designsystem.ScmSectionHeader
import com.example.core.designsystem.ScmSnackbarTone
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.ScmTextField
import com.example.core.designsystem.StatusTone
import com.example.feature.business.domain.BusinessInvitation
import com.example.feature.business.domain.BusinessMember
import com.example.feature.business.domain.BusinessRepository
import com.example.feature.business.domain.BusinessRole
import com.example.feature.business.domain.CreateBusinessInput
import com.example.feature.business.domain.UpdateBusinessInput
import com.example.navigation.AcceptInvitationDialog
import com.example.ui.theme.ScmTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BusinessManagementUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val name: String = "",
    val legalName: String = "",
    val businessType: String = "retail",
    val phone: String = "",
    val email: String = "",
    val countryCode: String = "BD",
    val currency: String = "BDT",
    val timezone: String = "Asia/Dhaka",
    val taxNumber: String = "",
    val address: String = "",
    val roleName: String = "",
    val subscriptionPlan: String = "",
    val permissions: Set<String> = emptySet(),
    val error: ApiError? = null,
    val fieldErrors: Map<String, List<String>> = emptyMap(),
)

@HiltViewModel
class BusinessManagementViewModel @Inject constructor(
    private val businessRepository: BusinessRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BusinessManagementUiState())
    val uiState: StateFlow<BusinessManagementUiState> = _uiState.asStateFlow()

    init {
        loadCurrentBusiness()
    }

    fun loadCurrentBusiness() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val permissions = businessRepository.activePermissionsFlow.value
            when (val result = businessRepository.fetchCurrentBusinessDetails()) {
                is AppResult.Success -> {
                    val d = result.data
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            name = d.name,
                            legalName = d.legalName,
                            businessType = d.businessType,
                            phone = d.phone,
                            email = d.email,
                            countryCode = d.countryCode,
                            currency = d.currency,
                            timezone = d.timezone,
                            taxNumber = d.taxNumber,
                            address = d.address,
                            roleName = d.roleName,
                            subscriptionPlan = d.subscriptionPlan,
                            permissions = permissions,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = result.error) }
                }
            }
        }
    }

    fun updateField(transform: (BusinessManagementUiState) -> BusinessManagementUiState) {
        _uiState.update { transform(it).copy(error = null, fieldErrors = emptyMap()) }
    }

    fun saveBusiness(onSuccess: (String) -> Unit) {
        val s = _uiState.value
        if (s.name.isBlank()) {
            _uiState.update { it.copy(fieldErrors = mapOf("name" to listOf("Business name is required."))) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, fieldErrors = emptyMap()) }
            val result = businessRepository.updateCurrentBusiness(
                UpdateBusinessInput(
                    name = s.name,
                    legalName = s.legalName,
                    businessType = s.businessType,
                    phone = s.phone,
                    email = s.email,
                    countryCode = s.countryCode,
                    currency = s.currency,
                    timezone = s.timezone,
                    taxNumber = s.taxNumber,
                    address = s.address,
                ),
            )
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSaving = false) }
                    onSuccess("Business settings saved to Laravel backend.")
                }
                is AppResult.Error -> {
                    val fields = (result.error as? ApiError.Validation)?.fieldErrors.orEmpty()
                    _uiState.update { it.copy(isSaving = false, error = result.error, fieldErrors = fields) }
                }
            }
        }
    }

    fun createNewBusiness(input: CreateBusinessInput, onSuccess: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            when (val result = businessRepository.createBusiness(input)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSaving = false) }
                    loadCurrentBusiness()
                    onSuccess("Created and switched to ${result.data.name}.")
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSaving = false, error = result.error) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessManagementScreen(
    onNavigateBack: () -> Unit,
    onShowSnackbar: (String, ScmSnackbarTone) -> Unit,
    viewModel: BusinessManagementViewModel = hiltViewModel(),
    rbacViewModel: BusinessTeamRbacViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rbacState by rbacViewModel.uiState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var showAcceptInviteDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<BusinessMember?>(null) }
    var confirmRemoveMember by remember { mutableStateOf<BusinessMember?>(null) }
    var confirmRemoveRoleMember by remember { mutableStateOf<BusinessMember?>(null) }
    var confirmCancelInvite by remember { mutableStateOf<BusinessInvitation?>(null) }
    var editingRole by remember { mutableStateOf<BusinessRole?>(null) }
    var showCreateRoleDialog by remember { mutableStateOf(false) }
    var confirmDeleteRole by remember { mutableStateOf<BusinessRole?>(null) }

    val tabTitles = listOf(
        stringResource(R.string.business_tab_profile),
        stringResource(R.string.business_tab_members),
        stringResource(R.string.business_tab_invitations),
        stringResource(R.string.business_tab_roles),
    )

    if (showCreateDialog) {
        CreateBusinessDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { input ->
                showCreateDialog = false
                viewModel.createNewBusiness(input) { msg ->
                    rbacViewModel.refreshAll()
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    if (showInviteDialog) {
        InviteMemberDialog(
            roles = rbacState.roles,
            onDismiss = { showInviteDialog = false },
            onInvite = { email, roleId ->
                showInviteDialog = false
                rbacViewModel.sendInvitation(email, roleId) { msg ->
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    if (showAcceptInviteDialog) {
        AcceptInvitationDialog(
            onDismiss = { showAcceptInviteDialog = false },
            onAccept = { token ->
                showAcceptInviteDialog = false
                rbacViewModel.acceptInvitation(token) { msg ->
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    editingMember?.let { member ->
        EditMemberDialog(
            member = member,
            roles = rbacState.roles,
            branches = rbacState.branches,
            onDismiss = { editingMember = null },
            onSave = { input ->
                editingMember = null
                rbacViewModel.updateMember(member.id, input) { msg ->
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    confirmRemoveMember?.let { member ->
        ScmConfirmDialog(
            title = stringResource(R.string.action_remove_member),
            body = "Remove ${member.name} from this business workspace?",
            isDestructive = true,
            onConfirm = {
                confirmRemoveMember = null
                rbacViewModel.removeMember(member.id) { msg ->
                    onShowSnackbar(msg, ScmSnackbarTone.WARNING)
                }
            },
            onDismiss = { confirmRemoveMember = null },
        )
    }

    confirmRemoveRoleMember?.let { member ->
        ScmConfirmDialog(
            title = stringResource(R.string.action_clear_member_role),
            body = "Remove assigned role (${member.roleName}) from ${member.name}?",
            isDestructive = true,
            onConfirm = {
                confirmRemoveRoleMember = null
                rbacViewModel.removeMemberRole(member.id) { msg ->
                    onShowSnackbar(msg, ScmSnackbarTone.INFO)
                }
            },
            onDismiss = { confirmRemoveRoleMember = null },
        )
    }

    confirmCancelInvite?.let { invite ->
        ScmConfirmDialog(
            title = stringResource(R.string.action_cancel_invitation),
            body = "Cancel pending invitation for ${invite.email}?",
            isDestructive = true,
            onConfirm = {
                confirmCancelInvite = null
                rbacViewModel.cancelInvitation(invite.id) { msg ->
                    onShowSnackbar(msg, ScmSnackbarTone.INFO)
                }
            },
            onDismiss = { confirmCancelInvite = null },
        )
    }

    if (showCreateRoleDialog || editingRole != null) {
        RoleEditorDialog(
            initial = editingRole,
            onDismiss = {
                showCreateRoleDialog = false
                editingRole = null
            },
            onSave = { name, perms ->
                val targetId = editingRole?.id
                showCreateRoleDialog = false
                editingRole = null
                rbacViewModel.saveRole(targetId, name, perms) { msg ->
                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    confirmDeleteRole?.let { role ->
        ScmConfirmDialog(
            title = stringResource(R.string.action_delete_role),
            body = "Delete custom role ${role.name}?",
            isDestructive = true,
            onConfirm = {
                confirmDeleteRole = null
                rbacViewModel.deleteRole(role.id) { msg ->
                    onShowSnackbar(msg, ScmSnackbarTone.WARNING)
                }
            },
            onDismiss = { confirmDeleteRole = null },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    title = { Text(stringResource(R.string.mod_business_management)) },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("business_mgmt_back")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                viewModel.loadCurrentBusiness()
                                rbacViewModel.refreshAll()
                            },
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_retry))
                        }
                    },
                )
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    edgePadding = ScmSpacing.md,
                ) {
                    tabTitles.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title) },
                            modifier = Modifier.testTag("business_tab_$index"),
                        )
                    }
                }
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
                    .testTag("business_management_screen"),
                contentPadding = PaddingValues(ScmSpacing.md),
                verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
            ) {
                val activeError = if (selectedTab == 0) state.error else rbacState.error
                activeError?.let { err ->
                    item {
                        ScmErrorBanner(
                            error = err,
                            onRetry = {
                                if (selectedTab == 0) viewModel.loadCurrentBusiness() else rbacViewModel.refreshAll()
                            },
                        )
                    }
                }

                when (selectedTab) {
                    0 -> {
                        if (state.isLoading) {
                            item { ScmListSkeleton(itemCount = 4) }
                        } else {
                            item {
                                ScmSurfaceCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = state.name.ifBlank { stringResource(R.string.mod_business_management) },
                                                style = MaterialTheme.typography.titleLarge,
                                            )
                                            Text(
                                                text = "${state.roleName} · ${state.subscriptionPlan}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        ScmStatusChip(
                                            label = state.currency.ifBlank { "BDT" },
                                            tone = StatusTone.PRIMARY,
                                            icon = Icons.Rounded.Business,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    ScmSecondaryButton(
                                        text = stringResource(R.string.action_create_business),
                                        leadingIcon = Icons.Rounded.AddBusiness,
                                        onClick = { showCreateDialog = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("create_business_open_button"),
                                    )
                                }
                            }

                            item { ScmSectionHeader(title = stringResource(R.string.mod_business_settings)) }

                            item {
                                ScmSurfaceCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        ScmTextField(
                                            value = state.name,
                                            onValueChange = { v -> viewModel.updateField { it.copy(name = v) } },
                                            label = stringResource(R.string.field_business_name),
                                            errorText = state.fieldErrors["name"]?.firstOrNull(),
                                        )
                                        ScmTextField(
                                            value = state.legalName,
                                            onValueChange = { v -> viewModel.updateField { it.copy(legalName = v) } },
                                            label = "Legal Name",
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            ScmTextField(
                                                value = state.businessType,
                                                onValueChange = { v -> viewModel.updateField { it.copy(businessType = v) } },
                                                label = stringResource(R.string.field_business_type),
                                                modifier = Modifier.weight(1f),
                                            )
                                            ScmTextField(
                                                value = state.currency,
                                                onValueChange = { v -> viewModel.updateField { it.copy(currency = v) } },
                                                label = stringResource(R.string.field_currency),
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            ScmTextField(
                                                value = state.countryCode,
                                                onValueChange = { v -> viewModel.updateField { it.copy(countryCode = v) } },
                                                label = "Country Code",
                                                modifier = Modifier.weight(1f),
                                            )
                                            ScmTextField(
                                                value = state.timezone,
                                                onValueChange = { v -> viewModel.updateField { it.copy(timezone = v) } },
                                                label = "Timezone",
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        ScmTextField(
                                            value = state.phone,
                                            onValueChange = { v -> viewModel.updateField { it.copy(phone = v) } },
                                            label = "Phone",
                                        )
                                        ScmTextField(
                                            value = state.email,
                                            onValueChange = { v -> viewModel.updateField { it.copy(email = v) } },
                                            label = "Email",
                                            errorText = state.fieldErrors["email"]?.firstOrNull(),
                                        )
                                        ScmTextField(
                                            value = state.taxNumber,
                                            onValueChange = { v -> viewModel.updateField { it.copy(taxNumber = v) } },
                                            label = "Tax / BIN Number",
                                        )
                                        ScmTextField(
                                            value = state.address,
                                            onValueChange = { v -> viewModel.updateField { it.copy(address = v) } },
                                            label = "Address",
                                            singleLine = false,
                                        )
                                        ScmPrimaryButton(
                                            text = "Save Business Settings",
                                            leadingIcon = Icons.Rounded.Save,
                                            isLoading = state.isSaving,
                                            onClick = {
                                                viewModel.saveBusiness { msg ->
                                                    onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("save_business_button"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> businessMembersTabItems(
                        state = rbacState,
                        onEditMember = { editingMember = it },
                        onRemoveRole = { confirmRemoveRoleMember = it },
                        onRemoveMember = { confirmRemoveMember = it },
                    )

                    2 -> businessInvitationsTabItems(
                        state = rbacState,
                        onOpenInviteDialog = { showInviteDialog = true },
                        onOpenAcceptDialog = { showAcceptInviteDialog = true },
                        onCancelInvitation = { confirmCancelInvite = it },
                    )

                    3 -> businessRolesTabItems(
                        state = rbacState,
                        onCreateRole = { showCreateRoleDialog = true },
                        onSyncTemplates = {
                            rbacViewModel.syncRoleTemplates { msg ->
                                onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                            }
                        },
                        onEditRole = { editingRole = it },
                        onDeleteRole = { confirmDeleteRole = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateBusinessDialog(
    onDismiss: () -> Unit,
    onCreate: (CreateBusinessInput) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("retail") }
    var currency by remember { mutableStateOf("BDT") }
    var branchName by remember { mutableStateOf("Main Branch") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_create_business)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScmTextField(value = name, onValueChange = { name = it }, label = stringResource(R.string.field_business_name))
                ScmTextField(value = type, onValueChange = { type = it }, label = stringResource(R.string.field_business_type))
                ScmTextField(value = currency, onValueChange = { currency = it }, label = stringResource(R.string.field_currency))
                ScmTextField(value = branchName, onValueChange = { branchName = it }, label = stringResource(R.string.field_initial_branch_name))
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_create),
                enabled = name.isNotBlank(),
                onClick = {
                    onCreate(
                        CreateBusinessInput(
                            name = name,
                            businessType = type.ifBlank { "retail" },
                            currency = currency.ifBlank { "BDT" },
                            branchName = branchName.ifBlank { "Main Branch" },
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
