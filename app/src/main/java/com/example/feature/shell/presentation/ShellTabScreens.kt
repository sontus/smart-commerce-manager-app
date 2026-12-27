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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.example.core.common.AppLanguage
import com.example.core.common.PermissionChecker
import com.example.core.common.ThemeMode
import com.example.core.designsystem.ScmBarChart
import com.example.core.designsystem.ScmConfirmDialog
import com.example.core.designsystem.ScmDangerButton
import com.example.core.designsystem.ScmDataTableCard
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmErrorStateCard
import com.example.core.designsystem.ScmKpiRowSkeleton
import com.example.core.designsystem.ScmLineTrendChart
import com.example.core.designsystem.ScmListSkeleton
import com.example.core.designsystem.ScmMetricCard
import com.example.core.designsystem.ScmSearchBar
import com.example.core.designsystem.ScmSecondaryButton
import com.example.core.designsystem.ScmSectionHeader
import com.example.core.designsystem.ScmSnackbarTone
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.StatusTone
import com.example.feature.operations.presentation.LiveModuleOperationsContent
import com.example.feature.shell.domain.ModuleCategory
import com.example.feature.shell.domain.ModuleId
import com.example.ui.theme.ScmTheme

private enum class ModulePreviewState {
    SAMPLE,
    LOADING,
    EMPTY,
    ERROR,
}

@Composable
fun ProductsShellScreen(
    isDesignPreview: Boolean,
    onOpenModule: (ModuleId) -> Unit,
) {
    val catalogModules = remember {
        ModuleId.entries.filter { it.category == ModuleCategory.CATALOG_INVENTORY }
    }
    var searchQuery by remember { mutableStateOf("") }
    val previewSpec = remember { DesignPreviewCatalog.specFor(ModuleId.PRODUCTS) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ScmTheme.dimens.maxReadableContentWidth)
                .testTag("products_shell_screen"),
            contentPadding = PaddingValues(ScmSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
        ) {
            item {
                ScmSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = stringResource(R.string.action_search),
                    modifier = Modifier.testTag("products_search_bar"),
                )
            }
            if (isDesignPreview) {
                item {
                    ScmDataTableCard(
                        title = previewSpec.tableTitle,
                        columnHeaders = previewSpec.tableHeaders,
                        rows = previewSpec.tableRows.filter {
                            searchQuery.isBlank() || it.primaryCell.contains(searchQuery.trim(), ignoreCase = true)
                        },
                        badgeLabel = stringResource(R.string.preview_badge_sample),
                    )
                }
            } else {
                item {
                    ScmEmptyStateCard(
                        icon = Icons.Rounded.Inventory2,
                        title = stringResource(R.string.products_empty_title),
                        description = stringResource(R.string.products_empty_body),
                        badgeLabel = stringResource(R.string.module_detail_awaiting_api),
                        badgeTone = StatusTone.WARNING,
                    )
                }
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
    isDesignPreview: Boolean,
    onOpenModule: (ModuleId) -> Unit,
) {
    val salesModules = remember {
        ModuleId.entries.filter { it.category == ModuleCategory.SALES_POS }
    }
    val previewSpec = remember { DesignPreviewCatalog.specFor(ModuleId.POS) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ScmTheme.dimens.maxReadableContentWidth)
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
            if (isDesignPreview) {
                item {
                    ScmDataTableCard(
                        title = previewSpec.tableTitle,
                        columnHeaders = previewSpec.tableHeaders,
                        rows = previewSpec.tableRows,
                        badgeLabel = stringResource(R.string.preview_badge_sample),
                    )
                }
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
fun ReportsShellScreen(
    isDesignPreview: Boolean,
    onOpenModule: (ModuleId) -> Unit,
) {
    val previewSpec = remember { DesignPreviewCatalog.specFor(ModuleId.REPORTS_ANALYTICS) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ScmTheme.dimens.maxReadableContentWidth)
                .testTag("reports_shell_screen"),
            contentPadding = PaddingValues(ScmSpacing.md),
            verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
        ) {
            if (!isDesignPreview) {
                item {
                    ScmEmptyStateCard(
                        icon = Icons.Rounded.Analytics,
                        title = stringResource(R.string.reports_empty_title),
                        description = stringResource(R.string.reports_empty_body),
                        badgeLabel = stringResource(R.string.module_detail_awaiting_api),
                        badgeTone = StatusTone.WARNING,
                    )
                }
            } else {
                item {
                    ScmSurfaceCard {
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
                        ScmLineTrendChart(points = DesignPreviewCatalog.homeTrendSeries)
                        Spacer(modifier = Modifier.height(16.dp))
                        ScmBarChart(
                            values = listOf(0.42f, 0.65f, 0.54f, 0.82f, 0.71f, 0.92f, 0.78f),
                        )
                    }
                }
                item {
                    ScmDataTableCard(
                        title = previewSpec.tableTitle,
                        columnHeaders = previewSpec.tableHeaders,
                        rows = previewSpec.tableRows,
                        badgeLabel = stringResource(R.string.preview_badge_sample),
                    )
                }
            }
            item {
                ModuleListRow(
                    module = ModuleId.REPORTS_ANALYTICS,
                    onClick = { onOpenModule(ModuleId.REPORTS_ANALYTICS) },
                )
            }
        }
    }
}

@Composable
fun MoreScreen(
    workspaceState: WorkspaceUiState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onOpenModule: (ModuleId) -> Unit,
    onSignOut: () -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val permissions = workspaceState.activeTenant.business?.permissions.orEmpty()
    val groupedModules = remember(permissions) {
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
            isDestructive = true,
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
                .widthIn(max = ScmTheme.dimens.maxReadableContentWidth)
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
                    ScmSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = stringResource(R.string.action_search),
                        modifier = Modifier.testTag("more_search_input"),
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
                            onClick = { onOpenModule(module) },
                        )
                    }
                }
            }

            item {
                ScmDangerButton(
                    text = stringResource(R.string.action_sign_out),
                    onClick = { showSignOutDialog = true },
                    leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("more_sign_out_button"),
                )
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
    isDesignPreview: Boolean,
    onNavigateBack: () -> Unit,
    onShowSnackbar: (String, ScmSnackbarTone) -> Unit,
    enableLiveApi: Boolean = false,
) {
    val moduleTitle = stringResource(module.titleRes)
    val toastPreviewText = stringResource(R.string.preview_snackbar_message, moduleTitle)
    val previewSpec = remember(module) { DesignPreviewCatalog.specFor(module) }
    var previewState by remember(module) { mutableStateOf(ModulePreviewState.SAMPLE) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = { Text(moduleTitle) },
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
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = ScmTheme.dimens.maxReadableContentWidth)
                    .testTag("module_detail_screen_${module.key}"),
                contentPadding = PaddingValues(ScmSpacing.md),
                verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
            ) {
                if (isDesignPreview) {
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            item {
                                FilterChip(
                                    selected = previewState == ModulePreviewState.SAMPLE,
                                    onClick = { previewState = ModulePreviewState.SAMPLE },
                                    label = { Text(stringResource(R.string.preview_state_ready)) },
                                    modifier = Modifier.testTag("preview_chip_sample"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = previewState == ModulePreviewState.LOADING,
                                    onClick = { previewState = ModulePreviewState.LOADING },
                                    label = { Text(stringResource(R.string.preview_state_loading)) },
                                    modifier = Modifier.testTag("preview_chip_loading"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = previewState == ModulePreviewState.EMPTY,
                                    onClick = { previewState = ModulePreviewState.EMPTY },
                                    label = { Text(stringResource(R.string.preview_state_empty)) },
                                    modifier = Modifier.testTag("preview_chip_empty"),
                                )
                            }
                            item {
                                FilterChip(
                                    selected = previewState == ModulePreviewState.ERROR,
                                    onClick = { previewState = ModulePreviewState.ERROR },
                                    label = { Text(stringResource(R.string.preview_state_error)) },
                                    modifier = Modifier.testTag("preview_chip_error"),
                                )
                            }
                        }
                    }

                    when (previewState) {
                        ModulePreviewState.SAMPLE -> {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ScmMetricCard(
                                        title = previewSpec.kpis.first.title,
                                        value = previewSpec.kpis.first.value,
                                        subtitle = previewSpec.kpis.first.subtitle,
                                        icon = module.icon,
                                        tone = previewSpec.kpis.first.tone,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ScmMetricCard(
                                        title = previewSpec.kpis.second.title,
                                        value = previewSpec.kpis.second.value,
                                        subtitle = previewSpec.kpis.second.subtitle,
                                        icon = Icons.Rounded.VerifiedUser,
                                        tone = previewSpec.kpis.second.tone,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            previewSpec.chartValues?.let { series ->
                                item {
                                    ScmSurfaceCard {
                                        Text(
                                            text = moduleTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        ScmLineTrendChart(points = series)
                                    }
                                }
                            }
                            item {
                                ScmDataTableCard(
                                    title = previewSpec.tableTitle,
                                    columnHeaders = previewSpec.tableHeaders,
                                    rows = previewSpec.tableRows,
                                    badgeLabel = stringResource(R.string.preview_badge_sample),
                                )
                            }
                            item {
                                ScmSecondaryButton(
                                    text = stringResource(R.string.preview_snackbar_action),
                                    leadingIcon = Icons.Rounded.NotificationsActive,
                                    onClick = { onShowSnackbar(toastPreviewText, ScmSnackbarTone.INFO) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("module_detail_snackbar_button"),
                                )
                            }
                        }
                        ModulePreviewState.LOADING -> {
                            item { ScmKpiRowSkeleton() }
                            item { ScmListSkeleton(itemCount = 4) }
                        }
                        ModulePreviewState.EMPTY -> {
                            item {
                                ScmEmptyStateCard(
                                    icon = module.icon,
                                    title = moduleTitle,
                                    description = stringResource(R.string.module_detail_rule_source_of_truth),
                                    badgeLabel = stringResource(R.string.stage_scheduled, module.scheduledStage),
                                    badgeTone = StatusTone.WARNING,
                                )
                            }
                        }
                        ModulePreviewState.ERROR -> {
                            item {
                                ScmErrorStateCard(
                                    title = stringResource(R.string.error_network),
                                    description = stringResource(R.string.module_detail_rule_source_of_truth),
                                    onRetry = {
                                        previewState = ModulePreviewState.SAMPLE
                                        onShowSnackbar(toastPreviewText, ScmSnackbarTone.SUCCESS)
                                    },
                                )
                            }
                        }
                    }
                } else if (enableLiveApi) {
                    item {
                        LiveModuleOperationsContent(
                            module = module,
                            onShowSnackbar = onShowSnackbar,
                        )
                    }
                } else {
                    item {
                        ScmEmptyStateCard(
                            icon = module.icon,
                            title = moduleTitle,
                            description = stringResource(R.string.module_detail_rule_source_of_truth),
                            badgeLabel = if (module.isStage1Active) {
                                stringResource(R.string.stage_ready)
                            } else {
                                stringResource(R.string.stage_scheduled, module.scheduledStage)
                            },
                            badgeTone = if (module.isStage1Active) StatusTone.SUCCESS else StatusTone.WARNING,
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
                        if (isDesignPreview) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.preview_production_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
