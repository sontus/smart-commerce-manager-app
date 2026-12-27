package com.example.feature.operations.data.remote

import com.example.core.network.ApiHeaders
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.QueryMap

/**
 * Exact Laravel 13 REST endpoints covering Purchases, Suppliers, Customers,
 * Double-Entry Accounting, Cash & Bank, Expenses/Income, HR/Employees, Attendance,
 * Leave Management, Payroll, Notifications, and Subscription & Billing.
 */
interface OperationsApiService {

    // Purchases & Suppliers
    @GET("purchases")
    suspend fun getPurchases(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("purchases/{id}/order")
    suspend fun placePurchaseOrder(@Path("id") id: String): Map<String, Any?>

    @POST("purchases/{id}/cancel")
    suspend fun cancelPurchase(@Path("id") id: String): Map<String, Any?>

    @GET("purchase-returns")
    suspend fun getPurchaseReturns(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("suppliers")
    suspend fun getSuppliers(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("suppliers")
    suspend fun createSupplier(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @GET("suppliers/payables")
    suspend fun getSupplierPayables(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    // Customers
    @GET("customers")
    suspend fun getCustomers(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("customers")
    suspend fun createCustomer(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    // Accounting, Cash & Bank, Expenses & Income
    @GET("mobile/accounting/dashboard")
    suspend fun getAccountingDashboard(): Map<String, Any?>

    @GET("accounting/journals")
    suspend fun getJournals(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @Headers("${ApiHeaders.REQUIRE_IDEMPOTENCY}: true")
    @POST("accounting/journals/{id}/reverse")
    suspend fun reverseJournal(@Path("id") id: String): Map<String, Any?>

    @GET("accounting/cash-bank")
    suspend fun getCashBankAccounts(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("mobile/accounting/transactions")
    suspend fun getAccountingTransactions(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @Headers("${ApiHeaders.REQUIRE_IDEMPOTENCY}: true")
    @POST("mobile/accounting/entries")
    suspend fun createAccountingEntry(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    // HR, Attendance, Leave, Payroll
    @GET("employees")
    suspend fun getEmployees(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("departments")
    suspend fun getDepartments(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @GET("attendance/my-today")
    suspend fun getMyAttendanceToday(): Map<String, Any?>

    @GET("attendance/my-history")
    suspend fun getMyAttendanceHistory(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("attendance/check-in")
    suspend fun checkIn(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @POST("attendance/check-out")
    suspend fun checkOut(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @GET("leave/balances")
    suspend fun getLeaveBalances(): Map<String, Any?>

    @GET("leave/applications")
    suspend fun getLeaveApplications(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("leave/applications")
    suspend fun createLeaveApplication(@Body payload: Map<String, @JvmSuppressWildcards Any?>): Map<String, Any?>

    @POST("leave/applications/{id}/cancel")
    suspend fun cancelLeaveApplication(@Path("id") id: String): Map<String, Any?>

    @GET("mobile/payroll/summary")
    suspend fun getPayrollSummary(): Map<String, Any?>

    @GET("mobile/payroll/payslips")
    suspend fun getPayrollPayslips(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    // Notifications & Subscriptions
    @GET("mobile/notifications")
    suspend fun getMobileNotifications(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>

    @POST("mobile/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: String): Map<String, Any?>

    @POST("mobile/notifications/mark-all-read")
    suspend fun markAllNotificationsRead(): Map<String, Any?>

    @GET("mobile/subscription/current")
    suspend fun getSubscriptionCurrent(): Map<String, Any?>

    @GET("mobile/subscription/usage")
    suspend fun getSubscriptionUsage(): Map<String, Any?>

    @GET("mobile/subscription/plans")
    suspend fun getSubscriptionPlans(): Map<String, Any?>

    @GET("mobile/subscription/invoices")
    suspend fun getSubscriptionInvoices(@QueryMap query: Map<String, String> = emptyMap()): Map<String, Any?>
}
