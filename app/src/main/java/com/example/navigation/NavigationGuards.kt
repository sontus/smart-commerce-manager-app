package com.example.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.DomainDisabled
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.core.designsystem.ScmDangerButton
import com.example.core.designsystem.ScmDataListItem
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.StatusTone
import com.example.feature.auth.domain.AuthSessionState
import com.example.feature.business.domain.BusinessSummary
import com.example.ui.theme.ScmTheme

/**
 * Deterministic top-level navigation guard state enforcing both
 * Sanctum authentication and active X-Business-ID selection.
 */
enum class NavigationGuardDestination {
    SESSION_LOADING,
    AUTH_LOGIN,
    BUSINESS_SELECTION,
    WORKSPACE_SHELL,
}

object NavigationGuardEvaluator {
    fun evaluate(
        sessionState: AuthSessionState,
        activeBusinessId: String?,
    ): NavigationGuardDestination = when (sessionState) {
        AuthSessionState.Checking -> NavigationGuardDestination.SESSION_LOADING
        is AuthSessionState.Unauthenticated -> NavigationGuardDestination.AUTH_LOGIN
        is AuthSessionState.Authenticated -> {
            if (activeBusinessId.isNullOrBlank()) {
                NavigationGuardDestination.BUSINESS_SELECTION
            } else {
                NavigationGuardDestination.WORKSPACE_SHELL
            }
        }
    }
}

/**
 * Navigation guard gate displayed whenever a user is authenticated
 * but has not selected an active business context yet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessSelectionGuardScreen(
    businesses: List<BusinessSummary>,
    onSelectBusiness: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.guard_business_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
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
                    .widthIn(max = ScmTheme.dimens.maxFormWidth)
                    .testTag("business_selection_guard_screen"),
                contentPadding = PaddingValues(ScmSpacing.md),
                verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(ScmSpacing.xs)) {
                        Text(
                            text = stringResource(R.string.guard_business_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.guard_business_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (businesses.isEmpty()) {
                    item {
                        ScmEmptyStateCard(
                            icon = Icons.Rounded.DomainDisabled,
                            title = stringResource(R.string.guard_business_empty_title),
                            description = stringResource(R.string.guard_business_empty_body),
                            badgeLabel = stringResource(R.string.module_detail_awaiting_api),
                            badgeTone = StatusTone.WARNING,
                        )
                    }
                } else {
                    items(businesses, key = { it.id }) { business ->
                        ScmDataListItem(
                            title = business.name,
                            subtitle = "${business.businessType} · ${business.roleName}",
                            leadingIcon = Icons.Rounded.Business,
                            trailingValue = business.currencyCode,
                            statusLabel = business.subscriptionPlan,
                            statusTone = StatusTone.PRIMARY,
                            onClick = { onSelectBusiness(business.id) },
                            modifier = Modifier.testTag("guard_business_item_${business.id}"),
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(ScmSpacing.sm))
                    ScmDangerButton(
                        text = stringResource(R.string.action_sign_out),
                        onClick = onSignOut,
                        leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guard_sign_out_button"),
                    )
                }
            }
        }
    }
}
