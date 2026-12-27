package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.feature.shell.presentation.WorkspaceViewModel
import com.example.navigation.SmartCommerceRoot
import com.example.ui.theme.SmartCommerceTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val workspaceViewModel: WorkspaceViewModel = hiltViewModel()
            val workspaceState by workspaceViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(workspaceState.preferences.language) {
                val targetTag = workspaceState.preferences.language.tag
                val currentTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
                if (!currentTags.equals(targetTag, ignoreCase = true)) {
                    AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags(targetTag),
                    )
                }
            }

            SmartCommerceTheme(
                themeMode = workspaceState.preferences.themeMode,
                language = workspaceState.preferences.language,
            ) {
                SmartCommerceRoot(
                    workspaceState = workspaceState,
                    onSelectLanguage = workspaceViewModel::selectLanguage,
                    onSelectThemeMode = workspaceViewModel::selectThemeMode,
                    onToggleLightDark = workspaceViewModel::toggleLightDarkTheme,
                    onSwitchBusiness = workspaceViewModel::switchBusiness,
                    onSwitchBranch = workspaceViewModel::switchBranch,
                    onSignOut = workspaceViewModel::signOut,
                    onRefreshBusinesses = workspaceViewModel::refreshBusinesses,
                    onCreateBusiness = workspaceViewModel::createBusiness,
                    onAcceptInvitation = workspaceViewModel::acceptInvitation,
                    onClearTenantFeedback = workspaceViewModel::clearTenantFeedback,
                )
            }
        }
    }
}
