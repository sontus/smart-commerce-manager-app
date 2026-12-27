package com.example.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.core.common.AppLanguage
import com.example.core.common.ThemeMode
import com.example.feature.auth.domain.AuthSessionState
import com.example.feature.auth.presentation.LoginRoute
import com.example.feature.business.presentation.BusinessSwitcherSheet
import com.example.feature.shell.domain.ModuleId
import com.example.feature.shell.presentation.HomeScreen
import com.example.feature.shell.presentation.ModuleDetailScreen
import com.example.feature.shell.presentation.MoreScreen
import com.example.feature.shell.presentation.PosShellScreen
import com.example.feature.shell.presentation.ProductsShellScreen
import com.example.feature.shell.presentation.ReportsShellScreen
import com.example.feature.shell.presentation.WorkspaceUiState
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.IconButton
import com.example.feature.auth.presentation.UserProfileScreen
import com.example.feature.business.domain.CreateBusinessInput
import com.example.feature.business.presentation.BranchManagementScreen
import com.example.feature.business.presentation.BusinessManagementScreen
import com.example.feature.catalog.presentation.InventorySubSection
import com.example.feature.catalog.presentation.ProductsLiveScreen
import com.example.feature.dashboard.presentation.ReportsLiveScreen
import com.example.feature.pos.presentation.PosLiveScreen
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose route definitions.
 */
sealed interface ScmRoute {
    @Serializable data object Home : ScmRoute
    @Serializable data object Products : ScmRoute
    @Serializable data object Pos : ScmRoute
    @Serializable data object Reports : ScmRoute
    @Serializable data object More : ScmRoute
    @Serializable data class ModuleDetail(val moduleKey: String) : ScmRoute
    @Serializable data object BusinessManagement : ScmRoute
    @Serializable data object BranchManagement : ScmRoute
    @Serializable data object UserProfile : ScmRoute
    @Serializable data class CatalogWorkspace(
        val initialTab: Int = 0,
        val initialInventorySection: Int = 0,
    ) : ScmRoute
}

private data class TopLevelDestination(
    val route: ScmRoute,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(ScmRoute.Home, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_tab_home"),
    TopLevelDestination(ScmRoute.Products, R.string.nav_products, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_tab_products"),
    TopLevelDestination(ScmRoute.Pos, R.string.nav_pos, Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale, "nav_tab_pos"),
    TopLevelDestination(ScmRoute.Reports, R.string.nav_reports, Icons.Rounded.Analytics, Icons.Outlined.Analytics, "nav_tab_reports"),
    TopLevelDestination(ScmRoute.More, R.string.nav_more, Icons.Rounded.GridView, Icons.Outlined.GridView, "nav_tab_more"),
)

@Composable
fun SmartCommerceRoot(
    workspaceState: WorkspaceUiState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleLightDark: () -> Unit,
    onSwitchBusiness: (String) -> Unit,
    onSwitchBranch: (String?) -> Unit,
    onSignOut: () -> Unit,
    onRefreshBusinesses: () -> Unit = {},
    onCreateBusiness: (CreateBusinessInput) -> Unit = {},
    onAcceptInvitation: (String) -> Unit = {},
    onClearTenantFeedback: () -> Unit = {},
) {
    val guardDestination = NavigationGuardEvaluator.evaluate(
        sessionState = workspaceState.sessionState,
        activeBusinessId = workspaceState.activeTenant.business?.id,
    )

    when (guardDestination) {
        NavigationGuardDestination.SESSION_LOADING -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("session_loading_guard"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = stringResource(R.string.loading_workspace),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        NavigationGuardDestination.AUTH_LOGIN -> {
            val expired = (workspaceState.sessionState as? AuthSessionState.Unauthenticated)?.sessionExpiredNotice == true
            LoginRoute(
                sessionExpiredNotice = expired,
                language = workspaceState.preferences.language,
                themeMode = workspaceState.preferences.themeMode,
                onSelectLanguage = onSelectLanguage,
                onToggleTheme = onToggleLightDark,
            )
        }
        NavigationGuardDestination.BUSINESS_SELECTION -> {
            BusinessSelectionGuardScreen(
                businesses = workspaceState.businesses,
                onSelectBusiness = onSwitchBusiness,
                onSignOut = onSignOut,
                isBusy = workspaceState.isSwitchingTenant,
                error = workspaceState.tenantError,
                onRefreshBusinesses = onRefreshBusinesses,
                onCreateBusiness = onCreateBusiness,
                onAcceptInvitation = onAcceptInvitation,
            )
        }
        NavigationGuardDestination.WORKSPACE_SHELL -> {
            AuthenticatedWorkspaceShell(
                workspaceState = workspaceState,
                onSelectLanguage = onSelectLanguage,
                onSelectThemeMode = onSelectThemeMode,
                onSwitchBusiness = onSwitchBusiness,
                onSwitchBranch = onSwitchBranch,
                onSignOut = onSignOut,
                onClearTenantFeedback = onClearTenantFeedback,
                useLiveViewModels = !workspaceState.activeTenant.isPrototypeSession,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedWorkspaceShell(
    workspaceState: WorkspaceUiState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSwitchBusiness: (String) -> Unit,
    onSwitchBranch: (String?) -> Unit,
    onSignOut: () -> Unit,
    onClearTenantFeedback: () -> Unit = {},
    useLiveViewModels: Boolean = false,
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    var showBusinessSwitcher by remember { mutableStateOf(false) }
    val snackbarController = com.example.core.designsystem.rememberScmSnackbarController()
    val businessSwitchedMsg = stringResource(R.string.snackbar_business_switched)
    val branchSwitchedMsg = stringResource(R.string.snackbar_branch_switched)
    val isDesignPreview = workspaceState.activeTenant.isPrototypeSession

    val isTopLevelRoute = topLevelDestinations.any { dest ->
        currentDestination?.hasRoute(dest.route::class) == true
    }

    val navigateToTopLevel: (ScmRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(workspaceState.tenantError) {
        workspaceState.tenantError?.let { err ->
            snackbarController.show(
                message = err.message ?: "Unable to complete workspace action.",
                tone = com.example.core.designsystem.ScmSnackbarTone.ERROR,
            )
            onClearTenantFeedback()
        }
    }

    LaunchedEffect(workspaceState.tenantNotice) {
        workspaceState.tenantNotice?.let { note ->
            snackbarController.show(
                message = note,
                tone = com.example.core.designsystem.ScmSnackbarTone.SUCCESS,
            )
            onClearTenantFeedback()
        }
    }

    if (showBusinessSwitcher) {
        BusinessSwitcherSheet(
            businesses = workspaceState.businesses,
            branches = workspaceState.branches,
            activeBusinessId = workspaceState.activeTenant.business?.id,
            activeBranchId = workspaceState.activeTenant.branch?.id,
            isSwitching = workspaceState.isSwitchingTenant,
            onSwitchBusiness = { id ->
                onSwitchBusiness(id)
                snackbarController.show(
                    message = businessSwitchedMsg,
                    tone = com.example.core.designsystem.ScmSnackbarTone.SUCCESS,
                )
            },
            onSwitchBranch = { id ->
                onSwitchBranch(id)
                snackbarController.show(
                    message = branchSwitchedMsg,
                    tone = com.example.core.designsystem.ScmSnackbarTone.INFO,
                )
            },
            onManageBusiness = if (useLiveViewModels) {
                {
                    showBusinessSwitcher = false
                    navController.navigate(ScmRoute.BusinessManagement)
                }
            } else null,
            onManageBranches = if (useLiveViewModels) {
                {
                    showBusinessSwitcher = false
                    navController.navigate(ScmRoute.BranchManagement)
                }
            } else null,
            onDismiss = { showBusinessSwitcher = false },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= com.example.ui.theme.ScmTheme.dimens.tabletNavigationRailBreakpoint

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                com.example.core.designsystem.ScmSnackbarHost(
                    hostState = snackbarController.hostState,
                )
            },
            topBar = {
                if (isTopLevelRoute) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        title = {
                            Surface(
                                onClick = { showBusinessSwitcher = true },
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.testTag("business_switcher_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Business,
                                        contentDescription = stringResource(R.string.cd_business_icon),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = workspaceState.activeTenant.business?.name
                                                ?: stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = workspaceState.activeTenant.branch?.name
                                                ?: stringResource(R.string.all_branches_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = stringResource(R.string.action_switch_business),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    navController.navigate(ScmRoute.ModuleDetail(ModuleId.NOTIFICATIONS.key))
                                },
                                modifier = Modifier.testTag("topbar_notifications_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = stringResource(R.string.mod_notifications),
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (useLiveViewModels) {
                                        navController.navigate(ScmRoute.UserProfile)
                                    } else {
                                        navController.navigate(ScmRoute.ModuleDetail(ModuleId.USER_PROFILE.key))
                                    }
                                },
                                modifier = Modifier.testTag("topbar_profile_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = stringResource(R.string.mod_user_profile),
                                )
                            }
                        },
                    )
                }
            },
            bottomBar = {
                if (isTopLevelRoute && !useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isTopLevelRoute && useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        topLevelDestinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                val activeBusiness = workspaceState.activeTenant.business
                val activeBranch = workspaceState.activeTenant.branch
                val activeCurrency = activeBusiness?.currencyCode ?: "BDT"

                val openModuleRoute: (ModuleId) -> Unit = { module ->
                    if (useLiveViewModels) {
                        when (module) {
                            ModuleId.BUSINESS_MANAGEMENT,
                            ModuleId.BUSINESS_SETTINGS,
                            -> navController.navigate(ScmRoute.BusinessManagement)
                            ModuleId.BRANCH_MANAGEMENT -> navController.navigate(ScmRoute.BranchManagement)
                            ModuleId.USER_PROFILE,
                            ModuleId.AUTHENTICATION,
                            -> navController.navigate(ScmRoute.UserProfile)
                            ModuleId.DASHBOARD -> navigateToTopLevel(ScmRoute.Home)
                            ModuleId.REPORTS_ANALYTICS -> navigateToTopLevel(ScmRoute.Reports)
                            ModuleId.POS -> navigateToTopLevel(ScmRoute.Pos)
                            ModuleId.PRODUCTS -> navigateToTopLevel(ScmRoute.Products)
                            ModuleId.CATEGORIES_BRANDS -> navController.navigate(
                                ScmRoute.CatalogWorkspace(initialTab = 1),
                            )
                            ModuleId.INVENTORY -> navController.navigate(
                                ScmRoute.CatalogWorkspace(
                                    initialTab = 2,
                                    initialInventorySection = InventorySubSection.STOCKS.ordinal,
                                ),
                            )
                            ModuleId.STOCK_ADJUSTMENT -> navController.navigate(
                                ScmRoute.CatalogWorkspace(
                                    initialTab = 2,
                                    initialInventorySection = InventorySubSection.ADJUSTMENTS.ordinal,
                                ),
                            )
                            ModuleId.STOCK_TRANSFER -> navController.navigate(
                                ScmRoute.CatalogWorkspace(
                                    initialTab = 2,
                                    initialInventorySection = InventorySubSection.TRANSFERS.ordinal,
                                ),
                            )
                            else -> navController.navigate(ScmRoute.ModuleDetail(module.key))
                        }
                    } else {
                        navController.navigate(ScmRoute.ModuleDetail(module.key))
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ScmRoute.Home,
                    modifier = Modifier.weight(1f),
                ) {
                    composable<ScmRoute.Home> {
                        HomeScreen(
                            workspaceState = workspaceState,
                            onOpenBusinessSwitcher = { showBusinessSwitcher = true },
                            onNavigateToProducts = { navigateToTopLevel(ScmRoute.Products) },
                            onNavigateToPos = { navigateToTopLevel(ScmRoute.Pos) },
                            onNavigateToMore = { navigateToTopLevel(ScmRoute.More) },
                            onOpenBusinessManagement = { openModuleRoute(ModuleId.BUSINESS_MANAGEMENT) },
                            onOpenBranchManagement = { openModuleRoute(ModuleId.BRANCH_MANAGEMENT) },
                            onOpenProfile = { openModuleRoute(ModuleId.USER_PROFILE) },
                            onOpenNotifications = { openModuleRoute(ModuleId.NOTIFICATIONS) },
                            onOpenSubscription = { openModuleRoute(ModuleId.SUBSCRIPTION_BILLING) },
                            enableLiveDashboard = useLiveViewModels,
                        )
                    }
                    composable<ScmRoute.Products> {
                        if (useLiveViewModels) {
                            ProductsLiveScreen(
                                businessId = activeBusiness?.id,
                                currencyCode = activeCurrency,
                                isDesignPreview = isDesignPreview,
                                onOpenModule = openModuleRoute,
                                onShowSnackbar = { msg, tone ->
                                    snackbarController.show(message = msg, tone = tone)
                                },
                            )
                        } else {
                            ProductsShellScreen(
                                isDesignPreview = isDesignPreview,
                                onOpenModule = openModuleRoute,
                            )
                        }
                    }
                    composable<ScmRoute.Pos> {
                        if (useLiveViewModels) {
                            PosLiveScreen(
                                businessId = activeBusiness?.id,
                                branchId = activeBranch?.id,
                                currencyCode = activeCurrency,
                                isDesignPreview = isDesignPreview,
                                onOpenModule = openModuleRoute,
                                onShowSnackbar = { msg, tone ->
                                    snackbarController.show(message = msg, tone = tone)
                                },
                            )
                        } else {
                            PosShellScreen(
                                isDesignPreview = isDesignPreview,
                                onOpenModule = openModuleRoute,
                            )
                        }
                    }
                    composable<ScmRoute.Reports> {
                        if (useLiveViewModels) {
                            ReportsLiveScreen(
                                businessId = activeBusiness?.id,
                                branchId = activeBranch?.id,
                                isDesignPreview = isDesignPreview,
                            )
                        } else {
                            ReportsShellScreen(
                                isDesignPreview = isDesignPreview,
                                onOpenModule = openModuleRoute,
                            )
                        }
                    }
                    composable<ScmRoute.More> {
                        MoreScreen(
                            workspaceState = workspaceState,
                            onSelectLanguage = onSelectLanguage,
                            onSelectThemeMode = onSelectThemeMode,
                            onOpenModule = openModuleRoute,
                            onSignOut = onSignOut,
                        )
                    }
                    composable<ScmRoute.BusinessManagement> {
                        BusinessManagementScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onShowSnackbar = { msg, tone ->
                                snackbarController.show(message = msg, tone = tone)
                            },
                        )
                    }
                    composable<ScmRoute.BranchManagement> {
                        BranchManagementScreen(
                            activeBranchId = activeBranch?.id,
                            onSelectBranch = { branchId ->
                                onSwitchBranch(branchId)
                                snackbarController.show(
                                    message = branchSwitchedMsg,
                                    tone = com.example.core.designsystem.ScmSnackbarTone.INFO,
                                )
                            },
                            onNavigateBack = { navController.popBackStack() },
                            onShowSnackbar = { msg, tone ->
                                snackbarController.show(message = msg, tone = tone)
                            },
                        )
                    }
                    composable<ScmRoute.UserProfile> {
                        UserProfileScreen(
                            onNavigateBack = { navController.popBackStack() },
                            onSignOut = onSignOut,
                            onShowSnackbar = { msg, tone ->
                                snackbarController.show(message = msg, tone = tone)
                            },
                        )
                    }
                    composable<ScmRoute.CatalogWorkspace> { backStackEntry ->
                        val args = backStackEntry.toRoute<ScmRoute.CatalogWorkspace>()
                        val invSection = InventorySubSection.entries.getOrElse(args.initialInventorySection) {
                            InventorySubSection.STOCKS
                        }
                        val titleRes = when {
                            args.initialTab == 1 -> R.string.mod_categories_brands
                            args.initialTab == 2 && invSection == InventorySubSection.ADJUSTMENTS -> R.string.mod_stock_adjustment
                            args.initialTab == 2 && invSection == InventorySubSection.TRANSFERS -> R.string.mod_stock_transfer
                            args.initialTab == 2 -> R.string.mod_inventory
                            else -> R.string.mod_products
                        }
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = { Text(text = stringResource(titleRes)) },
                                    navigationIcon = {
                                        IconButton(
                                            onClick = { navController.popBackStack() },
                                            modifier = Modifier.testTag("catalog_workspace_back"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = stringResource(R.string.cd_back),
                                            )
                                        }
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                    ),
                                )
                            },
                            containerColor = MaterialTheme.colorScheme.background,
                        ) { catalogPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(catalogPadding),
                            ) {
                                ProductsLiveScreen(
                                    businessId = activeBusiness?.id,
                                    currencyCode = activeCurrency,
                                    isDesignPreview = isDesignPreview,
                                    onOpenModule = openModuleRoute,
                                    onShowSnackbar = { msg, tone ->
                                        snackbarController.show(message = msg, tone = tone)
                                    },
                                    initialTab = args.initialTab,
                                    initialInventorySection = invSection,
                                )
                            }
                        }
                    }
                    composable<ScmRoute.ModuleDetail> { backStackEntry ->
                        val detail = backStackEntry.toRoute<ScmRoute.ModuleDetail>()
                        val module = ModuleId.fromKey(detail.moduleKey) ?: ModuleId.DASHBOARD
                        ModuleDetailScreen(
                            module = module,
                            isDesignPreview = isDesignPreview,
                            onNavigateBack = { navController.popBackStack() },
                            onShowSnackbar = { msg, tone ->
                                snackbarController.show(message = msg, tone = tone)
                            },
                            enableLiveApi = useLiveViewModels,
                        )
                    }
                }
            }
        }
    }
}
