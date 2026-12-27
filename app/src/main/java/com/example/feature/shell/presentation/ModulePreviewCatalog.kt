package com.example.feature.shell.presentation

import com.example.core.designsystem.ScmTableRowData
import com.example.core.designsystem.StatusTone
import com.example.feature.shell.domain.ModuleId

/**
 * Strictly isolated Design Preview sample data for UI layout inspection.
 * NEVER consumed by production Laravel 13 API repositories or live sessions.
 */
data class PreviewKpiItem(
    val title: String,
    val value: String,
    val subtitle: String,
    val tone: StatusTone,
)

data class PreviewModuleSpec(
    val kpis: Pair<PreviewKpiItem, PreviewKpiItem>,
    val tableTitle: String,
    val tableHeaders: Triple<String, String, String>,
    val tableRows: List<ScmTableRowData>,
    val chartValues: List<Float>? = null,
)

object DesignPreviewCatalog {

    val homeTrendSeries: List<Float> = listOf(42f, 58f, 51f, 69f, 76f, 88f, 94f)

    val homeActivityPreview: List<Triple<String, String, String>> = listOf(
        Triple("INV-2026-1042", "Gulshan Flagship · Cash & Card", "BDT 18,450"),
        Triple("PO-2026-0318", "Freshline Wholesale · Received", "BDT 64,200"),
        Triple("TRF-2026-0091", "DHK-01 -> DHK-02 · 24 SKUs", "In Transit"),
    )

    fun specFor(module: ModuleId): PreviewModuleSpec = when (module) {
        ModuleId.AUTHENTICATION -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Active Devices", "3", "Sanctum Tokens", StatusTone.PRIMARY) to
                PreviewKpiItem("Keystore Vault", "AES-256", "Hardware Backed", StatusTone.SUCCESS),
            tableTitle = "Recent Session Activity (Sample)",
            tableHeaders = Triple("Device", "Policy", "Status"),
            tableRows = listOf(
                ScmTableRowData("Android Pixel", "TLS 1.3", "Active", StatusTone.SUCCESS),
                ScmTableRowData("POS Counter 01", "Bearer Token", "Active", StatusTone.SUCCESS),
                ScmTableRowData("Web Console", "2FA Verified", "Revoked", StatusTone.NEUTRAL),
            ),
        )
        ModuleId.BUSINESS_MANAGEMENT -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Businesses", "2", "Multi-Tenant", StatusTone.PRIMARY) to
                PreviewKpiItem("Active Plan", "Pro", "Tenant Scoped", StatusTone.SUCCESS),
            tableTitle = "Tenant Directory (Sample)",
            tableHeaders = Triple("Business", "Type", "Currency"),
            tableRows = listOf(
                ScmTableRowData("Dhaka Smart Mart", "Retail", "BDT", StatusTone.PRIMARY),
                ScmTableRowData("Chattogram Trading", "Wholesale", "BDT", StatusTone.NEUTRAL),
            ),
        )
        ModuleId.BRANCH_MANAGEMENT -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Branches", "4", "Across 2 Cities", StatusTone.PRIMARY) to
                PreviewKpiItem("Default Outlet", "DHK-01", "Gulshan", StatusTone.SUCCESS),
            tableTitle = "Branch Roster (Sample)",
            tableHeaders = Triple("Branch", "Code", "Status"),
            tableRows = listOf(
                ScmTableRowData("Gulshan Flagship", "DHK-01", "Active", StatusTone.SUCCESS),
                ScmTableRowData("Dhanmondi Outlet", "DHK-02", "Active", StatusTone.SUCCESS),
                ScmTableRowData("Agrabad Depot", "CTG-01", "Warehouse", StatusTone.PRIMARY),
            ),
        )
        ModuleId.DASHBOARD -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Daily Sales", "BDT 142K", "+12.4% vs avg", StatusTone.SUCCESS) to
                PreviewKpiItem("Low Stock", "9 SKUs", "Needs reorder", StatusTone.WARNING),
            tableTitle = "Branch Performance (Sample)",
            tableHeaders = Triple("Branch", "Orders", "Revenue"),
            tableRows = listOf(
                ScmTableRowData("Gulshan Flagship", "118", "BDT 84,500", StatusTone.SUCCESS),
                ScmTableRowData("Dhanmondi Outlet", "76", "BDT 57,900", StatusTone.PRIMARY),
            ),
            chartValues = homeTrendSeries,
        )
        ModuleId.PRODUCTS, ModuleId.CATEGORIES_BRANDS -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Active SKUs", "1,284", "34 Categories", StatusTone.PRIMARY) to
                PreviewKpiItem("Published", "98%", "Barcode Ready", StatusTone.SUCCESS),
            tableTitle = "Catalog Items (Sample)",
            tableHeaders = Triple("Product", "SKU", "Price"),
            tableRows = listOf(
                ScmTableRowData("Premium Basmati 5kg", "GRC-102", "BDT 980", StatusTone.PRIMARY),
                ScmTableRowData("Arabica Coffee 250g", "BEV-209", "BDT 650", StatusTone.PRIMARY),
                ScmTableRowData("Olive Oil Extra 1L", "OIL-401", "BDT 1,450", StatusTone.NEUTRAL),
            ),
        )
        ModuleId.INVENTORY, ModuleId.STOCK_TRANSFER, ModuleId.STOCK_ADJUSTMENT -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Tracked Lots", "4,920", "Server Authoritative", StatusTone.PRIMARY) to
                PreviewKpiItem("Low Stock Alerts", "14", "Threshold Reached", StatusTone.WARNING),
            tableTitle = "Stock Movements (Sample)",
            tableHeaders = Triple("Item", "Branch", "Qty"),
            tableRows = listOf(
                ScmTableRowData("Basmati 5kg", "DHK-01", "145 pcs", StatusTone.SUCCESS),
                ScmTableRowData("Arabica 250g", "DHK-02", "8 pcs", StatusTone.WARNING),
                ScmTableRowData("Olive Oil 1L", "CTG-01", "0 pcs", StatusTone.DANGER),
            ),
        )
        ModuleId.POS, ModuleId.SALES, ModuleId.INVOICES, ModuleId.SALES_RETURNS -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Online POS", "Live Only", "Idempotency-Key", StatusTone.PRIMARY) to
                PreviewKpiItem("Invoices Today", "194", "Server Confirmed", StatusTone.SUCCESS),
            tableTitle = "Recent Sales & Invoices (Sample)",
            tableHeaders = Triple("Invoice", "Payment", "Total"),
            tableRows = listOf(
                ScmTableRowData("INV-2026-1042", "Card", "BDT 18,450", StatusTone.SUCCESS),
                ScmTableRowData("INV-2026-1041", "Cash", "BDT 3,290", StatusTone.SUCCESS),
                ScmTableRowData("RTN-2026-0088", "Credit Note", "-BDT 980", StatusTone.WARNING),
            ),
        )
        ModuleId.PURCHASES, ModuleId.PURCHASE_RETURNS -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Open POs", "7", "Awaiting GRN", StatusTone.PRIMARY) to
                PreviewKpiItem("Payables Due", "BDT 310K", "Next 7 Days", StatusTone.WARNING),
            tableTitle = "Purchase Orders (Sample)",
            tableHeaders = Triple("Order", "Supplier", "Amount"),
            tableRows = listOf(
                ScmTableRowData("PO-2026-0318", "Freshline Ltd", "BDT 64,200", StatusTone.SUCCESS),
                ScmTableRowData("PO-2026-0319", "Bengal Mills", "BDT 128,000", StatusTone.WARNING),
            ),
        )
        ModuleId.CUSTOMERS, ModuleId.SUPPLIERS -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Active Accounts", "846", "Verified Contacts", StatusTone.PRIMARY) to
                PreviewKpiItem("Credit Healthy", "94%", "Within Limit", StatusTone.SUCCESS),
            tableTitle = "Party Directory (Sample)",
            tableHeaders = Triple("Name", "Segment", "Balance"),
            tableRows = listOf(
                ScmTableRowData("Rahim Enterprise", "Wholesale", "BDT 42,500", StatusTone.PRIMARY),
                ScmTableRowData("City Mart Dhaka", "Key Account", "BDT 0", StatusTone.SUCCESS),
            ),
        )
        ModuleId.ACCOUNTING, ModuleId.CASH_BANK, ModuleId.EXPENSES_INCOME -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Ledger Policy", "Immutable", "Reversal Workflow", StatusTone.PRIMARY) to
                PreviewKpiItem("Cash & Bank", "5 Accts", "Backend Source", StatusTone.SUCCESS),
            tableTitle = "Journal & Cash Summary (Sample)",
            tableHeaders = Triple("Entry", "Account", "Amount"),
            tableRows = listOf(
                ScmTableRowData("JRN-8821", "Main Cash Drawer", "+BDT 48,200", StatusTone.SUCCESS),
                ScmTableRowData("EXP-1104", "Store Utilities", "-BDT 12,400", StatusTone.DANGER),
            ),
            chartValues = listOf(35f, 48f, 62f, 54f, 71f, 80f),
        )
        ModuleId.HR_EMPLOYEES, ModuleId.ATTENDANCE, ModuleId.LEAVE_MANAGEMENT, ModuleId.PAYROLL -> PreviewModuleSpec(
            kpis = PreviewKpiItem("Team Members", "38", "3 Branches", StatusTone.PRIMARY) to
                PreviewKpiItem("Present Today", "92%", "2 On Leave", StatusTone.SUCCESS),
            tableTitle = "HR & Payroll Snapshot (Sample)",
            tableHeaders = Triple("Employee", "Role", "Status"),
            tableRows = listOf(
                ScmTableRowData("Nadia Rahman", "Store Manager", "Checked In", StatusTone.SUCCESS),
                ScmTableRowData("Tanvir Ahmed", "POS Cashier", "Checked In", StatusTone.SUCCESS),
                ScmTableRowData("Farhana Islam", "Inventory Lead", "Leave Req", StatusTone.WARNING),
            ),
        )
        ModuleId.REPORTS_ANALYTICS, ModuleId.NOTIFICATIONS, ModuleId.SUBSCRIPTION_BILLING,
        ModuleId.BUSINESS_SETTINGS, ModuleId.USER_PROFILE -> PreviewModuleSpec(
            kpis = PreviewKpiItem("RBAC Scope", "Enforced", "Backend Checked", StatusTone.PRIMARY) to
                PreviewKpiItem("Plan Status", "Active", "Zero Overrides", StatusTone.SUCCESS),
            tableTitle = "Administration Summary (Sample)",
            tableHeaders = Triple("Item", "Scope", "Status"),
            tableRows = listOf(
                ScmTableRowData("Monthly Tax Export", "Business Wide", "Ready", StatusTone.SUCCESS),
                ScmTableRowData("Push Alert Channel", "FCM Token", "Configured", StatusTone.PRIMARY),
                ScmTableRowData("Subscription Quota", "2 / 5 Branches", "Healthy", StatusTone.SUCCESS),
            ),
            chartValues = listOf(45f, 60f, 52f, 74f, 81f, 92f),
        )
    }
}
