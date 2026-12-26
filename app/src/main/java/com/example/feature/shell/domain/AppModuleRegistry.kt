package com.example.feature.shell.domain

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AssignmentReturn
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material.icons.rounded.WorkHistory
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

enum class ModuleCategory(@StringRes val titleRes: Int) {
    CORE_WORKSPACE(R.string.cat_core_workspace),
    CATALOG_INVENTORY(R.string.cat_catalog_inventory),
    SALES_POS(R.string.cat_sales_pos),
    PURCHASING(R.string.cat_purchasing),
    PARTIES(R.string.cat_parties),
    FINANCE(R.string.cat_finance),
    HR_PAYROLL(R.string.cat_hr_payroll),
    ADMIN_SETTINGS(R.string.cat_admin_settings),
}

enum class ModuleId(
    val key: String,
    @StringRes val titleRes: Int,
    val category: ModuleCategory,
    val requiredPermission: String,
    val scheduledStage: Int,
    val icon: ImageVector,
    val isStage1Active: Boolean = false,
) {
    AUTHENTICATION("authentication", R.string.mod_authentication, ModuleCategory.CORE_WORKSPACE, "auth.session", 1, Icons.Rounded.VerifiedUser, true),
    BUSINESS_MANAGEMENT("business_management", R.string.mod_business_management, ModuleCategory.CORE_WORKSPACE, "businesses.view", 2, Icons.Rounded.Business, true),
    BRANCH_MANAGEMENT("branch_management", R.string.mod_branch_management, ModuleCategory.CORE_WORKSPACE, "branches.view", 2, Icons.Rounded.Storefront, true),
    DASHBOARD("dashboard", R.string.mod_dashboard, ModuleCategory.CORE_WORKSPACE, "dashboard.view", 2, Icons.Rounded.Dashboard, true),

    PRODUCTS("products", R.string.mod_products, ModuleCategory.CATALOG_INVENTORY, "products.view", 3, Icons.Rounded.Inventory2),
    CATEGORIES_BRANDS("categories_brands", R.string.mod_categories_brands, ModuleCategory.CATALOG_INVENTORY, "products.categories", 3, Icons.Rounded.Category),
    INVENTORY("inventory", R.string.mod_inventory, ModuleCategory.CATALOG_INVENTORY, "inventory.view", 3, Icons.Rounded.Warehouse),
    STOCK_TRANSFER("stock_transfer", R.string.mod_stock_transfer, ModuleCategory.CATALOG_INVENTORY, "inventory.transfer", 3, Icons.Rounded.SwapHoriz),
    STOCK_ADJUSTMENT("stock_adjustment", R.string.mod_stock_adjustment, ModuleCategory.CATALOG_INVENTORY, "inventory.adjust", 3, Icons.Rounded.Tune),

    POS("pos", R.string.mod_pos, ModuleCategory.SALES_POS, "pos.operate", 4, Icons.Rounded.PointOfSale),
    SALES("sales", R.string.mod_sales, ModuleCategory.SALES_POS, "sales.view", 4, Icons.Rounded.ShoppingCartCheckout),
    INVOICES("invoices", R.string.mod_invoices, ModuleCategory.SALES_POS, "sales.invoices", 4, Icons.Rounded.ReceiptLong),
    SALES_RETURNS("sales_returns", R.string.mod_sales_returns, ModuleCategory.SALES_POS, "sales.returns", 4, Icons.Rounded.Undo),

    PURCHASES("purchases", R.string.mod_purchases, ModuleCategory.PURCHASING, "purchases.view", 5, Icons.Rounded.ShoppingBag),
    PURCHASE_RETURNS("purchase_returns", R.string.mod_purchase_returns, ModuleCategory.PURCHASING, "purchases.returns", 5, Icons.Rounded.AssignmentReturn),

    CUSTOMERS("customers", R.string.mod_customers, ModuleCategory.PARTIES, "customers.view", 4, Icons.Rounded.Groups),
    SUPPLIERS("suppliers", R.string.mod_suppliers, ModuleCategory.PARTIES, "suppliers.view", 5, Icons.Rounded.LocalShipping),

    ACCOUNTING("accounting", R.string.mod_accounting, ModuleCategory.FINANCE, "accounting.view", 6, Icons.Rounded.AccountBalance),
    CASH_BANK("cash_bank", R.string.mod_cash_bank, ModuleCategory.FINANCE, "accounting.cash_bank", 6, Icons.Rounded.AccountBalanceWallet),
    EXPENSES_INCOME("expenses_income", R.string.mod_expenses_income, ModuleCategory.FINANCE, "accounting.expenses", 6, Icons.Rounded.Payments),

    HR_EMPLOYEES("hr_employees", R.string.mod_hr_employees, ModuleCategory.HR_PAYROLL, "hr.employees", 7, Icons.Rounded.Badge),
    ATTENDANCE("attendance", R.string.mod_attendance, ModuleCategory.HR_PAYROLL, "hr.attendance", 7, Icons.Rounded.FactCheck),
    LEAVE_MANAGEMENT("leave_management", R.string.mod_leave_management, ModuleCategory.HR_PAYROLL, "hr.leaves", 7, Icons.Rounded.EventAvailable),
    PAYROLL("payroll", R.string.mod_payroll, ModuleCategory.HR_PAYROLL, "hr.payroll", 7, Icons.Rounded.WorkHistory),

    REPORTS_ANALYTICS("reports_analytics", R.string.mod_reports_analytics, ModuleCategory.ADMIN_SETTINGS, "reports.view", 8, Icons.Rounded.Analytics),
    NOTIFICATIONS("notifications", R.string.mod_notifications, ModuleCategory.ADMIN_SETTINGS, "notifications.view", 8, Icons.Rounded.Notifications),
    SUBSCRIPTION_BILLING("subscription_billing", R.string.mod_subscription_billing, ModuleCategory.ADMIN_SETTINGS, "billing.view", 8, Icons.Rounded.CreditCard),
    BUSINESS_SETTINGS("business_settings", R.string.mod_business_settings, ModuleCategory.ADMIN_SETTINGS, "settings.business", 8, Icons.Rounded.Settings),
    USER_PROFILE("user_profile", R.string.mod_user_profile, ModuleCategory.ADMIN_SETTINGS, "profile.view", 2, Icons.Rounded.Person);

    companion object {
        fun fromKey(key: String): ModuleId? = entries.firstOrNull { it.key == key }
    }
}
