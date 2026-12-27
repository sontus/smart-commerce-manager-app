package com.example.feature.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.designsystem.ScmConfirmDialog
import com.example.core.designsystem.ScmDangerButton
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmSnackbarTone
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.StatusTone
import com.example.feature.auth.domain.AuthRepository
import com.example.feature.auth.domain.AuthSessionState
import com.example.feature.business.domain.BusinessRepository
import com.example.ui.theme.ScmTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UserProfileUiState(
    val isRefreshing: Boolean = false,
    val error: ApiError? = null,
)

@HiltViewModel
class UserProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val businessRepository: BusinessRepository,
) : ViewModel() {

    val sessionState = authRepository.sessionState
    val permissions = businessRepository.activePermissionsFlow
    val activeRole = businessRepository.activeRoleFlow

    private val _uiState = MutableStateFlow(UserProfileUiState())
    val uiState: StateFlow<UserProfileUiState> = _uiState.asStateFlow()

    fun refreshProfile(onDone: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, error = null) }
            val result = authRepository.refreshProfile()
            businessRepository.refreshPermissionsSummary()
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isRefreshing = false) }
                    onDone("Profile & RBAC permissions refreshed.")
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isRefreshing = false, error = result.error) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserProfileScreen(
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit,
    onShowSnackbar: (String, ScmSnackbarTone) -> Unit,
    viewModel: UserProfileViewModel = hiltViewModel(),
) {
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSignOutDialog by remember { mutableStateOf(false) }

    val user = (session as? AuthSessionState.Authenticated)?.user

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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                title = { Text(stringResource(R.string.mod_user_profile)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("profile_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.refreshProfile { msg -> onShowSnackbar(msg, ScmSnackbarTone.SUCCESS) }
                        },
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_retry))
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
                    .testTag("user_profile_screen"),
                contentPadding = PaddingValues(ScmSpacing.md),
                verticalArrangement = Arrangement.spacedBy(ScmSpacing.md),
            ) {
                uiState.error?.let { err ->
                    item { ScmErrorBanner(error = err) }
                }

                item {
                    ScmSurfaceCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user?.name ?: "Smart Commerce User",
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = user?.email.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                user?.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                                    Text(
                                        text = phone,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            ScmStatusChip(
                                label = activeRole ?: user?.roleLabel ?: "Member",
                                tone = StatusTone.PRIMARY,
                                icon = Icons.Rounded.VerifiedUser,
                            )
                        }
                    }
                }

                item {
                    ScmSurfaceCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = ScmTheme.semanticColors.success,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Active RBAC Permissions (${permissions.size})",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val displayGrants = if (permissions.isEmpty()) listOf("Backend Verified") else permissions.take(18).toList()
                            displayGrants.forEach { perm ->
                                ScmStatusChip(label = perm, tone = StatusTone.NEUTRAL)
                            }
                        }
                    }
                }

                item {
                    ScmDangerButton(
                        text = stringResource(R.string.action_sign_out),
                        leadingIcon = Icons.AutoMirrored.Rounded.Logout,
                        onClick = { showSignOutDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_sign_out_button"),
                    )
                }
            }
        }
    }
}
