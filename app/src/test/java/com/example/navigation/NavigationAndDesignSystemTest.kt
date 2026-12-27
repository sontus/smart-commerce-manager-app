package com.example.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.core.common.AppLanguage
import com.example.core.common.ThemeMode
import com.example.core.datastore.AppPreferences
import com.example.core.network.ApiConfig
import com.example.core.network.ApiEnvironment
import com.example.feature.auth.domain.AuthSessionState
import com.example.feature.auth.domain.UserProfile
import com.example.feature.business.domain.ActiveTenantContext
import com.example.feature.business.domain.BranchSummary
import com.example.feature.business.domain.BusinessSummary
import com.example.feature.shell.domain.ModuleId
import com.example.feature.shell.presentation.DesignPreviewCatalog
import com.example.feature.shell.presentation.ModuleDetailScreen
import com.example.feature.shell.presentation.WorkspaceUiState
import com.example.ui.theme.SmartCommerceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavigationAndDesignSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleUser = UserProfile(
        id = "u_1",
        name = "Workspace Evaluator",
        email = "preview@smartcommerce.local",
        roleLabel = "Owner",
    )

    private val sampleBusiness = BusinessSummary(
        id = "biz_1",
        name = "Dhaka Smart Mart",
        businessType = "Retail & Grocery",
        currencyCode = "BDT",
        subscriptionPlan = "Business Pro",
        roleName = "Owner",
        permissions = setOf("*"),
    )

    private val sampleBranch = BranchSummary(
        id = "br_1",
        businessId = "biz_1",
        name = "Gulshan Flagship",
        code = "DHK-01",
        city = "Dhaka",
        isDefault = true,
    )

    private fun workspaceReadyState(isPreview: Boolean = true): WorkspaceUiState = WorkspaceUiState(
        sessionState = AuthSessionState.Authenticated(sampleUser, isPrototypeSession = isPreview),
        preferences = AppPreferences(language = AppLanguage.ENGLISH, themeMode = ThemeMode.LIGHT),
        businesses = listOf(sampleBusiness),
        branches = listOf(sampleBranch),
        activeTenant = ActiveTenantContext(
            business = sampleBusiness,
            branch = sampleBranch,
            isPrototypeSession = isPreview,
        ),
        isBackendConfigured = true,
    )

    @Test
    fun navigationGuardEvaluator_enforcesAuthAndBusinessSelection() {
        assertEquals(
            NavigationGuardDestination.SESSION_LOADING,
            NavigationGuardEvaluator.evaluate(AuthSessionState.Checking, null),
        )
        assertEquals(
            NavigationGuardDestination.AUTH_LOGIN,
            NavigationGuardEvaluator.evaluate(AuthSessionState.Unauthenticated(), "biz_1"),
        )
        assertEquals(
            NavigationGuardDestination.BUSINESS_SELECTION,
            NavigationGuardEvaluator.evaluate(
                AuthSessionState.Authenticated(sampleUser, isPrototypeSession = false),
                activeBusinessId = null,
            ),
        )
        assertEquals(
            NavigationGuardDestination.WORKSPACE_SHELL,
            NavigationGuardEvaluator.evaluate(
                AuthSessionState.Authenticated(sampleUser, isPrototypeSession = false),
                activeBusinessId = "biz_1",
            ),
        )
    }

    @Test
    fun apiConfig_parsesDevAndProdEnvironmentsSafely() {
        val devConfig = ApiConfig(
            baseUrl = "https://dev.smartcommerce.test/api/v1",
            environment = ApiEnvironment.fromWireName("development"),
        )
        assertTrue(devConfig.isConfigured)
        assertTrue(devConfig.isDevelopment)
        assertEquals("https://dev.smartcommerce.test/api/v1/", devConfig.normalizedBaseUrl)

        val unconfiguredProd = ApiConfig(
            baseUrl = "",
            environment = ApiEnvironment.fromWireName("production"),
        )
        assertFalse(unconfiguredProd.isConfigured)
        assertFalse(unconfiguredProd.isDevelopment)
        assertFalse(ApiConfig.isValidHttpsUrl("http://insecure.example.com/api"))
    }

    @Test
    fun all29PlannedModules_haveUniqueKeysAndDesignPreviewSpecs() {
        assertEquals(29, ModuleId.entries.size)
        val keys = ModuleId.entries.map { it.key }.toSet()
        assertEquals(29, keys.size)

        ModuleId.entries.forEach { module ->
            assertEquals(module, ModuleId.fromKey(module.key))
            val spec = DesignPreviewCatalog.specFor(module)
            assertNotNull(spec)
            assertTrue(spec.tableRows.isNotEmpty())
        }
    }

    @Test
    fun businessSelectionGuard_rendersWhenAuthenticatedWithoutActiveBusiness() {
        var selectedBusinessId: String? = null
        val state = WorkspaceUiState(
            sessionState = AuthSessionState.Authenticated(sampleUser, isPrototypeSession = false),
            businesses = listOf(sampleBusiness),
            activeTenant = ActiveTenantContext(business = null, branch = null),
        )

        composeRule.setContent {
            SmartCommerceTheme {
                SmartCommerceRoot(
                    workspaceState = state,
                    onSelectLanguage = {},
                    onSelectThemeMode = {},
                    onToggleLightDark = {},
                    onSwitchBusiness = { selectedBusinessId = it },
                    onSwitchBranch = {},
                    onSignOut = {},
                )
            }
        }

        composeRule.onNodeWithTag("business_selection_guard_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("guard_business_item_biz_1").performClick()
        assertEquals("biz_1", selectedBusinessId)
    }

    @Test
    fun mainNavigation_navigatesAcrossAllFiveTabsAndModuleDetailStates() {
        composeRule.setContent {
            SmartCommerceTheme {
                AuthenticatedWorkspaceShell(
                    workspaceState = workspaceReadyState(isPreview = true),
                    onSelectLanguage = {},
                    onSelectThemeMode = {},
                    onSwitchBusiness = {},
                    onSwitchBranch = {},
                    onSignOut = {},
                )
            }
        }

        // Starts on Home
        composeRule.onNodeWithTag("home_screen_list").assertIsDisplayed()

        // Navigate to Products and open Products module placeholder screen
        composeRule.onNodeWithTag("nav_tab_products").performClick()
        composeRule.onNodeWithTag("products_shell_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("products_shell_screen")
            .performScrollToNode(hasTestTag("module_row_products"))
        composeRule.onNodeWithTag("module_row_products").performClick()
        composeRule.onNodeWithTag("module_detail_screen_products").assertIsDisplayed()

        // Exercise interactive Design System preview states (Loading -> Empty -> Error -> Sample)
        composeRule.onNodeWithTag("preview_chip_loading").performClick()
        composeRule.onNodeWithTag("preview_chip_empty").performClick()
        composeRule.onNodeWithTag("preview_chip_error").performClick()
        composeRule.onNodeWithTag("preview_chip_sample").performClick()

        // Navigate back to Products
        composeRule.onNodeWithTag("module_detail_back").performClick()
        composeRule.onNodeWithTag("products_shell_screen").assertIsDisplayed()

        // Navigate to POS
        composeRule.onNodeWithTag("nav_tab_pos").performClick()
        composeRule.onNodeWithTag("pos_shell_screen").assertIsDisplayed()

        // Navigate to Reports
        composeRule.onNodeWithTag("nav_tab_reports").performClick()
        composeRule.onNodeWithTag("reports_shell_screen").assertIsDisplayed()

        // Navigate to More
        composeRule.onNodeWithTag("nav_tab_more").performClick()
        composeRule.onNodeWithTag("more_screen_list").assertIsDisplayed()

        // Return to Home
        composeRule.onNodeWithTag("nav_tab_home").performClick()
        composeRule.onNodeWithTag("home_screen_list").assertIsDisplayed()
    }

    @Test
    fun moduleDetailScreen_productionModeHidesSampleDataChips() {
        composeRule.setContent {
            SmartCommerceTheme {
                ModuleDetailScreen(
                    module = ModuleId.ACCOUNTING,
                    isDesignPreview = false,
                    onNavigateBack = {},
                    onShowSnackbar = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithTag("module_detail_screen_accounting").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_chip_sample").assertDoesNotExist()
    }
}
