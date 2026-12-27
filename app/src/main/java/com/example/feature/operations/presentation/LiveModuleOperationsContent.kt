package com.example.feature.operations.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.ScmConfirmDialog
import com.example.core.designsystem.ScmDataListItem
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmKpiRowSkeleton
import com.example.core.designsystem.ScmListSkeleton
import com.example.core.designsystem.ScmMetricCard
import com.example.core.designsystem.ScmPrimaryButton
import com.example.core.designsystem.ScmSearchBar
import com.example.core.designsystem.ScmSecondaryButton
import com.example.core.designsystem.ScmSnackbarTone
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.ScmTextField
import com.example.core.designsystem.StatusTone
import com.example.feature.operations.data.OperationalRecord
import com.example.feature.operations.data.QuickCreateKind
import com.example.feature.shell.domain.ModuleId

private data class PendingRecordAction(
    val record: OperationalRecord,
    val actionLabel: String,
)

/**
 * Live Laravel 13 operational workspace rendered inside ModuleDetailScreen
 * when authenticated against the live backend (strictly isolated from Design Preview).
 */
@Composable
fun LiveModuleOperationsContent(
    module: ModuleId,
    onShowSnackbar: (String, ScmSnackbarTone) -> Unit,
    viewModel: ModuleOperationsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingAction by remember { mutableStateOf<PendingRecordAction?>(null) }
    var activeQuickCreate by remember { mutableStateOf<QuickCreateKind?>(null) }

    LaunchedEffect(module) {
        viewModel.load(module = module, isDesignPreview = false, search = "")
    }

    pendingAction?.let { pending ->
        val isDestructive = pending.actionLabel.equals("Cancel", ignoreCase = true) ||
            pending.actionLabel.equals("Reverse", ignoreCase = true)
        ScmConfirmDialog(
            title = "${pending.actionLabel} Record?",
            body = "Execute server-side '${pending.actionLabel}' for ${pending.record.title}? Backend validation and audit rules apply.",
            confirmLabel = pending.actionLabel,
            isDestructive = isDestructive,
            onConfirm = {
                pendingAction = null
                viewModel.performAction(
                    module = module,
                    recordId = pending.record.id,
                    actionLabel = pending.actionLabel,
                ) { message ->
                    onShowSnackbar(message, ScmSnackbarTone.SUCCESS)
                }
            },
            onDismiss = { pendingAction = null },
        )
    }

    activeQuickCreate?.let { kind ->
        QuickCreateRecordDialog(
            kind = kind,
            onDismiss = { activeQuickCreate = null },
            onSubmit = { primary, secondary, tertiary ->
                activeQuickCreate = null
                viewModel.quickCreate(
                    module = module,
                    kind = kind,
                    primary = primary,
                    secondary = secondary,
                    tertiary = tertiary,
                ) { message ->
                    onShowSnackbar(message, ScmSnackbarTone.SUCCESS)
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_operations_content_${module.key}"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ScmSearchBar(
                query = state.searchQuery,
                onQueryChange = { q -> viewModel.load(module, isDesignPreview = false, search = q) },
                placeholder = stringResource(R.string.action_search),
                modifier = Modifier
                    .weight(1f)
                    .testTag("module_live_search_bar"),
            )
            IconButton(
                onClick = { viewModel.load(module, isDesignPreview = false) },
                modifier = Modifier.testTag("module_live_refresh_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_retry),
                )
            }
        }

        val snapshot = state.snapshot

        // Context-aware primary action bar
        if (snapshot?.supportsAttendancePunch == true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ScmPrimaryButton(
                    text = "Check In",
                    isLoading = state.isActing,
                    leadingIcon = Icons.Rounded.Login,
                    onClick = {
                        viewModel.punchAttendance(isCheckIn = true) { msg ->
                            onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("attendance_check_in_button"),
                )
                ScmSecondaryButton(
                    text = "Check Out",
                    enabled = !state.isActing,
                    leadingIcon = Icons.Rounded.Logout,
                    onClick = {
                        viewModel.punchAttendance(isCheckIn = false) { msg ->
                            onShowSnackbar(msg, ScmSnackbarTone.INFO)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("attendance_check_out_button"),
                )
            }
        }

        if (snapshot?.supportsMarkAllRead == true) {
            ScmSecondaryButton(
                text = "Mark All Notifications Read",
                enabled = !state.isActing,
                leadingIcon = Icons.Rounded.DoneAll,
                onClick = {
                    viewModel.markAllNotificationsRead { msg ->
                        onShowSnackbar(msg, ScmSnackbarTone.SUCCESS)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notifications_mark_all_read_button"),
            )
        }

        snapshot?.quickCreateKind?.let { kind ->
            ScmPrimaryButton(
                text = quickCreateButtonLabel(kind),
                isLoading = state.isActing,
                leadingIcon = Icons.Rounded.Add,
                onClick = { activeQuickCreate = kind },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("module_quick_create_button"),
            )
        }

        state.error?.let { err ->
            ScmErrorBanner(
                error = err,
                onRetry = { viewModel.load(module, isDesignPreview = false) },
            )
        }

        if (state.isLoading && snapshot == null) {
            ScmKpiRowSkeleton()
            ScmListSkeleton(itemCount = 4)
        } else if (snapshot != null) {
            if (snapshot.metrics.isNotEmpty()) {
                snapshot.metrics.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { metric ->
                            ScmMetricCard(
                                title = metric.label,
                                value = metric.value,
                                subtitle = metric.subtitle,
                                icon = Icons.Rounded.TrendingUp,
                                tone = metric.tone,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            if (snapshot.records.isEmpty()) {
                ScmEmptyStateCard(
                    icon = module.icon,
                    title = stringResource(module.titleRes),
                    description = "No live records were returned from the Laravel backend for this workspace.",
                    badgeLabel = stringResource(R.string.live_api_badge),
                    badgeTone = StatusTone.PRIMARY,
                )
            } else {
                snapshot.records.forEach { record ->
                    ScmSurfaceCard(
                        contentPadding = 12.dp,
                        modifier = Modifier.testTag("live_record_${record.id}"),
                    ) {
                        ScmDataListItem(
                            title = record.title,
                            subtitle = record.subtitle,
                            leadingIcon = module.icon,
                            trailingValue = record.trailingValue.ifBlank { null },
                            statusLabel = record.statusLabel.ifBlank { null },
                            statusTone = record.statusTone,
                        )
                        if (record.primaryActionLabel != null || record.secondaryActionLabel != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                record.primaryActionLabel?.let { label ->
                                    Button(
                                        onClick = { pendingAction = PendingRecordAction(record, label) },
                                        enabled = !state.isActing,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("record_primary_action_${record.id}"),
                                    ) {
                                        Text(label)
                                    }
                                }
                                record.secondaryActionLabel?.let { label ->
                                    OutlinedButton(
                                        onClick = { pendingAction = PendingRecordAction(record, label) },
                                        enabled = !state.isActing,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("record_secondary_action_${record.id}"),
                                    ) {
                                        Text(label)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun quickCreateButtonLabel(kind: QuickCreateKind): String = when (kind) {
    QuickCreateKind.CATEGORY -> "Add Category"
    QuickCreateKind.CUSTOMER -> "Add Customer"
    QuickCreateKind.SUPPLIER -> "Add Supplier"
    QuickCreateKind.EXPENSE_ENTRY -> "Record Expense / Income"
    QuickCreateKind.LEAVE_APPLICATION -> "Apply for Leave"
}

@Composable
private fun QuickCreateRecordDialog(
    kind: QuickCreateKind,
    onDismiss: () -> Unit,
    onSubmit: (primary: String, secondary: String, tertiary: String) -> Unit,
) {
    var field1 by remember { mutableStateOf("") }
    var field2 by remember { mutableStateOf("") }
    var field3 by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val (label1, label2, label3) = when (kind) {
        QuickCreateKind.CATEGORY -> Triple("Category Name *", "Code (optional)", "Description (optional)")
        QuickCreateKind.CUSTOMER -> Triple("Customer Name *", "Phone", "Email")
        QuickCreateKind.SUPPLIER -> Triple("Supplier Name *", "Phone", "Email")
        QuickCreateKind.EXPENSE_ENTRY -> Triple("Description / Title *", "Amount *", "Type (expense or income)")
        QuickCreateKind.LEAVE_APPLICATION -> Triple("Reason *", "Start Date (YYYY-MM-DD)", "End Date (YYYY-MM-DD)")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(quickCreateButtonLabel(kind)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScmTextField(
                    value = field1,
                    onValueChange = {
                        field1 = it
                        validationError = null
                    },
                    label = label1,
                    errorText = validationError,
                    modifier = Modifier.testTag("quick_create_field_1"),
                )
                ScmTextField(
                    value = field2,
                    onValueChange = { field2 = it },
                    label = label2,
                    modifier = Modifier.testTag("quick_create_field_2"),
                )
                ScmTextField(
                    value = field3,
                    onValueChange = { field3 = it },
                    label = label3,
                    modifier = Modifier.testTag("quick_create_field_3"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (field1.isBlank()) {
                        validationError = "This field is required."
                    } else if (kind == QuickCreateKind.EXPENSE_ENTRY && field2.toDoubleOrNull() == null) {
                        validationError = "Enter a valid numeric amount in the second field."
                    } else {
                        onSubmit(field1, field2, field3)
                    }
                },
                modifier = Modifier.testTag("quick_create_submit_button"),
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
