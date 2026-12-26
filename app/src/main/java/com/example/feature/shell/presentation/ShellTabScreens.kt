package com.example.feature.shell.presentation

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import com.example.core.common.AppLanguage
import com.example.core.common.PermissionChecker
import com.example.core.common.ThemeMode
import com.example.core.designsystem.ScmBarChart
import com.example.core.designsystem.ScmConfirmDialog
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmSectionHeader
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.StatusTone
import com.example.feature.shell.domain.ModuleCategory
import com.example.feature.shell.domain.ModuleId
import com.example.ui.theme.ScmTheme

@Composable
fun ProductsShellScreen(
    onOpenModule: (ModuleId) -> Unit,
) {
    val catalogModules = remember {
        ModuleId.entries.filter { it.category == ModuleCategory.CATALOG_INVENTORY }
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("products_shell_screen"),
            contentPadding = PaddingValues(ScmSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
        ) {
            item {
                ScmEmptyStateCard(
                    icon = Icons.Rounded.Inventory2,
                    title = stringResource(R.string.products_empty_title),
                    description = stringResource(R.string.products_empty_body),
                    badgeLabel = stringResource(R.string.module_detail_awaiting_api),
                    badgeTone = StatusTone.WARNING,
                )
            }
            item {
                ScmSectionHeader(title = stringResource(R.string.cat_catalog_inventory))
            }
            items(catalogModules, key = { it.key }) { module ->
                ModuleListRow(
                    module = module,
                    onClick = { onOpenModule(module) },
                )
            }
        }
    }
}

@Composable
fun PosShellScreen(
    onOpenModule: (ModuleId) -> Unit,
) {
    val salesModules = remember {
        ModuleId.entries.filter { it.category == ModuleCategory.SALES_POS }
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("pos_shell_screen"),
            contentPadding = PaddingValues(ScmSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
        ) {
            item {
                ScmEmptyStateCard(
                    icon = Icons.Rounded.PointOfSale,
                    title = stringResource(R.string.pos_empty_title),
                    description = stringResource(R.string.pos_empty_body),
                    badgeLabel = stringResource(R.string.pos_online_only_badge),
                    badgeTone = StatusTone.PRIMARY,
                )
            }
            item {
                ScmSectionHeader(title = stringResource(R.string.cat_sales_pos))
            }
            items(salesModules, key = { it.key }) { module ->
                ModuleListRow(
                    module = module,
                    onClick = { onOpenModule(module) },
                )
            }
        }
    }
}

@Composable
fun ReportsShellScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("reports_shell_screen"),
            contentPadding = PaddingValues(ScmSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
        ) {
            item {
                ScmEmptyStateCard(
                    icon = Icons.Rounded.Analytics,
                    title = stringResource(R.string.reports_empty_title),
                    description = stringResource(R.string.reports_empty_body),
                    badgeLabel = stringResource(R.string.module_detail_awaiting_api),
                    badgeTone = StatusTone.WARNING,
                )
            }
            item {
                ScmSurfaceCard {
                    Text(
                        text = "Chart Engine Readiness",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Responsive Compose Canvas chart component verified for Stage 2 Dashboard & Stage 8 Reports (illustrative bars only, zero live ledger math).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    ScmBarChart(
                        values = listOf(0.42f, 0.65f, 0.54f, 0.82f, 0.71f, 0.92f, 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
fun MoreScreen(
    workspaceState: WorkspaceUiState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onOpenBusinessSwitcher: () -> Unit,
    onOpenModule: (ModuleId) -> Unit,
    onSignOut: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val permissions = workspaceState.activeTenant.business?.permissions.orEmpty()
    val groupedModules = remember(permissions, searchQuery) {
        ModuleCategory.entries.mapNotNull { category ->
            val modules = ModuleId.entries.filter { module ->
                module.category == category &&
                    PermissionChecker.hasPermission(permissions, module.requiredPermission)
            }
            if (modules.isEmpty()) null else category to modules
        }
    }

    if (showSignOutDialog) {
        ScmConfirmDialog(
            title = stringResource(R.string.more_sign_out_confirm_title),
            body = stringResource(R.string.more_sign_out_confirm_body),
            confirmLabel = stringResource(R.string.action_sign_out),
            onConfirm = {
                showSignOutDialog = false
                onSignOut()
            },
            onDismiss = { showSignOutDialog = false },
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("more_screen_list"),
            contentPadding = PaddingValues(ScmSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.more_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.more_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.action_search)) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("more_search_input"),
                    )
                }
            }

            item {
                // App Preferences Card (Language EN/BN + Theme System/Light/Dark)
                ScmSurfaceCard {
                    Text(
                        text = stringResource(R.string.more_preferences_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.action_language_toggle),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = workspaceState.preferences.language == AppLanguage.ENGLISH,
                            onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                            label = { Text(stringResource(R.string.language_english)) },
                            modifier = Modifier.testTag("more_language_en"),
                        )
                        FilterChip(
                            selected = workspaceState.preferences.language == AppLanguage.BENGALI,
                            onClick = { onSelectLanguage(AppLanguage.BENGALI) },
                            label = { Text(stringResource(R.string.language_bengali)) },
                            modifier = Modifier.testTag("more_language_bn"),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.action_theme_toggle),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = workspaceState.preferences.themeMode == ThemeMode.SYSTEM,
                            onClick = { onSelectThemeMode(ThemeMode.SYSTEM) },
                            label = { Text(stringResource(R.string.theme_system)) },
                            modifier = Modifier.testTag("more_theme_system"),
                        )
                        FilterChip(
                            selected = workspaceState.preferences.themeMode == ThemeMode.LIGHT,
                            onClick = { onSelectThemeMode(ThemeMode.LIGHT) },
                            label = { Text(stringResource(R.string.theme_light)) },
                            modifier = Modifier.testTag("more_theme_light"),
                        )
                        FilterChip(
                            selected = workspaceState.preferences.themeMode == ThemeMode.DARK,
                            onClick = { onSelectThemeMode(ThemeMode.DARK) },
                            label = { Text(stringResource(R.string.theme_dark)) },
                            modifier = Modifier.testTag("more_theme_dark"),
                        )
                    }
                }
            }

            groupedModules.forEach { (category, modules) ->
                item(key = "header_${category.name}") {
                    ScmSectionHeader(title = stringResource(category.titleRes))
                }
                items(
                    items = modules,
                    key = { it.key },
                ) { module ->
                    val label = stringResource(module.titleRes)
                    if (searchQuery.isBlank() || label.contains(searchQuery.trim(), ignoreCase = true)) {
                        ModuleListRow(
                            module = module,
                            onClick = {
                                if (module == ModuleId.BUSINESS_MANAGEMENT || module == ModuleId.BRANCH_MANAGEMENT) {
                                    onOpenBusinessSwitcher()
                                } else {
                                    onOpenModule(module)
                                }
                            },
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = { showSignOutDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ScmTheme.semanticColors.danger,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("more_sign_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_sign_out))
                }
            }
        }
    }
}

@Composable
private fun ModuleListRow(
    module: ModuleId,
    onClick: () -> Unit,
) {
    ScmSurfaceCard(
        onClick = onClick,
        contentPadding = 14.dp,
        modifier = Modifier.testTag("module_row_${module.key}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = module.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(module.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (module.isStage1Active) {
                        stringResource(R.string.stage_ready)
                    } else {
                        stringResource(R.string.stage_scheduled, module.scheduledStage)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ScmStatusChip(
                label = "S${module.scheduledStage}",
                tone = if (module.isStage1Active) StatusTone.SUCCESS else StatusTone.NEUTRAL,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleDetailScreen(
    module: ModuleId,
    onNavigateBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(module.titleRes)) },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("module_detail_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(ScmSpacing.md),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
            ) {
                ScmEmptyStateCard(
                    icon = module.icon,
                    title = stringResource(module.titleRes),
                    description = stringResource(R.string.module_detail_rule_source_of_truth),
                    badgeLabel = if (module.isStage1Active) {
                        stringResource(R.string.stage_ready)
                    } else {
                        stringResource(R.string.stage_scheduled, module.scheduledStage)
                    },
                    badgeTone = if (module.isStage1Active) StatusTone.SUCCESS else StatusTone.WARNING,
                )

                ScmSurfaceCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Contract & Permission Gate",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Required Permission Key: ${module.requiredPermission}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Status: ${stringResource(R.string.module_detail_awaiting_api)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
