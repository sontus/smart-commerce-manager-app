package com.example.feature.operations.data

import com.example.core.common.ApiError
import com.example.core.common.AppResult
import com.example.core.designsystem.StatusTone
import com.example.core.network.ApiConfig
import com.example.core.network.LaravelJson
import com.example.core.network.PageRequest
import com.example.core.network.SafeApiExecutor
import com.example.feature.catalog.data.remote.CatalogApiService
import com.example.feature.dashboard.domain.DashboardMetric
import com.example.feature.operations.data.remote.OperationsApiService
import com.example.feature.pos.data.remote.PosApiService
import com.example.feature.shell.domain.ModuleId
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class OperationalRecord(
    val id: String,
    val title: String,
    val subtitle: String,
    val trailingValue: String = "",
    val statusLabel: String = "",
    val statusTone: StatusTone = StatusTone.NEUTRAL,
    val primaryActionLabel: String? = null,
    val secondaryActionLabel: String? = null,
)

enum class QuickCreateKind {
    CATEGORY,
    CUSTOMER,
    SUPPLIER,
    EXPENSE_ENTRY,
    LEAVE_APPLICATION,
}

data class ModuleOperationSnapshot(
    val module: ModuleId,
    val metrics: List<DashboardMetric> = emptyList(),
    val records: List<OperationalRecord> = emptyList(),
    val quickCreateKind: QuickCreateKind? = null,
    val supportsAttendancePunch: Boolean = false,
    val supportsMarkAllRead: Boolean = false,
)

@Singleton
class OperationsRepository @Inject constructor(
    private val catalogApi: CatalogApiService,
    private val posApi: PosApiService,
    private val opsApi: OperationsApiService,
    private val safeApiExecutor: SafeApiExecutor,
    private val apiConfig: ApiConfig,
) {

    suspend fun loadModuleData(module: ModuleId, search: String? = null): AppResult<ModuleOperationSnapshot> {
        if (!apiConfig.isConfigured) return AppResult.Error(ApiError.BackendNotConfigured())
        val query = PageRequest(page = 1, perPage = 25, search = search).toQueryMap()

        return when (module) {
            ModuleId.PRODUCTS -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { catalogApi.getProducts(query) },
                mapper = ::mapGenericRecord,
            )
            ModuleId.CATEGORIES_BRANDS -> {
                val cats = safeApiExecutor.execute { catalogApi.getCategories(query) }
                val brands = safeApiExecutor.execute { catalogApi.getBrands(query) }
                if (cats is AppResult.Error && brands is AppResult.Error) return cats
                val catList = (cats as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataList(it) }.orEmpty()
                val brandList = (brands as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataList(it) }.orEmpty()
                val records = catList.mapIndexed { i, m -> mapGenericRecord(m, i, prefix = "Category") } +
                    brandList.mapIndexed { i, m -> mapGenericRecord(m, i + 1000, prefix = "Brand") }
                AppResult.Success(
                    ModuleOperationSnapshot(
                        module = module,
                        metrics = listOf(
                            DashboardMetric("cats", "Categories", "${catList.size}", "Active"),
                            DashboardMetric("brands", "Brands", "${brandList.size}", "Active", StatusTone.SUCCESS),
                        ),
                        records = records,
                        quickCreateKind = QuickCreateKind.CATEGORY,
                    ),
                )
            }
            ModuleId.INVENTORY -> {
                val stocksRes = safeApiExecutor.execute { catalogApi.getInventoryStocks(query) }
                val lowRes = safeApiExecutor.execute { catalogApi.getLowStock(query) }
                val valRes = safeApiExecutor.execute { catalogApi.getInventoryValuation(query) }
                if (stocksRes is AppResult.Error) return stocksRes
                val stocks = LaravelJson.unwrapDataList((stocksRes as AppResult.Success).data)
                val lowCount = (lowRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataList(it).size } ?: 0
                val valMap = (valRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataMap(it) }.orEmpty()
                val valuation = LaravelJson.stringOf(valMap, "total_valuation", "total_value", "valuation") ?: "—"
                AppResult.Success(
                    ModuleOperationSnapshot(
                        module = module,
                        metrics = listOf(
                            DashboardMetric("stock_rows", "Tracked Items", "${stocks.size}", "Server Stock"),
                            DashboardMetric("low_stock", "Low Stock", "$lowCount", "Valuation: $valuation", StatusTone.WARNING),
                        ),
                        records = stocks.mapIndexed { i, m -> mapGenericRecord(m, i) },
                    ),
                )
            }
            ModuleId.STOCK_TRANSFER -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { catalogApi.getStockTransfers(query) },
                mapper = { m, i ->
                    mapGenericRecord(m, i, primaryAction = "Post", secondaryAction = "Cancel")
                },
            )
            ModuleId.STOCK_ADJUSTMENT -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { catalogApi.getStockAdjustments(query) },
                mapper = { m, i ->
                    mapGenericRecord(m, i, primaryAction = "Post", secondaryAction = "Cancel")
                },
            )
            ModuleId.POS, ModuleId.SALES, ModuleId.INVOICES -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { posApi.getSales(query) },
                mapper = { m, i ->
                    val status = LaravelJson.stringOf(m, "status").orEmpty().lowercase()
                    mapGenericRecord(
                        m,
                        i,
                        primaryAction = if (status == "draft" || status == "pending") "Confirm" else null,
                        secondaryAction = if (status != "cancelled" && status != "canceled") "Cancel" else null,
                    )
                },
            )
            ModuleId.SALES_RETURNS -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { posApi.getSaleReturns(query) },
                mapper = ::mapGenericRecord,
            )
            ModuleId.PURCHASES -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { opsApi.getPurchases(query) },
                mapper = { m, i ->
                    val status = LaravelJson.stringOf(m, "status").orEmpty().lowercase()
                    mapGenericRecord(
                        m,
                        i,
                        primaryAction = if (status == "draft") "Place Order" else null,
                        secondaryAction = if (status != "cancelled" && status != "canceled") "Cancel" else null,
                    )
                },
            )
            ModuleId.PURCHASE_RETURNS -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { opsApi.getPurchaseReturns(query) },
                mapper = ::mapGenericRecord,
            )
            ModuleId.CUSTOMERS -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { opsApi.getCustomers(query) },
                quickCreate = QuickCreateKind.CUSTOMER,
                mapper = ::mapGenericRecord,
            )
            ModuleId.SUPPLIERS -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { opsApi.getSuppliers(query) },
                quickCreate = QuickCreateKind.SUPPLIER,
                mapper = ::mapGenericRecord,
            )
            ModuleId.ACCOUNTING -> {
                val dashRes = safeApiExecutor.execute { opsApi.getAccountingDashboard() }
                val journalsRes = safeApiExecutor.execute { opsApi.getJournals(query) }
                if (dashRes is AppResult.Error && journalsRes is AppResult.Error) return journalsRes
                val journals = (journalsRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataList(it) }.orEmpty()
                val dashMap = (dashRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataMap(it) }.orEmpty()
                val metrics = extractTopMetrics(dashMap, fallbackLabel = "Journal Entries", fallbackValue = "${journals.size}")
                AppResult.Success(
                    ModuleOperationSnapshot(
                        module = module,
                        metrics = metrics,
                        records = journals.mapIndexed { i, m ->
                            val status = LaravelJson.stringOf(m, "status").orEmpty().lowercase()
                            // Financial immutability rule: posted journals are reversed, never edited directly
                            mapGenericRecord(
                                m,
                                i,
                                primaryAction = if (status == "posted") "Reverse" else null,
                            )
                        },
                    ),
                )
            }
            ModuleId.CASH_BANK -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { opsApi.getCashBankAccounts(query) },
                mapper = ::mapGenericRecord,
            )
            ModuleId.EXPENSES_INCOME -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { opsApi.getAccountingTransactions(query) },
                quickCreate = QuickCreateKind.EXPENSE_ENTRY,
                mapper = ::mapGenericRecord,
            )
            ModuleId.HR_EMPLOYEES -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { opsApi.getEmployees(query) },
                mapper = ::mapGenericRecord,
            )
            ModuleId.ATTENDANCE -> {
                val todayRes = safeApiExecutor.execute { opsApi.getMyAttendanceToday() }
                val historyRes = safeApiExecutor.execute { opsApi.getMyAttendanceHistory(query) }
                if (todayRes is AppResult.Error && historyRes is AppResult.Error) return historyRes
                val todayMap = (todayRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataMap(it) }.orEmpty()
                val statusStr = LaravelJson.stringOf(todayMap, "status", "state") ?: "Not Checked In"
                val checkInStr = LaravelJson.stringOf(todayMap, "check_in", "check_in_at", "clock_in") ?: "—"
                val history = (historyRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataList(it) }.orEmpty()
                AppResult.Success(
                    ModuleOperationSnapshot(
                        module = module,
                        metrics = listOf(
                            DashboardMetric("att_today", "Today Status", statusStr, "Backend Verified", StatusTone.PRIMARY),
                            DashboardMetric("att_in", "Check-In", checkInStr, "${history.size} Logs", StatusTone.SUCCESS),
                        ),
                        records = history.mapIndexed { i, m -> mapGenericRecord(m, i) },
                        supportsAttendancePunch = true,
                    ),
                )
            }
            ModuleId.LEAVE_MANAGEMENT -> {
                val balRes = safeApiExecutor.execute { opsApi.getLeaveBalances() }
                val appRes = safeApiExecutor.execute { opsApi.getLeaveApplications(query) }
                if (balRes is AppResult.Error && appRes is AppResult.Error) return appRes
                val apps = (appRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataList(it) }.orEmpty()
                val balances = (balRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataList(it) }.orEmpty()
                AppResult.Success(
                    ModuleOperationSnapshot(
                        module = module,
                        metrics = listOf(
                            DashboardMetric("leave_bal", "Leave Policies", "${balances.size}", "Active"),
                            DashboardMetric("leave_apps", "Applications", "${apps.size}", "History", StatusTone.PRIMARY),
                        ),
                        records = apps.mapIndexed { i, m ->
                            val st = LaravelJson.stringOf(m, "status").orEmpty().lowercase()
                            mapGenericRecord(m, i, secondaryAction = if (st == "pending" || st == "draft") "Cancel" else null)
                        },
                        quickCreateKind = QuickCreateKind.LEAVE_APPLICATION,
                    ),
                )
            }
            ModuleId.PAYROLL -> {
                val sumRes = safeApiExecutor.execute { opsApi.getPayrollSummary() }
                val slipsRes = safeApiExecutor.execute { opsApi.getPayrollPayslips(query) }
                if (sumRes is AppResult.Error && slipsRes is AppResult.Error) return slipsRes
                val sumMap = (sumRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataMap(it) }.orEmpty()
                val slips = (slipsRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataList(it) }.orEmpty()
                AppResult.Success(
                    ModuleOperationSnapshot(
                        module = module,
                        metrics = extractTopMetrics(sumMap, fallbackLabel = "Payslips", fallbackValue = "${slips.size}"),
                        records = slips.mapIndexed { i, m -> mapGenericRecord(m, i) },
                    ),
                )
            }
            ModuleId.NOTIFICATIONS -> mapListResult(
                module = module,
                result = safeApiExecutor.execute { opsApi.getMobileNotifications(query) },
                supportsMarkAllRead = true,
                mapper = { m, i ->
                    val isRead = LaravelJson.stringOf(m, "read_at") != null || LaravelJson.boolOf(m, "is_read") == true
                    mapGenericRecord(
                        m,
                        i,
                        primaryAction = if (!isRead) "Mark Read" else null,
                    )
                },
            )
            ModuleId.SUBSCRIPTION_BILLING -> {
                val curRes = safeApiExecutor.execute { opsApi.getSubscriptionCurrent() }
                val invRes = safeApiExecutor.execute { opsApi.getSubscriptionInvoices(query) }
                if (curRes is AppResult.Error && invRes is AppResult.Error) return curRes
                val curMap = (curRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataMap(it) }.orEmpty()
                val invs = (invRes as? AppResult.Success)?.data?.let { LaravelJson.unwrapDataList(it) }.orEmpty()
                val subMap = LaravelJson.asMap(curMap["subscription"]) ?: curMap
                val planName = LaravelJson.stringOf(LaravelJson.asMap(subMap["plan"]), "name")
                    ?: LaravelJson.stringOf(subMap, "plan_name", "name")
                    ?: "Active Plan"
                val status = LaravelJson.stringOf(subMap, "status") ?: "active"
                AppResult.Success(
                    ModuleOperationSnapshot(
                        module = module,
                        metrics = listOf(
                            DashboardMetric("sub_plan", "Current Plan", planName, status.uppercase(), StatusTone.PRIMARY),
                            DashboardMetric("sub_inv", "Billing Invoices", "${invs.size}", "Server Verified", StatusTone.SUCCESS),
                        ),
                        records = invs.mapIndexed { i, m -> mapGenericRecord(m, i) },
                    ),
                )
            }
            else -> AppResult.Success(ModuleOperationSnapshot(module = module))
        }
    }

    suspend fun performRecordAction(
        module: ModuleId,
        recordId: String,
        actionLabel: String,
    ): AppResult<String> {
        val action = actionLabel.lowercase()
        val result: AppResult<Map<String, Any?>> = when (module) {
            ModuleId.STOCK_TRANSFER -> if (action == "post") {
                safeApiExecutor.execute(isCriticalMutation = true) { catalogApi.postStockTransfer(recordId) }
            } else {
                safeApiExecutor.execute { catalogApi.cancelStockTransfer(recordId) }
            }
            ModuleId.STOCK_ADJUSTMENT -> if (action == "post") {
                safeApiExecutor.execute(isCriticalMutation = true) { catalogApi.postStockAdjustment(recordId) }
            } else {
                safeApiExecutor.execute { catalogApi.cancelStockAdjustment(recordId) }
            }
            ModuleId.SALES, ModuleId.INVOICES -> if (action == "confirm") {
                safeApiExecutor.execute(isCriticalMutation = true) { posApi.confirmSale(recordId) }
            } else {
                safeApiExecutor.execute { posApi.cancelSale(recordId) }
            }
            ModuleId.PURCHASES -> if (action.contains("order")) {
                safeApiExecutor.execute { opsApi.placePurchaseOrder(recordId) }
            } else {
                safeApiExecutor.execute { opsApi.cancelPurchase(recordId) }
            }
            ModuleId.ACCOUNTING -> safeApiExecutor.execute(isCriticalMutation = true) { opsApi.reverseJournal(recordId) }
            ModuleId.LEAVE_MANAGEMENT -> safeApiExecutor.execute { opsApi.cancelLeaveApplication(recordId) }
            ModuleId.NOTIFICATIONS -> safeApiExecutor.execute { opsApi.markNotificationRead(recordId) }
            else -> return AppResult.Error(ApiError.Validation("Action not supported on this module."))
        }
        return when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success("$actionLabel succeeded.")
        }
    }

    suspend fun punchAttendance(isCheckIn: Boolean, note: String = ""): AppResult<String> {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val payload = mapOf(
            "source" to "mobile_android",
            "client_timestamp" to today,
            "notes" to note.ifBlank { "Mobile app punch" },
        )
        val res = safeApiExecutor.execute {
            if (isCheckIn) opsApi.checkIn(payload) else opsApi.checkOut(payload)
        }
        return when (res) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success(if (isCheckIn) "Checked in successfully." else "Checked out successfully.")
        }
    }

    suspend fun markAllNotificationsRead(): AppResult<String> =
        when (val res = safeApiExecutor.execute { opsApi.markAllNotificationsRead() }) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success("All notifications marked as read.")
        }

    suspend fun submitQuickCreate(
        kind: QuickCreateKind,
        primaryField: String,
        secondaryField: String,
        tertiaryField: String,
    ): AppResult<String> {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val res = when (kind) {
            QuickCreateKind.CATEGORY -> safeApiExecutor.execute {
                catalogApi.createCategory(
                    mapOf("name" to primaryField.trim(), "description" to secondaryField.trim(), "is_active" to true),
                )
            }
            QuickCreateKind.CUSTOMER -> safeApiExecutor.execute {
                opsApi.createCustomer(
                    buildMap {
                        put("name", primaryField.trim())
                        if (secondaryField.isNotBlank()) put("phone", secondaryField.trim())
                        if (tertiaryField.isNotBlank()) put("email", tertiaryField.trim())
                        put("status", "active")
                    },
                )
            }
            QuickCreateKind.SUPPLIER -> safeApiExecutor.execute {
                opsApi.createSupplier(
                    buildMap {
                        put("name", primaryField.trim())
                        if (secondaryField.isNotBlank()) put("phone", secondaryField.trim())
                        if (tertiaryField.isNotBlank()) put("email", tertiaryField.trim())
                        put("status", "active")
                    },
                )
            }
            QuickCreateKind.EXPENSE_ENTRY -> safeApiExecutor.execute(isCriticalMutation = true) {
                opsApi.createAccountingEntry(
                    mapOf(
                        "entry_kind" to (secondaryField.trim().lowercase().ifBlank { "expense" }),
                        "amount" to primaryField.trim(),
                        "date" to today,
                        "description" to tertiaryField.trim().ifBlank { "Mobile entry" },
                    ),
                )
            }
            QuickCreateKind.LEAVE_APPLICATION -> safeApiExecutor.execute {
                opsApi.createLeaveApplication(
                    mapOf(
                        "start_date" to (primaryField.trim().ifBlank { today }),
                        "end_date" to (secondaryField.trim().ifBlank { today }),
                        "reason" to tertiaryField.trim().ifBlank { "Personal leave" },
                    ),
                )
            }
        }
        return when (res) {
            is AppResult.Error -> res
            is AppResult.Success -> AppResult.Success("Record created successfully.")
        }
    }

    private fun mapListResult(
        module: ModuleId,
        result: AppResult<Map<String, Any?>>,
        quickCreate: QuickCreateKind? = null,
        supportsMarkAllRead: Boolean = false,
        mapper: (Map<String, Any?>, Int) -> OperationalRecord,
    ): AppResult<ModuleOperationSnapshot> = when (result) {
        is AppResult.Error -> result
        is AppResult.Success -> {
            val list = LaravelJson.unwrapDataList(result.data)
            AppResult.Success(
                ModuleOperationSnapshot(
                    module = module,
                    metrics = listOf(
                        DashboardMetric("total_rows", "Loaded Records", "${list.size}", "Live Laravel API"),
                    ),
                    records = list.mapIndexed { index, item -> mapper(item, index) },
                    quickCreateKind = quickCreate,
                    supportsMarkAllRead = supportsMarkAllRead,
                ),
            )
        }
    }

    private fun mapGenericRecord(
        map: Map<String, Any?>,
        index: Int,
        prefix: String? = null,
        primaryAction: String? = null,
        secondaryAction: String? = null,
    ): OperationalRecord {
        val id = LaravelJson.stringOf(map, "id", "uuid") ?: "rec_$index"
        val rawTitle = LaravelJson.stringOf(
            map,
            "name", "title", "invoice_number", "reference", "reference_no",
            "purchase_number", "sale_number", "transfer_number", "adjustment_number",
            "entry_number", "employee_name", "full_name", "subject", "code", "date",
        ) ?: "Record #$id"
        val title = if (prefix != null) "$prefix · $rawTitle" else rawTitle

        val subtitle = listOfNotNull(
            LaravelJson.stringOf(map, "sku", "code", "phone", "email", "message", "description", "reason", "account_type"),
            LaravelJson.stringOf(map, "date", "created_at", "sale_date", "purchase_date", "start_date")?.take(10),
        ).joinToString(" · ").ifBlank { "ID: $id" }

        val value = LaravelJson.stringOf(
            map,
            "grand_total", "total_amount", "total", "amount", "net_salary", "net_pay",
            "balance", "current_balance", "selling_price", "quantity", "available_stock", "days",
        ).orEmpty()

        val status = LaravelJson.stringOf(map, "status", "payment_status", "state").orEmpty()
        val tone = when (status.lowercase()) {
            "active", "paid", "completed", "posted", "approved", "confirmed", "present" -> StatusTone.SUCCESS
            "pending", "draft", "partial", "in_transit", "late" -> StatusTone.WARNING
            "cancelled", "canceled", "rejected", "failed", "overdue", "reversed" -> StatusTone.DANGER
            else -> StatusTone.NEUTRAL
        }

        return OperationalRecord(
            id = id,
            title = title,
            subtitle = subtitle,
            trailingValue = value,
            statusLabel = status,
            statusTone = tone,
            primaryActionLabel = primaryAction,
            secondaryActionLabel = secondaryAction,
        )
    }

    private fun extractTopMetrics(
        map: Map<String, Any?>,
        fallbackLabel: String,
        fallbackValue: String,
    ): List<DashboardMetric> {
        val summary = LaravelJson.asMap(map["summary"]) ?: map
        val list = mutableListOf<DashboardMetric>()
        summary.forEach { (k, v) ->
            if (list.size >= 2) return@forEach
            if (k == "id" || k.endsWith("_id")) return@forEach
            val str = when (v) {
                is Number -> LaravelJson.formatWholeOrDecimal(v)
                is String -> v.trim().takeIf { it.isNotEmpty() && it.length <= 24 }
                else -> null
            } ?: return@forEach
            list += DashboardMetric(k, k.replace("_", " ").replaceFirstChar { it.uppercaseChar() }, str)
        }
        if (list.isEmpty()) {
            list += DashboardMetric("count", fallbackLabel, fallbackValue, "Live API")
        }
        return list
    }
}
