package com.example.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.DomainDisabled
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.R
import com.example.core.common.ApiError
import com.example.core.designsystem.ScmDangerButton
import com.example.core.designsystem.ScmDataListItem
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSecondaryButton
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmTextField
import com.example.core.designsystem.StatusTone
import com.example.feature.auth.domain.AuthSessionState
import com.example.feature.business.domain.BusinessSummary
import com.example.feature.business.domain.CreateBusinessInput
import com.example.ui.theme.ScmTheme

/**
 * Deterministic top-level navigation guard state enforcing both
 * Sanctum authentication and active X-Business-ID selection.
 */
enum class NavigationGuardDestination {
    SESSION_LOADING,
    AUTH_LOGIN,
    BUSINESS_SELECTION,
    WORKSPACE_SHELL,
}

object NavigationGuardEvaluator {
    fun evaluate(
        sessionState: AuthSessionState,
        activeBusinessId: String?,
    ): NavigationGuardDestination = when (sessionState) {
        AuthSessionState.Checking -> NavigationGuardDestination.SESSION_LOADING
        is AuthSessionState.Unauthenticated -> NavigationGuardDestination.AUTH_LOGIN
        is AuthSessionState.Authenticated -> {
            if (activeBusinessId.isNullOrBlank()) {
                NavigationGuardDestination.BUSINESS_SELECTION
            } else {
                NavigationGuardDestination.WORKSPACE_SHELL
            }
        }
    }
}

/**
 * Navigation guard gate displayed whenever a user is authenticated
 * but has not selected an active business context yet. Supports selecting an existing
 * workspace, creating a first business, accepting an invitation token, or refreshing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessSelectionGuardScreen(
    businesses: List<BusinessSummary>,
    onSelectBusiness: (String) -> Unit,
    onSignOut: () -> Unit,
    isBusy: Boolean = false,
    error: ApiError? = null,
    onRefreshBusinesses: () -> Unit = {},
    onCreateBusiness: (CreateBusinessInput) -> Unit = {},
    onAcceptInvitation: (String) -> Unit = {},
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showAcceptInviteDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        GuardCreateBusinessDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { input ->
                showCreateDialog = false
                onCreateBusiness(input)
            },
        )
    }

    if (showAcceptInviteDialog) {
        AcceptInvitationDialog(
            onDismiss = { showAcceptInviteDialog = false },
            onAccept = { token ->
                showAcceptInviteDialog = false
                onAcceptInvitation(token)
            },
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.guard_business_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                actions = {
                    IconButton(
                        onClick = onRefreshBusinesses,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("guard_refresh_businesses_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_retry),
                        )
                    }
                },
            )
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
                    .widthIn(max = ScmTheme.dimens.maxFormWidth)
                    .testTag("business_selection_guard_screen"),
                contentPadding = PaddingValues(ScmSpacing.md),
                verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
            ) {
                if (isBusy) {
                    item {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("guard_busy_indicator"),
                        )
                    }
                }

                error?.let { err ->
                    item {
                        ScmErrorBanner(error = err, onRetry = onRefreshBusinesses)
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(ScmSpacing.xs)) {
                        Text(
                            text = stringResource(R.string.guard_business_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.guard_business_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (businesses.isEmpty()) {
                    item {
                        ScmEmptyStateCard(
                            icon = Icons.Rounded.DomainDisabled,
                            title = stringResource(R.string.guard_business_empty_title),
                            description = stringResource(R.string.guard_business_empty_body),
                            actionLabel = stringResource(R.string.action_create_business),
                            onActionClick = { showCreateDialog = true },
                        )
                    }
                } else {
                    items(businesses, key = { it.id }) { business ->
                        ScmDataListItem(
                            title = business.name,
                            subtitle = "${business.businessType} · ${business.roleName}",
                            leadingIcon = Icons.Rounded.Business,
                            trailingValue = business.currencyCode,
                            statusLabel = business.subscriptionPlan,
                            statusTone = StatusTone.PRIMARY,
                            onClick = { onSelectBusiness(business.id) },
                            modifier = Modifier.testTag("guard_business_item_${business.id}"),
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ScmSpacing.sm),
                    ) {
                        ScmPrimaryButton(
                            text = stringResource(R.string.action_create_business),
                            leadingIcon = Icons.Rounded.AddBusiness,
                            enabled = !isBusy,
                            onClick = { showCreateDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("guard_create_business_button"),
                        )
                        ScmSecondaryButton(
                            text = stringResource(R.string.action_accept_invite),
                            leadingIcon = Icons.Rounded.MarkEmailRead,
                            enabled = !isBusy,
                            onClick = { showAcceptInviteDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("guard_accept_invite_button"),
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(ScmSpacing.xs))
                    ScmDangerButton(
                        text = stringResource(R.string.action_sign_out),
                        onClick = onSignOut,
                        leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guard_sign_out_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun GuardCreateBusinessDialog(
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
                ScmTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.field_business_name),
                    modifier = Modifier.testTag("guard_create_business_name"),
                )
                ScmTextField(
                    value = type,
                    onValueChange = { type = it },
                    label = stringResource(R.string.field_business_type),
                )
                ScmTextField(
                    value = currency,
                    onValueChange = { currency = it },
                    label = stringResource(R.string.field_currency),
                )
                ScmTextField(
                    value = branchName,
                    onValueChange = { branchName = it },
                    label = stringResource(R.string.field_initial_branch_name),
                )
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
                modifier = Modifier.testTag("guard_create_business_submit"),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun AcceptInvitationDialog(
    onDismiss: () -> Unit,
    onAccept: (String) -> Unit,
) {
    var token by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_accept_invite)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.invite_accept_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ScmTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = stringResource(R.string.field_invitation_token),
                    modifier = Modifier.testTag("accept_invitation_token_input"),
                )
            }
        },
        confirmButton = {
            ScmPrimaryButton(
                text = stringResource(R.string.action_confirm),
                enabled = token.isNotBlank(),
                onClick = { onAccept(token.trim()) },
                modifier = Modifier.testTag("accept_invitation_submit_button"),
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
