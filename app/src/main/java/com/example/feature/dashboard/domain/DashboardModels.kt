package com.example.feature.dashboard.domain

import com.example.core.common.AppResult
import com.example.core.designsystem.ScmTableRowData
import com.example.core.designsystem.StatusTone

data class DashboardMetric(
    val key: String,
    val label: String,
    val value: String,
    val subtitle: String = "Backend Live",
    val tone: StatusTone = StatusTone.PRIMARY,
)

data class DashboardAlert(
    val id: String,
    val title: String,
    val message: String,
    val severity: StatusTone = StatusTone.WARNING,
)

data class SubscriptionOverview(
    val planName: String,
    val status: String,
    val expiresAt: String? = null,
)

data class DashboardSummary(
    val metrics: List<DashboardMetric> = emptyList(),
    val chartPoints: List<Float> = emptyList(),
    val alerts: List<DashboardAlert> = emptyList(),
    val unreadNotifications: Int = 0,
    val subscription: SubscriptionOverview? = null,
    val lastUpdatedEpochMs: Long = System.currentTimeMillis(),
)

enum class AnalyticsReportType(val label: String) {
    OVERVIEW("Overview"),
    SALES("Sales"),
    PURCHASES("Purchases"),
    INVENTORY("Inventory"),
    PROFITABILITY("Profitability"),
    CASH_FLOW("Cash Flow"),
    CUSTOMERS("Customers"),
    BRANCHES("Branches"),
}

data class AnalyticsReportSnapshot(
    val type: AnalyticsReportType,
    val metrics: List<DashboardMetric> = emptyList(),
    val chartPoints: List<Float> = emptyList(),
    val rows: List<ScmTableRowData> = emptyList(),
)

interface DashboardRepository {
    suspend fun fetchDashboardSummary(branchId: String? = null): AppResult<DashboardSummary>
    suspend fun fetchAnalyticsReport(
        type: AnalyticsReportType,
        branchId: String? = null,
    ): AppResult<AnalyticsReportSnapshot>
}
