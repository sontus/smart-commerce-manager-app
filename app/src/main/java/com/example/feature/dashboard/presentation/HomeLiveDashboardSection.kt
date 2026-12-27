package com.example.feature.dashboard.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.designsystem.ScmDataListItem
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmKpiRowSkeleton
import com.example.core.designsystem.ScmMetricCard
import com.example.core.designsystem.ScmSectionHeader
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.StatusTone

/**
 * Live Laravel 13 executive dashboard block mounted inside HomeScreen
 * strictly for authenticated live sessions (isolated from Design Preview mode).
 */
@Composable
fun HomeLiveDashboardSection(
    businessId: String?,
    branchId: String?,
    onOpenNotifications: () -> Unit,
    onOpenSubscription: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(businessId, branchId) {
        viewModel.ensureLoaded(
            businessId = businessId,
            branchId = branchId,
            isDesignPreview = false,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_live_dashboard_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScmSectionHeader(
                title = "Live Business Telemetry",
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    viewModel.ensureLoaded(
                        businessId = businessId,
                        branchId = branchId,
                        isDesignPreview = false,
                        force = true,
                    )
                },
                modifier = Modifier.testTag("home_live_refresh_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_retry),
                )
            }
        }

        state.error?.let { err ->
            ScmErrorBanner(
                error = err,
                onRetry = {
                    viewModel.ensureLoaded(
                        businessId = businessId,
                        branchId = branchId,
                        isDesignPreview = false,
                        force = true,
                    )
                },
            )
        }

        if (state.isLoading && state.summary.metrics.isEmpty()) {
            ScmKpiRowSkeleton()
        } else {
            val summary = state.summary

            // Live unread notifications & subscription status strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScmSurfaceCard(
                    onClick = onOpenNotifications,
                    contentPadding = 12.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_unread_notifications_card"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.mod_notifications),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${summary.unreadNotifications} unread",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                ScmSurfaceCard(
                    onClick = onOpenSubscription,
                    contentPadding = 12.dp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_subscription_card"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = summary.subscription?.planName?.ifBlank { "Plan" } ?: "Plan",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = summary.subscription?.status?.ifBlank { "Active" } ?: "Active",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (summary.metrics.isNotEmpty()) {
                summary.metrics.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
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

            if (summary.alerts.isNotEmpty()) {
                ScmSurfaceCard(modifier = Modifier.testTag("home_live_alerts_card")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Operational Alerts",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        ScmStatusChip(
                            label = "${summary.alerts.size}",
                            tone = StatusTone.WARNING,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.alerts.take(5).forEach { alert ->
                            ScmDataListItem(
                                title = alert.title,
                                subtitle = alert.message,
                                leadingIcon = Icons.Rounded.WarningAmber,
                                statusLabel = alert.severity.name,
                                statusTone = alert.severity,
                            )
                        }
                    }
                }
            }
        }
    }
}
