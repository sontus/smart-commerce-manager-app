package com.example.feature.business.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.core.designsystem.ScmConfirmDialog
import com.example.core.designsystem.ScmSearchBar
import com.example.core.designsystem.ScmSecondaryButton
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.StatusTone
import com.example.feature.business.domain.BranchSummary
import com.example.feature.business.domain.BusinessSummary
import com.example.ui.theme.ScmTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessSwitcherSheet(
    businesses: List<BusinessSummary>,
    branches: List<BranchSummary>,
    activeBusinessId: String?,
    activeBranchId: String?,
    onSwitchBusiness: (String) -> Unit,
    onSwitchBranch: (String?) -> Unit,
    onDismiss: () -> Unit,
    isSwitching: Boolean = false,
    onManageBusiness: (() -> Unit)? = null,
    onManageBranches: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingBusinessSwitch by remember { mutableStateOf<BusinessSummary?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredBusinesses = remember(businesses, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) businesses else businesses.filter { it.name.contains(q, ignoreCase = true) }
    }
    val filteredBranches = remember(branches, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) branches else branches.filter {
            it.name.contains(q, ignoreCase = true) || it.code.contains(q, ignoreCase = true)
        }
    }

    pendingBusinessSwitch?.let { target ->
        ScmConfirmDialog(
            title = stringResource(R.string.business_switch_confirm_title),
            body = stringResource(R.string.business_switch_confirm_body, target.name),
            onConfirm = {
                onSwitchBusiness(target.id)
                pendingBusinessSwitch = null
                onDismiss()
            },
            onDismiss = { pendingBusinessSwitch = null },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScmSpacing.md)
                .padding(bottom = ScmSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isSwitching) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Text(
                text = stringResource(R.string.business_switcher_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.business_switcher_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (businesses.size > 3 || branches.size > 4) {
                ScmSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = stringResource(R.string.switcher_search_placeholder),
                    modifier = Modifier.testTag("switcher_search_bar"),
                )
            }

            Text(
                text = stringResource(R.string.business_select_prompt),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )

            filteredBusinesses.forEach { business ->
                val isSelected = business.id == activeBusinessId
                Surface(
                    onClick = {
                        if (!isSelected && !isSwitching) {
                            pendingBusinessSwitch = business
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            ScmTheme.semanticColors.cardBorder
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("business_option_${business.id}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Business,
                            contentDescription = stringResource(R.string.cd_business_icon),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = business.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${business.businessType} · ${business.roleName} · ${business.currencyCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isSelected) {
                            ScmStatusChip(
                                label = stringResource(R.string.active_badge),
                                tone = StatusTone.SUCCESS,
                                icon = Icons.Rounded.CheckCircle,
                            )
                        }
                    }
                }
            }

            if (branches.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = stringResource(R.string.branch_select_prompt),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )

                BranchOptionRow(
                    title = stringResource(R.string.all_branches_label),
                    subtitle = "X-Business-ID scope",
                    isSelected = activeBranchId == null,
                    testTag = "branch_option_all",
                    onClick = {
                        onSwitchBranch(null)
                        onDismiss()
                    },
                )

                filteredBranches.forEach { branch ->
                    BranchOptionRow(
                        title = branch.name,
                        subtitle = "${branch.code} · ${branch.city}",
                        isSelected = branch.id == activeBranchId,
                        testTag = "branch_option_${branch.id}",
                        onClick = {
                            onSwitchBranch(branch.id)
                            onDismiss()
                        },
                    )
                }
            }

            if (onManageBusiness != null || onManageBranches != null) {
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    onManageBusiness?.let { action ->
                        ScmSecondaryButton(
                            text = stringResource(R.string.action_manage_business),
                            leadingIcon = Icons.Rounded.Settings,
                            onClick = action,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("switcher_manage_business_button"),
                        )
                    }
                    onManageBranches?.let { action ->
                        ScmSecondaryButton(
                            text = stringResource(R.string.action_manage_branches),
                            leadingIcon = Icons.Rounded.Storefront,
                            onClick = action,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("switcher_manage_branches_button"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BranchOptionRow(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.tertiary else ScmTheme.semanticColors.cardBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Storefront,
                contentDescription = stringResource(R.string.cd_branch_icon),
                tint = if (isSelected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.active_badge),
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
