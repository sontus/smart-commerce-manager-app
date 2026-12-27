package com.example.feature.dashboard.data

import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.designsystem.ScmTableRowData
import com.example.core.designsystem.StatusTone
import com.example.core.network.ApiConfig
import com.example.core.network.LaravelJson
import com.example.core.network.SafeApiExecutor
import com.example.feature.dashboard.data.remote.DashboardApiService
import com.example.feature.dashboard.domain.AnalyticsReportSnapshot
import com.example.feature.dashboard.domain.AnalyticsReportType
import com.example.feature.dashboard.domain.DashboardAlert
import com.example.feature.dashboard.domain.DashboardMetric
import com.example.feature.dashboard.domain.DashboardRepository
import com.example.feature.dashboard.domain.DashboardSummary
import com.example.feature.dashboard.domain.SubscriptionOverview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DashboardRepositoryImpl @Inject constructor(
    private val dashboardApiService: DashboardApiService,
    private val safeApiExecutor: SafeApiExecutor,
    private val apiConfig: ApiConfig,
) : DashboardRepository {

    override suspend fun fetchDashboardSummary(branchId: String?): AppResult<DashboardSummary> {
        if (!apiConfig.isConfigured) {
            return AppResult.Error(ApiError.BackendNotConfigured())
        }
        val query = buildMap {
            branchId?.takeIf { it.isNotBlank() }?.let { put("branch_id", it) }
        }

        return coroutineScope {
            val overviewDeferred = async { safeApiExecutor.execute { dashboardApiService.getAnalyticsOverview(query) } }
            val alertsDeferred = async { safeApiExecutor.execute { dashboardApiService.getAnalyticsAlerts() } }
            val unreadDeferred = async { safeApiExecutor.execute { dashboardApiService.getUnreadNotificationCount() } }
            val subDeferred = async { safeApiExecutor.execute { dashboardApiService.getCurrentSubscription() } }

            val overviewRes = overviewDeferred.await()
            val alertsRes = alertsDeferred.await()
            val unreadRes = unreadDeferred.await()
            val subRes = subDeferred.await()

            // If authentication expired on any endpoint, propagate 401 immediately
            listOf(overviewRes, alertsRes, unreadRes, subRes).forEach { res ->
                if (res is AppResult.Error && res.error is ApiError.Unauthorized) {
                    return@coroutineScope res
                }
            }

            // If overview failed with network/server error and nothing succeeded, return error
            if (overviewRes is AppResult.Error &&
                overviewRes.error !is ApiError.Forbidden &&
                alertsRes is AppResult.Error &&
                unreadRes is AppResult.Error
            ) {
                return@coroutineScope overviewRes
            }

            val overviewData = (overviewRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataMap(it) }.orEmpty()
            val metrics = extractMetrics(overviewData)
            val chartPoints = extractChartSeries(overviewData)

            val alerts = (alertsRes as? AppResult.Success)?.data?.let { root ->
                LaravelJson.unwrapDataList(root).mapIndexed { index, item ->
                    val severityRaw = LaravelJson.stringOf(item, "severity", "level", "type").orEmpty().lowercase()
                    val tone = when {
                        severityRaw.contains("crit") || severityRaw.contains("high") || severityRaw.contains("error") -> StatusTone.DANGER
                        severityRaw.contains("warn") || severityRaw.contains("low") -> StatusTone.WARNING
                        else -> StatusTone.PRIMARY
                    }
                    DashboardAlert(
                        id = LaravelJson.stringOf(item, "id") ?: "alert_$index",
                        title = LaravelJson.stringOf(item, "title", "name", "category") ?: "Business Alert",
                        message = LaravelJson.stringOf(item, "message", "description", "summary") ?: "",
                        severity = tone,
                    )
                }
            }.orEmpty()

            val unreadCount = (unreadRes as? AppResult.Success)?.data?.let { root ->
                val data = LaravelJson.unwrapDataMap(root)
                LaravelJson.intOf(data, "unread_count", "count", "total") ?: 0
            } ?: 0

            val subscription = (subRes as? AppResult.Success)?.data?.let { root ->
                val data = LaravelJson.unwrapDataMap(root)
                val subMap = LaravelJson.asMap(data["subscription"]) ?: data
                val planMap = LaravelJson.asMap(subMap["plan"]) ?: LaravelJson.asMap(data["plan"])
                val planName = LaravelJson.stringOf(planMap, "name", "title")
                    ?: LaravelJson.stringOf(subMap, "plan_name", "name")
                val status = LaravelJson.stringOf(subMap, "status") ?: "active"
                if (planName != null) {
                    SubscriptionOverview(
                        planName = planName,
                        status = status,
                        expiresAt = LaravelJson.stringOf(subMap, "ends_at", "expires_at", "current_period_end"),
                    )
                } else {
                    null
                }
            }

            AppResult.Success(
                DashboardSummary(
                    metrics = metrics,
                    chartPoints = chartPoints,
                    alerts = alerts,
                    unreadNotifications = unreadCount,
                    subscription = subscription,
                ),
            )
        }
    }

    override suspend fun fetchAnalyticsReport(
        type: AnalyticsReportType,
        branchId: String?,
    ): AppResult<AnalyticsReportSnapshot> {
        if (!apiConfig.isConfigured) {
            return AppResult.Error(ApiError.BackendNotConfigured())
        }
        val query = buildMap {
            branchId?.takeIf { it.isNotBlank() }?.let { put("branch_id", it) }
        }
        val response = safeApiExecutor.execute {
            when (type) {
                AnalyticsReportType.OVERVIEW -> dashboardApiService.getAnalyticsOverview(query)
                AnalyticsReportType.SALES -> dashboardApiService.getSalesAnalytics(query)
                AnalyticsReportType.PURCHASES -> dashboardApiService.getPurchasesAnalytics(query)
                AnalyticsReportType.INVENTORY -> dashboardApiService.getInventoryAnalytics(query)
                AnalyticsReportType.PROFITABILITY -> dashboardApiService.getProfitabilityAnalytics(query)
                AnalyticsReportType.CASH_FLOW -> dashboardApiService.getCashFlowAnalytics(query)
                AnalyticsReportType.CUSTOMERS -> dashboardApiService.getCustomersAnalytics(query)
                AnalyticsReportType.BRANCHES -> dashboardApiService.getBranchesAnalytics(query)
            }
        }
        return when (response) {
            is AppResult.Error -> response
            is AppResult.Success -> {
                val data = LaravelJson.unwrapDataMap(response.data)
                val metrics = extractMetrics(data)
                val chartPoints = extractChartSeries(data)
                val rows = extractTableRows(response.data)
                AppResult.Success(
                    AnalyticsReportSnapshot(
                        type = type,
                        metrics = metrics,
                        chartPoints = chartPoints,
                        rows = rows,
                    ),
                )
            }
        }
    }

    private fun extractMetrics(data: Map<String, Any?>): List<DashboardMetric> {
        val kpiContainer = LaravelJson.asMap(data["summary"])
            ?: LaravelJson.asMap(data["kpis"])
            ?: LaravelJson.asMap(data["totals"])
            ?: data

        val result = mutableListOf<DashboardMetric>()
        kpiContainer.forEach { (key, value) ->
            if (result.size >= 6) return@forEach
            if (key.endsWith("_id") || key == "id" || key == "currency" || key == "period") return@forEach
            val formatted = when (value) {
                is Number -> LaravelJson.formatWholeOrDecimal(value)
                is String -> value.trim().takeIf { it.isNotEmpty() && it.length <= 28 }
                else -> null
            } ?: return@forEach

            val tone = when {
                key.contains("due") || key.contains("loss") || key.contains("low") || key.contains("expense") -> StatusTone.WARNING
                key.contains("profit") || key.contains("revenue") || key.contains("sales") || key.contains("cash") -> StatusTone.SUCCESS
                else -> StatusTone.PRIMARY
            }
            result += DashboardMetric(
                key = key,
                label = humanizeKey(key),
                value = formatted,
                tone = tone,
            )
        }
        return result
    }

    private fun extractChartSeries(data: Map<String, Any?>): List<Float> {
        val candidateLists = listOf("trend", "series", "chart", "daily", "monthly", "timeline", "data")
        for (key in candidateLists) {
            val list = LaravelJson.asList(data[key]) ?: continue
            val floats = list.mapNotNull { item ->
                when (item) {
                    is Number -> item.toFloat()
                    is Map<*, *> -> {
                        val map = LaravelJson.asMap(item)
                        LaravelJson.doubleOf(map, "value", "total", "amount", "sales", "revenue", "net", "count")?.toFloat()
                    }
                    else -> null
                }
            }
            if (floats.size >= 2) return floats
        }
        return emptyList()
    }

    private fun extractTableRows(root: Map<String, Any?>): List<ScmTableRowData> {
        val list = LaravelJson.unwrapDataList(root)
        return list.take(15).mapIndexed { index, item ->
            val primary = LaravelJson.stringOf(
                item,
                "name", "title", "branch_name", "customer_name", "supplier_name", "product_name", "date", "period", "label",
            ) ?: "Row #${index + 1}"
            val secondary = LaravelJson.stringOf(
                item,
                "code", "sku", "status", "orders_count", "count", "quantity", "category", "date",
            ) ?: "—"
            val value = LaravelJson.stringOf(
                item,
                "total", "amount", "revenue", "sales", "net_profit", "balance", "valuation", "value", "due",
            ) ?: "—"
            ScmTableRowData(
                primaryCell = primary,
                secondaryCell = secondary,
                valueCell = value,
                tone = StatusTone.PRIMARY,
            )
        }
    }

    private fun humanizeKey(raw: String): String =
        raw.split("_")
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { ch -> ch.uppercaseChar() }
            }
}
