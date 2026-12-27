package com.example.feature.shell.presentation

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.common.PermissionChecker
import com.example.core.designsystem.ScmMetricCard
import com.example.core.designsystem.ScmSectionHeader
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.StatusTone
import com.example.feature.shell.domain.ModuleId
import com.example.ui.theme.ScmTheme

import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Notifications
import com.example.feature.dashboard.presentation.HomeLiveDashboardSection

@Composable
fun HomeScreen(
    workspaceState: WorkspaceUiState,
    onOpenBusinessSwitcher: () -> Unit,
    onNavigateToProducts: () -> Unit,
    onNavigateToPos: () -> Unit,
    onNavigateToMore: () -> Unit,
    onOpenBusinessManagement: () -> Unit = {},
    onOpenBranchManagement: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenSubscription: () -> Unit = {},
    enableLiveDashboard: Boolean = false,
) {
    val activeBusiness = workspaceState.activeTenant.business
    val activeBranch = workspaceState.activeTenant.branch
    val permissions = activeBusiness?.permissions.orEmpty()
    val visibleModuleCount = ModuleId.entries.count { module ->
        PermissionChecker.hasPermission(permissions, module.requiredPermission)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("home_screen_list"),
            contentPadding = PaddingValues(ScmSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
        ) {
            item {
                // Executive Tenant Hero Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        ScmTheme.semanticColors.heroGradientStart,
                                        ScmTheme.semanticColors.heroGradientEnd,
                                        ScmTheme.semanticColors.heroGradientAccent,
                                    ),
                                ),
                            )
                            .padding(ScmSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ScmStatusChip(
                            label = if (workspaceState.activeTenant.isPrototypeSession) {
                                stringResource(R.string.prototype_badge)
                            } else {
                                stringResource(R.string.live_api_badge)
                            },
                            tone = if (workspaceState.activeTenant.isPrototypeSession) {
                                StatusTone.WARNING
                            } else {
                                StatusTone.SUCCESS
                            },
                            icon = if (workspaceState.activeTenant.isPrototypeSession) {
                                Icons.Rounded.Api
                            } else {
                                Icons.Rounded.VerifiedUser
                            },
                        )

                        Text(
                            text = activeBusiness?.name ?: stringResource(R.string.home_greeting),
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                        )

                        Text(
                            text = buildString {
                                append(activeBranch?.name ?: stringResource(R.string.all_branches_label))
                                activeBusiness?.let { biz ->
                                    append(" · ")
                                    append(biz.roleName)
                                    append(" · ")
                                    append(biz.subscriptionPlan)
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f),
                        )

                        Button(
                            onClick = onOpenBusinessSwitcher,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = ScmTheme.semanticColors.heroGradientStart,
                            ),
                            modifier = Modifier.testTag("home_switch_business_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_switch_business))
                        }
                    }
                }
            }

            item {
                // Stage 1 Foundation KPIs (Architecture & Tenant Context — zero fabricated financial totals)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ScmMetricCard(
                        title = stringResource(R.string.mod_business_management),
                        value = "${workspaceState.businesses.size}",
                        subtitle = activeBusiness?.currencyCode ?: "—",
                        icon = Icons.Rounded.Storefront,
                        tone = StatusTone.PRIMARY,
                        modifier = Modifier.weight(1f),
                    )
                    ScmMetricCard(
                        title = stringResource(R.string.more_title),
                        value = "$visibleModuleCount / ${ModuleId.entries.size}",
                        subtitle = activeBusiness?.roleName ?: "RBAC",
                        icon = Icons.Rounded.GridView,
                        tone = StatusTone.SUCCESS,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                ScmSectionHeader(title = stringResource(R.string.home_quick_actions_title))
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionCard(
                        title = stringResource(R.string.nav_pos),
                        subtitle = "Online-only",
                        icon = Icons.Rounded.PointOfSale,
                        testTag = "quick_action_pos",
                        onClick = onNavigateToPos,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionCard(
                        title = stringResource(R.string.nav_products),
                        subtitle = "Catalog",
                        icon = Icons.Rounded.Inventory2,
                        testTag = "quick_action_products",
                        onClick = onNavigateToProducts,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionCard(
                        title = stringResource(R.string.nav_more),
                        subtitle = "$visibleModuleCount active",
                        icon = Icons.Rounded.GridView,
                        testTag = "quick_action_more",
                        onClick = onNavigateToMore,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickActionCard(
                        title = "Business",
                        subtitle = "Settings",
                        icon = Icons.Rounded.Business,
                        testTag = "quick_action_business",
                        onClick = onOpenBusinessManagement,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionCard(
                        title = "Branches",
                        subtitle = "${workspaceState.branches.size} linked",
                        icon = Icons.Rounded.AccountTree,
                        testTag = "quick_action_branches",
                        onClick = onOpenBranchManagement,
                        modifier = Modifier.weight(1f),
                    )
                    QuickActionCard(
                        title = "Profile",
                        subtitle = "Account",
                        icon = Icons.Rounded.AccountCircle,
                        testTag = "quick_action_profile",
                        onClick = onOpenProfile,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (enableLiveDashboard && !workspaceState.activeTenant.isPrototypeSession) {
                item {
                    HomeLiveDashboardSection(
                        businessId = activeBusiness?.id,
                        branchId = activeBranch?.id,
                        onOpenNotifications = onOpenNotifications,
                        onOpenSubscription = onOpenSubscription,
                    )
                }
            }

            if (workspaceState.activeTenant.isPrototypeSession) {
                item {
                    ScmSurfaceCard(modifier = Modifier.testTag("home_preview_trend_card")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.home_trend_chart_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            ScmStatusChip(
                                label = stringResource(R.string.preview_badge_sample),
                                tone = StatusTone.WARNING,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.home_trend_chart_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        com.example.core.designsystem.ScmLineTrendChart(
                            points = DesignPreviewCatalog.homeTrendSeries,
                        )
                    }
                }

                item {
                    ScmSectionHeader(title = stringResource(R.string.home_recent_activity_title))
                }

                items(DesignPreviewCatalog.homeActivityPreview.size) { index ->
                    val (title, subtitle, value) = DesignPreviewCatalog.homeActivityPreview[index]
                    com.example.core.designsystem.ScmDataListItem(
                        title = title,
                        subtitle = subtitle,
                        leadingIcon = Icons.Rounded.PointOfSale,
                        trailingValue = value,
                        statusLabel = stringResource(R.string.preview_badge_sample),
                        statusTone = StatusTone.WARNING,
                    )
                }
            }

            item {
                ScmSurfaceCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = stringResource(R.string.cd_security_shield),
                            tint = ScmTheme.semanticColors.success,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = stringResource(R.string.home_security_card_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.home_stage1_banner_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SecurityChecklistRow(
                        icon = Icons.Rounded.Lock,
                        label = "AndroidKeyStore AES-256-GCM Sanctum token vault",
                    )
                    SecurityChecklistRow(
                        icon = Icons.Rounded.CheckCircle,
                        label = "HTTPS-only transport + redacted Authorization/Cookie logs",
                    )
                    SecurityChecklistRow(
                        icon = Icons.Rounded.CheckCircle,
                        label = "Atomic Room cache purge on X-Business-ID switch",
                    )
                    SecurityChecklistRow(
                        icon = Icons.Rounded.CheckCircle,
                        label = "Idempotency-Key + UncertainOutcome guard on critical writes",
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ScmSurfaceCard(
        onClick = onClick,
        contentPadding = 12.dp,
        modifier = modifier.testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun SecurityChecklistRow(
    icon: ImageVector,
    label: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ScmTheme.semanticColors.success,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
