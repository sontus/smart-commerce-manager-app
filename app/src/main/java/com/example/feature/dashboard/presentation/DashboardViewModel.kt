package com.example.feature.dashboard.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.FilterChip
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.designsystem.ScmBarChart
import com.example.core.designsystem.ScmDataTableCard
import com.example.core.designsystem.ScmEmptyStateCard
import com.example.core.designsystem.ScmErrorBanner
import com.example.core.designsystem.ScmKpiRowSkeleton
import com.example.core.designsystem.ScmLineTrendChart
import com.example.core.designsystem.ScmListSkeleton
import com.example.core.designsystem.ScmMetricCard
import com.example.core.designsystem.ScmSpacing
import com.example.core.designsystem.ScmStatusChip
import com.example.core.designsystem.ScmSurfaceCard
import com.example.core.designsystem.StatusTone
import com.example.feature.dashboard.domain.AnalyticsReportSnapshot
import com.example.feature.dashboard.domain.AnalyticsReportType
import com.example.feature.dashboard.domain.DashboardRepository
import com.example.feature.dashboard.domain.DashboardSummary
import com.example.feature.shell.presentation.DesignPreviewCatalog
import com.example.ui.theme.ScmTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val isLoading: Boolean = false,
    val summary: DashboardSummary = DashboardSummary(),
    val error: ApiError? = null,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val dashboardRepository: DashboardRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var lastLoadedContextKey: String? = null

    fun ensureLoaded(businessId: String?, branchId: String?, isDesignPreview: Boolean, force: Boolean = false) {
        if (isDesignPreview || businessId.isNullOrBlank()) return
        val key = "$businessId|${branchId.orEmpty()}"
        if (!force && key == lastLoadedContextKey) return
        lastLoadedContextKey = key

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = dashboardRepository.fetchDashboardSummary(branchId)) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, summary = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, error = result.error) }
            }
        }
    }
}

data class ReportsUiState(
    val selectedType: AnalyticsReportType = AnalyticsReportType.OVERVIEW,
    val isLoading: Boolean = false,
    val snapshot: AnalyticsReportSnapshot? = null,
    val error: ApiError? = null,
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val dashboardRepository: DashboardRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReportsUiState())
    val uiState: StateFlow<ReportsUiState> = _uiState.asStateFlow()

    fun loadReport(
        type: AnalyticsReportType,
        businessId: String?,
        branchId: String?,
        isDesignPreview: Boolean,
    ) {
        _uiState.update { it.copy(selectedType = type, error = null) }
        if (isDesignPreview || businessId.isNullOrBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = dashboardRepository.fetchAnalyticsReport(type, branchId)) {
                is AppResult.Success -> _uiState.update { it.copy(isLoading = false, snapshot = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, error = result.error) }
            }
        }
    }
}

@Composable
fun ReportsLiveScreen(
    businessId: String?,
    branchId: String?,
    isDesignPreview: Boolean,
    viewModel: ReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(businessId, branchId, isDesignPreview) {
        viewModel.loadReport(state.selectedType, businessId, branchId, isDesignPreview)
    }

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
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.mod_reports_analytics),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { viewModel.loadReport(state.selectedType, businessId, branchId, isDesignPreview) },
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.action_retry))
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AnalyticsReportType.entries) { type ->
                        FilterChip(
                            selected = state.selectedType == type,
                            onClick = { viewModel.loadReport(type, businessId, branchId, isDesignPreview) },
                            label = { Text(type.label) },
                            modifier = Modifier.testTag("report_tab_${type.name.lowercase()}"),
                        )
                    }
                }
            }

            if (isDesignPreview) {
                item {
                    ScmSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${state.selectedType.label} Analytics",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            ScmStatusChip(
                                label = stringResource(R.string.preview_badge_sample),
                                tone = StatusTone.WARNING,
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        ScmLineTrendChart(points = DesignPreviewCatalog.homeTrendSeries)
                        Spacer(modifier = Modifier.height(14.dp))
                        ScmBarChart(values = listOf(0.45f, 0.68f, 0.58f, 0.84f, 0.72f, 0.94f, 0.79f))
                    }
                }
            } else {
                state.error?.let { err ->
                    item {
                        ScmErrorBanner(
                            error = err,
                            onRetry = { viewModel.loadReport(state.selectedType, businessId, branchId, false) },
                        )
                    }
                }

                if (state.isLoading) {
                    item { ScmKpiRowSkeleton() }
                    item { ScmListSkeleton(itemCount = 3) }
                } else {
                    val snap = state.snapshot
                    if (snap == null || (snap.metrics.isEmpty() && snap.rows.isEmpty() && snap.chartPoints.isEmpty())) {
                        item {
                            ScmEmptyStateCard(
                                icon = Icons.Rounded.Analytics,
                                title = "${state.selectedType.label} Report",
                                description = "No analytics records returned for the selected business and branch period yet.",
                                badgeLabel = stringResource(R.string.live_api_badge),
                                badgeTone = StatusTone.PRIMARY,
                            )
                        }
                    } else {
                        if (snap.metrics.isNotEmpty()) {
                            items(snap.metrics.chunked(2)) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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

                        if (snap.chartPoints.size >= 2) {
                            item {
                                ScmSurfaceCard {
                                    Text(
                                        text = "${state.selectedType.label} Trend",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    ScmLineTrendChart(points = snap.chartPoints)
                                }
                            }
                        }

                        if (snap.rows.isNotEmpty()) {
                            item {
                                ScmDataTableCard(
                                    title = "${state.selectedType.label} Breakdown",
                                    columnHeaders = Triple("Item", "Detail", "Amount"),
                                    rows = snap.rows,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
