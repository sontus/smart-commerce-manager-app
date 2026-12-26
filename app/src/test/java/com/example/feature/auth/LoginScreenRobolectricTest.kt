package com.example.feature.auth

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.common.AppLanguage
import com.example.core.common.ThemeMode
import com.example.feature.auth.presentation.LoginScreen
import com.example.feature.auth.presentation.LoginUiState
import com.example.ui.theme.SmartCommerceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LoginScreenRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `login screen renders language switches, session expired banner, and triggers callbacks`() {
        var selectedLanguage = AppLanguage.ENGLISH
        var prototypeClicked = false

        composeRule.setContent {
            SmartCommerceTheme {
                LoginScreen(
                    uiState = LoginUiState(isBackendConfigured = false),
                    sessionExpiredNotice = true,
                    language = selectedLanguage,
                    themeMode = ThemeMode.LIGHT,
                    onSelectLanguage = { selectedLanguage = it },
                    onToggleTheme = {},
                    onEmailChanged = {},
                    onPasswordChanged = {},
                    onTogglePasswordVisibility = {},
                    onSignInClicked = {},
                    onEnterPrototypeMode = { prototypeClicked = true },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("error_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_email_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_password_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_submit_button").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("language_toggle_bn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(AppLanguage.BENGALI, selectedLanguage)

        composeRule.onNodeWithTag("login_prototype_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(prototypeClicked)
    }
}
