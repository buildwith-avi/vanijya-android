package com.example.feature.reports

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.core.database.AuditLogEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.BudgetEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemBatchEntity
import com.example.core.database.ItemCategoryEntity
import com.example.core.database.ItemEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AdvanceRecoveryEntity
import com.example.core.database.AttendanceEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.LeaveBalanceEntity
import com.example.core.database.LeaveTypeEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollPaymentEntity
import com.example.core.database.PayrollRunEntity
import com.example.core.database.PayslipEntity
import com.example.core.database.WarehouseEntity
import com.example.core.model.BankAccountCalculator
import com.example.core.model.CashBankConstants
import com.example.core.model.CashBookCalculator
import com.example.core.model.PartyLedgerCalculator
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step5BConstants
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import com.example.core.model.StockCostingMethod
import com.example.core.model.StockLedgerCalculator
import com.example.core.pdf.ExpenseReportRowInput
import com.example.core.pdf.GeneratedPdfResult
import com.example.core.pdf.GstAndPayrollReportPdfGenerators
import com.example.core.pdf.PayslipDocumentInput
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.ReportPdfDocumentSpec
import com.example.core.pdf.SalesAndPartyReportPdfGenerators
import com.example.core.pdf.Step5BReportPdfGenerators
import com.example.core.pdf.Step6AReportPdfGenerators
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.WarningAmber
import com.example.core.database.AccountHeadMappingEntity
import com.example.core.database.AdvanceTaxPaymentEntity
import com.example.core.database.AssetBlockEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.DepreciationEntryEntity
import com.example.core.database.EinvoiceInfoEntity
import com.example.core.database.EwayInfoEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.FyClosingSnapshotEntity
import com.example.core.database.GstDueDateEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.Gstr2bImportEntity
import com.example.core.database.Gstr2bRowEntity
import com.example.core.database.LawSectionMapEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.ReportFavouriteEntity
import com.example.core.database.TaxInstalmentDateEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.database.TaxSlabEntity
import com.example.core.database.TcsEntryEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.TdsSectionEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.model.AdvanceTaxEstimator
import com.example.core.model.BalanceSheetReport
import com.example.core.model.BusinessReportsEngine
import com.example.core.model.CashFlowReport
import com.example.core.model.DateRangeWindow
import com.example.core.model.DepreciationScheduleEngine
import com.example.core.model.EinvoiceEwayEngine
import com.example.core.model.FinancialStatementsEngine
import com.example.core.model.FinancialYearRangeHelper
import com.example.core.model.GstConstants
import com.example.core.model.GstFilingCalendarEngine
import com.example.core.model.GstPeriodHelper
import com.example.core.model.Gstr9HelperEngine
import com.example.core.model.OtherTaxDataAndGstRecoEngine
import com.example.core.model.PresumptiveTaxCalculator
import com.example.core.model.ProfitAndLossReport
import com.example.core.model.Step7A1GstEngine
import com.example.core.model.Step7A2Constants
import com.example.core.model.Step7B2Constants
import com.example.core.model.TaxLawVersionResolver
import com.example.core.model.TrialBalanceReport
import com.example.core.pdf.Step6BReportPdfGenerators
import com.example.core.pdf.Step7A1GstReportPdfGenerators
import com.example.core.pdf.Step7A2GstReportPdfGenerators
import com.example.core.pdf.Step7B1ReportPdfGenerators
import com.example.core.pdf.Step7B2TaxReportPdfGenerators
import com.example.core.pdf.StockAndFinanceReportPdfGenerators
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class ReportCatalogEntry(
    val id: String,
    val category: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val isFavourite: Boolean = false
)

/**
 * Cohesive read-only snapshot of local Room entities passed into [ReportsFoundationScreen].
 * Keeps composable parameter counts compact and avoids any data mutation or recalculation.
 */
data class ReportsScreenData(
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val activeCompany: CompanyEntity? = null,
    val parties: List<PartyEntity> = emptyList(),
    val partyLedgerEntries: List<PartyLedgerEntryEntity> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val itemBatches: List<ItemBatchEntity> = emptyList(),
    val stockLedger: List<StockLedgerEntity> = emptyList(),
    val stockCostLayers: List<StockCostLayerEntity> = emptyList(),
    val stockCostingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
    val itemCategories: List<ItemCategoryEntity> = emptyList(),
    val warehouses: List<WarehouseEntity> = emptyList(),
    val transactions: List<TxnEntity> = emptyList(),
    val txnLines: List<TxnLineEntity> = emptyList(),
    val txnTaxLines: List<TxnTaxLineEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val cashEntries: List<CashEntryEntity> = emptyList(),
    val bankEntries: List<BankEntryEntity> = emptyList(),
    // Step 5B
    val expenseCategories: List<ExpenseCategoryEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val otherIncomes: List<OtherIncomeEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val loanSchedules: List<LoanScheduleEntity> = emptyList(),
    // Step 6A
    val employees: List<EmployeeEntity> = emptyList(),
    val attendanceRecords: List<AttendanceEntity> = emptyList(),
    val leaveTypes: List<LeaveTypeEntity> = emptyList(),
    val leaveBalances: List<LeaveBalanceEntity> = emptyList(),
    val holidays: List<HolidayEntity> = emptyList(),
    // Step 6B
    val payrollRuns: List<PayrollRunEntity> = emptyList(),
    val payrollLines: List<PayrollLineEntity> = emptyList(),
    val payrollPayments: List<PayrollPaymentEntity> = emptyList(),
    val advanceLoans: List<AdvanceLoanEntity> = emptyList(),
    val advanceRecoveries: List<AdvanceRecoveryEntity> = emptyList(),
    val payslips: List<PayslipEntity> = emptyList(),
    // Step 7A-1 & 7A-2
    val txnLinks: List<TxnLinkEntity> = emptyList(),
    val gstSettings: List<GstSettingEntity> = emptyList(),
    val gstDueDates: List<GstDueDateEntity> = emptyList(),
    val gstReturnSnapshots: List<GstReturnSnapshotEntity> = emptyList(),
    val einvoiceInfos: List<EinvoiceInfoEntity> = emptyList(),
    val ewayInfos: List<EwayInfoEntity> = emptyList(),
    val gstr2bImports: List<Gstr2bImportEntity> = emptyList(),
    val gstr2bRows: List<Gstr2bRowEntity> = emptyList(),
    // Step 7B-1
    val openingBalances: List<OpeningBalanceEntity> = emptyList(),
    val capitalEntries: List<CapitalEntryEntity> = emptyList(),
    val accountHeadMappings: List<AccountHeadMappingEntity> = emptyList(),
    val fyClosingSnapshots: List<FyClosingSnapshotEntity> = emptyList(),
    val reportFavourites: List<ReportFavouriteEntity> = emptyList(),
    // Step 7B-2
    val taxSettings: List<TaxSettingEntity> = emptyList(),
    val lawSectionMaps: List<LawSectionMapEntity> = emptyList(),
    val assetBlocks: List<AssetBlockEntity> = emptyList(),
    val fixedAssets: List<FixedAssetEntity> = emptyList(),
    val depreciationEntries: List<DepreciationEntryEntity> = emptyList(),
    val tdsSections: List<TdsSectionEntity> = emptyList(),
    val tdsEntries: List<TdsEntryEntity> = emptyList(),
    val tcsEntries: List<TcsEntryEntity> = emptyList(),
    val advanceTaxPayments: List<AdvanceTaxPaymentEntity> = emptyList(),
    val taxSlabs: List<TaxSlabEntity> = emptyList(),
    val taxInstalmentDates: List<TaxInstalmentDateEntity> = emptyList(),
    // Step 7B-3
    val itrDatasheetNotes: List<com.example.core.database.ItrDatasheetNoteEntity> = emptyList(),
    val activeUserName: String = "Owner",
    val fyStartMonth: Int = 4
)

data class ReportFilterOptions(
    val categoryName: String = "All",
    val warehouseName: String = "All",
    val supplierId: String? = null,
    val valuationMethod: StockCostingMethod? = null,
    val deadStockDays: Int = 60,
    val expiryHorizonDays: Int = 90,
    val movementType: String = "All",
    val bankAccountId: String? = null,
    // Step 5B
    val expenseGroupBy: String = "Category",
    val expenseCategory: String = "All",
    val expensePaymentMode: String = "All",
    val loanId: String? = null,
    // Step 6A & 6B
    val staffDepartment: String = "All",
    val staffStatus: String = "All",
    val payrollMonthKey: String = "",
    val payrollEmployeeId: String? = null,
    // Step 7A-2
    val gstComplianceStatus: String = "All",
    val gstReturnType: String = "All",
    // Step 7B-1
    val selectedFyCode: String = "",
    val compareWithPrevious: Boolean = false,
    val includeDepreciation: Boolean = true,
    val customStartMs: Long = 0L,
    val customEndMs: Long = 0L,
    val salesperson: String = "All",
    val orderType: String = "All",
    val marginGroupBy: String = "Item"
)

object ReportPdfCatalogHelper {

    val categories: List<String> = listOf(
        "All",
        "Sales",
        "Purchases",
        "Parties",
        "Stock",
        "Cash and Bank",
        "Expenses and Income",
        "GST",
        "Staff and Payroll",
        "Financial Statements",
        "Tax and ITR"
    )

    val allReports: List<ReportCatalogEntry> = listOf(
        // Sales
        ReportCatalogEntry("sale_report", "Sales", "Sale Summary", "Sales invoices with taxable value, GST, trend chart & monthly subtotals", Icons.Default.TrendingUp, EmeraldPrimary, true),
        ReportCatalogEntry("item_wise_sales", "Sales", "Sale by Item", "Quantity sold, avg rate, taxable value & GST per SKU", Icons.Default.Inventory2, EmeraldPrimary),
        ReportCatalogEntry("sale_by_category", "Sales", "Sale by Category", "Category-wise sales volume, tax & gross margin share", Icons.Default.GridView, EmeraldPrimary),
        ReportCatalogEntry("party_wise_sales", "Sales", "Sale by Party", "Sales volume, tax & receivables grouped by customer with bar split", Icons.Default.People, EmeraldPrimary),
        ReportCatalogEntry("sale_by_salesperson", "Sales", "Sale by Salesperson", "Sales invoices, taxable revenue & margin by local user / salesperson", Icons.Default.Badge, GoldPrimary),
        ReportCatalogEntry("sale_returns", "Sales", "Sale Returns", "Credit notes and sales returns with taxable & GST reversal breakdown", Icons.Default.ReceiptLong, CoralError),
        ReportCatalogEntry("bill_wise_profit", "Sales", "Bill-wise Profit", "Invoice-by-invoice revenue vs COGS cost & gross margin %", Icons.Default.Assessment, GoldPrimary, true),
        ReportCatalogEntry("discount_report", "Sales", "Discount Report", "Bill & line discounts granted across invoices with effective %", Icons.Default.LocalOffer, AmberSale),
        ReportCatalogEntry("pending_orders", "Sales", "Pending Orders", "Unconverted open Sale Orders and Purchase Orders", Icons.Default.HourglassBottom, AmberSale),
        ReportCatalogEntry("delivery_challan_status", "Sales", "Delivery Challan Status", "Open, converted & cancelled delivery challans with dispatch values", Icons.Default.LocalShipping, PurchaseBlue),
        ReportCatalogEntry("top_customers", "Sales", "Top Customers", "Highest-value customers ranked by sales, collections & pending dues", Icons.Default.People, EmeraldPrimary),
        ReportCatalogEntry("top_items", "Sales", "Top Items", "Best-selling SKUs ranked by revenue, quantity & gross profit", Icons.Default.TrendingUp, EmeraldPrimary),
        ReportCatalogEntry("margin_analysis", "Sales", "Margin Analysis", "Gross margin % and profit breakdown grouped by Item or Category", Icons.Default.Percent, GoldPrimary),
        ReportCatalogEntry("month_on_month", "Sales", "Month-on-Month Comparison", "12-month Financial Year trend of Sales, Purchases, Expenses & Profit", Icons.Default.CalendarMonth, VioletPrimary, true),

        // Purchases
        ReportCatalogEntry("purchase_report", "Purchases", "Purchase Summary", "Purchase bills register with ITC tax, trend chart & monthly subtotals", Icons.Default.ShoppingCart, PurchaseBlue, true),
        ReportCatalogEntry("party_wise_purchase", "Purchases", "Purchase by Supplier", "Purchase volume, ITC tax & payables grouped by supplier", Icons.Default.People, PurchaseBlue, true),
        ReportCatalogEntry("item_wise_purchase", "Purchases", "Purchase by Item", "Quantity purchased, avg cost, taxable value & GST per SKU", Icons.Default.Inventory2, PurchaseBlue),

        // Parties
        ReportCatalogEntry("party_statement", "Parties", "Party Statement", "Opening, running & closing balance ledger with aging breakdown", Icons.Default.People, PurchaseBlue, true),
        ReportCatalogEntry("party_wise_pnl", "Parties", "Party-wise Profit and Loss", "Net sales less returns vs COGS cost & margin per customer", Icons.Default.Assessment, EmeraldPrimary),
        ReportCatalogEntry("receivable_aging", "Parties", "Outstanding Receivables", "Customer overdue 0-30, 31-60, 61-90 & 90+ days buckets & chart", Icons.Default.People, CoralError, true),
        ReportCatalogEntry("payable_aging", "Parties", "Outstanding Payables", "Supplier dues across 0-30, 31-60, 61-90 & 90+ days buckets & chart", Icons.Default.People, AmberSale),

        // Stock
        ReportCatalogEntry("stock_summary", "Stock", "Stock Summary", "Category-grouped closing stock quantities, rates & cost value", Icons.Default.Inventory2, EmeraldPrimary, true),
        ReportCatalogEntry("stock_valuation", "Stock", "Stock Valuation", "Weighted Average & FIFO inventory valuation vs retail & margin", Icons.Default.Assessment, GoldPrimary, true),
        ReportCatalogEntry("low_stock", "Stock", "Low Stock & Reorder", "SKUs below minimum stock level with deficit & reorder cost", Icons.Default.Inventory2, CoralError),
        ReportCatalogEntry("slow_moving_items", "Stock", "Slow-moving Items", "Stocked items with no outward movement in 30/60/90/180+ days", Icons.Default.HourglassBottom, AmberSale),
        ReportCatalogEntry("dead_stock", "Stock", "Dead Stock", "Items with stock on hand & no movement in N days (30/60/90/180d)", Icons.Default.HourglassBottom, AmberSale),
        ReportCatalogEntry("expiry_report", "Stock", "Expiry Report", "Expired & expiring-soon batches with days left & value at risk", Icons.Default.EventBusy, CoralError),
        ReportCatalogEntry("item_movement_ledger", "Stock", "Item Movement Ledger", "Chronological stock In/Out ledger across all movements", Icons.Default.Description, PurchaseBlue),
        ReportCatalogEntry("item_wise_profit", "Stock", "Item-wise Profit", "Per-SKU sales revenue, COGS cost, gross profit & margin %", Icons.Default.TrendingUp, EmeraldPrimary),
        ReportCatalogEntry("item_price_catalogue", "Stock", "Item Price List & Catalogue", "3-column visual item photo catalogue PDF + full Excel price list", Icons.Default.GridView, VioletPrimary, true),

        // Cash and Bank
        ReportCatalogEntry("daybook", "Cash and Bank", "Day Book", "All transactions of a day across sales, purchases, cash & bank", Icons.Default.Description, AmberSale, true),
        ReportCatalogEntry("cash_book", "Cash and Bank", "Cash Book", "Cash receipts, payouts & adjustments with running cash-in-hand balance", Icons.Default.AccountBalanceWallet, EmeraldPrimary, true),
        ReportCatalogEntry("bank_statement", "Cash and Bank", "Bank Statement", "Per-account bank deposits, withdrawals, UPI, cheques & running balance", Icons.Default.AccountBalance, PurchaseBlue, true),
        ReportCatalogEntry("all_transactions", "Cash and Bank", "All Transactions", "Complete register across invoices, purchases, cash & bank entries", Icons.Default.ReceiptLong, VioletPrimary),

        // Expenses and Income (Step 5B)
        ReportCatalogEntry("expense_report", "Expenses and Income", "Expense Report", "Expenses grouped by category, vendor, or month with chart & group subtotals", Icons.Default.ReceiptLong, CoralError, true),
        ReportCatalogEntry("expense_transactions", "Expenses and Income", "Expense Transactions", "Complete expense register with bill no., taxable value, GST & ITC status", Icons.Default.Description, CoralError),
        ReportCatalogEntry("other_income_report", "Expenses and Income", "Other Income Report", "Interest, commission, rent received & scrap sale with GST breakdown", Icons.Default.TrendingUp, EmeraldPrimary),
        ReportCatalogEntry("budget_vs_actual", "Expenses and Income", "Budget versus Actual", "Monthly category budget limits vs actual spend, variance & bar chart", Icons.Default.Savings, AmberSale, true),
        ReportCatalogEntry("loan_statement", "Expenses and Income", "Loan Statement", "Paid EMIs & prepayments with principal, interest & closing balance", Icons.Default.AccountBalance, PurchaseBlue),
        ReportCatalogEntry("emi_schedule", "Expenses and Income", "EMI Schedule", "Full amortization schedule with Paid, Due & Overdue status", Icons.Default.Payments, VioletPrimary),

        // GST (Step 7A-1 & 7A-2)
        ReportCatalogEntry("gstr1", "GST", "GSTR-1 Outward Supplies", "B2B, B2CL, B2CS, Exports & CDNR sections with subtotals (auto-landscape)", Icons.Default.Percent, GoldPrimary, true),
        ReportCatalogEntry("gstr3b", "GST", "GSTR-3B Monthly Summary", "Tables 3.1, 3.2, 4 ITC & legal set-off Net Tax Payable", Icons.Default.Percent, GoldPrimary, true),
        ReportCatalogEntry("hsn_summary", "GST", "HSN Summary (Table 12 B2B & B2C)", "Separate B2B & B2C HSN summaries with UQC, qty & reconciliation", Icons.Default.Percent, AmberSale),
        ReportCatalogEntry("sale_gst_register", "GST", "Sale GST Register", "Invoice-wise outward sales with GSTIN, POS, CGST/SGST/IGST & Cess", Icons.Default.ReceiptLong, EmeraldPrimary),
        ReportCatalogEntry("purchase_gst_register", "GST", "Purchase GST Register", "Purchase bills & GST expenses with ITC eligibility & RCM flags", Icons.Default.ShoppingCart, PurchaseBlue),
        ReportCatalogEntry("tax_rate_summary", "GST", "Tax-Rate-Wise Summary", "Taxable & GST totals grouped by 0%, 5%, 12%, 18%, 28% slabs", Icons.Default.Percent, EmeraldPrimary),
        ReportCatalogEntry("gst_head_ledger", "GST", "CGST / SGST / IGST / Cess Ledger", "Tax head output liability, ITC cross-utilisation, RCM cash & carry-forward", Icons.Default.AccountBalance, VioletPrimary),
        ReportCatalogEntry("itc_register", "GST", "ITC Register", "Eligible vs ineligible Input Tax Credit across purchases & expenses", Icons.Default.Percent, PurchaseBlue),
        ReportCatalogEntry("rcm_register", "GST", "Reverse Charge Register", "All RCM-flagged inward/outward supplies payable in cash", Icons.Default.Payments, CoralError),
        ReportCatalogEntry("nil_exempt_register", "GST", "Nil / Exempt / Non-GST Register", "Table 8 inter/intra registered & unregistered nil/exempt supplies", Icons.Default.Description, AmberSale),
        ReportCatalogEntry("documents_issued_register", "GST", "Documents Issued Register", "Table 13 series-wise first/last number, issued, cancelled & net count", Icons.Default.Description, GoldPrimary),
        ReportCatalogEntry("cmp08_summary", "GST", "CMP-08 Quarterly Summary", "Composition taxpayer quarterly turnover × composition rate + RCM", Icons.Default.Assessment, VioletPrimary),
        ReportCatalogEntry("gst_filing_status", "GST", "Filing Status Report", "GSTR-1, 3B, IFF, CMP-08 & GSTR-9 due dates, ARN, status & post-filing flags", Icons.Default.CalendarMonth, GoldPrimary, true),
        ReportCatalogEntry("gst_einvoice_register", "GST", "E-invoice Register", "Eligible B2B, export & note invoices with IRN, Ack No & JSON export status", Icons.Default.ReceiptLong, EmeraldPrimary),
        ReportCatalogEntry("gst_eway_register", "GST", "E-way Bill Register", "Invoices & challans with EWB No, validity, vehicle & threshold warnings", Icons.Default.LocalShipping, AmberSale),
        ReportCatalogEntry("gst_gstr2b_reconciliation", "GST", "GSTR-2B Reconciliation", "Offline portal vs books ITC reconciliation (Matched, Mismatch, Portal/Books only)", Icons.Default.CompareArrows, PurchaseBlue, true),
        ReportCatalogEntry("gst_gstr9_helper", "GST", "GSTR-9 Helper", "Annual FY CA helper tables (4, 5, 6, 7, 9, 17, 18) with snapshot diff check", Icons.Default.Summarize, VioletPrimary),
        ReportCatalogEntry("gst_changes_after_filing", "GST", "Changes After Filing", "Post-filing snapshot vs current books difference audit for filed GST periods", Icons.Default.WarningAmber, CoralError),

        // Staff and Payroll (Step 6A & 6B)
        ReportCatalogEntry("daily_attendance", "Staff and Payroll", "Daily Attendance", "Day-wise staff presence, check-in/out times, overtime & notes", Icons.Default.Badge, EmeraldPrimary, true),
        ReportCatalogEntry("attendance_sheet", "Staff and Payroll", "Monthly Attendance Sheet", "Landscape monthly 1-31 colour-coded P/A/H/L/W attendance calendar", Icons.Default.CalendarMonth, VioletPrimary, true),
        ReportCatalogEntry("employee_attendance_summary", "Staff and Payroll", "Employee Attendance Summary", "Per-employee monthly totals of Present, Absent, Half-day, Leave & OT", Icons.Default.Assessment, PurchaseBlue),
        ReportCatalogEntry("leave_balance", "Staff and Payroll", "Leave Balance", "Yearly leave quota, used days & available paid leave balance per staff", Icons.Default.EventBusy, AmberSale),
        ReportCatalogEntry("employee_list", "Staff and Payroll", "Employee List", "Active & inactive staff directory with department, role & pay summary", Icons.Default.People, GoldPrimary),
        ReportCatalogEntry("salary_register", "Staff and Payroll", "Salary Register", "Employee earnings, PF/ESI/PT deductions & net pay (auto-landscape)", Icons.Default.Badge, EmeraldPrimary, true),
        ReportCatalogEntry("payroll_cost_summary", "Staff and Payroll", "Payroll Cost Summary", "Payroll cost by department & month with CTC chart & subtotals", Icons.Default.Assessment, VioletPrimary, true),
        ReportCatalogEntry("advance_ledger", "Staff and Payroll", "Advance and Loan Ledger", "Employee salary advances given, recovered & running balance", Icons.Default.AccountBalanceWallet, AmberSale),
        ReportCatalogEntry("pf_esi_pt_summary", "Staff and Payroll", "PF / ESI / Professional Tax", "Statutory employee & employer contribution schedule", Icons.Default.Percent, GoldPrimary),
        ReportCatalogEntry("employee_annual_summary", "Staff and Payroll", "Employee Annual Summary", "Month-by-month Financial Year earnings & deductions (CA Form 16)", Icons.Default.Description, PurchaseBlue),
        ReportCatalogEntry("salary_payments_report", "Staff and Payroll", "Salary Payments Report", "Salary disbursement register across Cash, Bank, UPI & reversals", Icons.Default.Payments, EmeraldPrimary),
        ReportCatalogEntry("payslip_sheet", "Staff and Payroll", "Employee Payslip (A4)", "A4 payslip with side-by-side Earnings & Deductions, net pay & words", Icons.Default.ReceiptLong, PurchaseBlue),

        // Financial Statements (Step 7B-1)
        ReportCatalogEntry("pnl", "Financial Statements", "Profit and Loss Statement", "Trading & P&L with opening/closing stock, depreciation, margins & YoY compare", Icons.Default.Assessment, EmeraldPrimary, true),
        ReportCatalogEntry("balancesheet", "Financial Statements", "Balance Sheet", "Assets, liabilities, owner capital, drawings & explicit opening balance check", Icons.Default.AccountBalance, VioletPrimary, true),
        ReportCatalogEntry("trial_balance", "Financial Statements", "Trial Balance", "All account heads with Debit & Credit totals and equal-sides verification", Icons.Default.Description, PurchaseBlue, true),
        ReportCatalogEntry("cash_flow", "Financial Statements", "Cash Flow Statement", "Operating, Investing & Financing cash flows with activity bar chart", Icons.Default.TrendingUp, GoldPrimary, true),

        // Tax and ITR (Step 7B-2 & 7B-3)
        ReportCatalogEntry("tax_itr_data_sheet", "Tax and ITR", "ITR Data Sheet", "10-section CA-ready ITR data sheet with Form Hint, books & manual sources", Icons.Default.Description, EmeraldPrimary, true),
        ReportCatalogEntry("itr_summary", "Tax and ITR", "CA Pack & ITR Summary", "Consolidated CA filing pack index covering GST, P&L, Stock & Receivables", Icons.Default.Description, VioletPrimary, true),
        ReportCatalogEntry("tax_presumptive_summary", "Tax and ITR", "Presumptive Tax Computation", "Digital vs cash split, turnover limit & books profit comparison (1961 / 2025 Act)", Icons.Default.Assessment, EmeraldPrimary, true),
        ReportCatalogEntry("tax_depreciation_schedule", "Tax and ITR", "Depreciation Schedule (Block-wise)", "Opening WDV, >=180d & <180d additions, disposals, Tax & Book depreciation", Icons.Default.Inventory2, GoldPrimary, true),
        ReportCatalogEntry("tax_fixed_asset_register", "Tax and ITR", "Fixed Asset Register", "Complete list of business assets with put-to-use dates, methods & disposals", Icons.Default.Business, PurchaseBlue),
        ReportCatalogEntry("tax_tds_receivable", "Tax and ITR", "TDS Receivable & 26AS / AIS Check", "Deductor-wise TDS credit per books vs Form 26AS / AIS differences", Icons.Default.CompareArrows, VioletPrimary, true),
        ReportCatalogEntry("tax_tds_payable", "Tax and ITR", "TDS Payable Register", "Vendor-wise TDS deducted, challan status & statutory section tags", Icons.Default.Payments, AmberSale),
        ReportCatalogEntry("tax_tcs_register", "Tax and ITR", "TCS Ledger", "Tax Collected at Source payable and TCS credit paid across parties", Icons.Default.ReceiptLong, GoldPrimary),
        ReportCatalogEntry("tax_advance_tax_schedule", "Tax and ITR", "Advance Tax Schedule & Challans", "Estimated slab tax, instalments (4-step or 15 Mar) & challan receipts", Icons.Default.CalendarMonth, EmeraldPrimary, true),
        ReportCatalogEntry("tax_other_itr_data", "Tax and ITR", "Other Data for Return", "Owner capital, drawings, loans & interest, bank interest & accounts operated", Icons.Default.AccountBalance, PurchaseBlue),
        ReportCatalogEntry("tax_gst_turnover_reco", "Tax and ITR", "Books vs GST Turnover Reco", "Period-by-period books taxable turnover vs filed GST return snapshots", Icons.Default.FactCheck, EmeraldPrimary, true)
    )

    fun resolveWindow(
        datePreset: String,
        filters: ReportFilterOptions = ReportFilterOptions(),
        fyStartMonth: Int = 4
    ): DateRangeWindow = FinancialYearRangeHelper.resolveRange(
        datePreset = datePreset,
        selectedFyCode = filters.selectedFyCode,
        fyStartMonth = fyStartMonth,
        customStartMs = filters.customStartMs,
        customEndMs = filters.customEndMs
    )

    fun resolvePeriodRangeMs(
        datePreset: String,
        filters: ReportFilterOptions = ReportFilterOptions(),
        fyStartMonth: Int = 4
    ): Pair<Long, Long> {
        val w = resolveWindow(datePreset, filters, fyStartMonth)
        return w.startMs to w.endMs
    }

    fun resolvePeriodLabel(
        datePreset: String,
        filters: ReportFilterOptions = ReportFilterOptions(),
        fyStartMonth: Int = 4
    ): String = resolveWindow(datePreset, filters, fyStartMonth).label

    private fun resolveTaxSettingForFy(data: ReportsScreenData, fyCode: String): TaxSettingEntity {
        val companyId = data.activeCompany?.id.orEmpty().ifBlank { "default" }
        return data.taxSettings.firstOrNull { !it.isDeleted && it.fyCode == fyCode }
            ?: data.taxSettings.firstOrNull { !it.isDeleted }?.copy(fyCode = fyCode)
            ?: Step7B2Constants.defaultTaxSetting(companyId, fyCode, data.activeCompany?.pan.orEmpty())
    }

    fun computeProfitAndLossFor(
        data: ReportsScreenData,
        datePreset: String,
        filters: ReportFilterOptions = ReportFilterOptions()
    ): ProfitAndLossReport {
        val window = resolveWindow(datePreset, filters, data.fyStartMonth)
        val activeTaxSetting = resolveTaxSettingForFy(data, window.fyCode)
        return FinancialStatementsEngine.computeProfitAndLoss(
            window = window,
            fyStartMonth = data.fyStartMonth,
            costingMethod = filters.valuationMethod ?: data.stockCostingMethod,
            includeDepreciation = filters.includeDepreciation,
            compareWithPrevious = filters.compareWithPrevious,
            transactions = data.transactions,
            expenses = data.expenses,
            otherIncomes = data.otherIncomes,
            items = data.items,
            costLayers = data.stockCostLayers,
            payrollLines = data.payrollLines,
            openingBalances = data.openingBalances,
            accountMappings = data.accountHeadMappings,
            fixedAssets = data.fixedAssets,
            assetBlocks = data.assetBlocks,
            taxSetting = activeTaxSetting
        )
    }

    fun computeBalanceSheetFor(
        data: ReportsScreenData,
        datePreset: String,
        filters: ReportFilterOptions = ReportFilterOptions()
    ): BalanceSheetReport {
        val window = resolveWindow(datePreset, filters, data.fyStartMonth)
        val asOfMs = if (datePreset == "All Time") System.currentTimeMillis() else window.endMs
        val activeTaxSetting = resolveTaxSettingForFy(data, window.fyCode)
        return FinancialStatementsEngine.computeBalanceSheet(
            fyCode = window.fyCode,
            asOfDateMs = asOfMs,
            fyStartMonth = data.fyStartMonth,
            costingMethod = filters.valuationMethod ?: data.stockCostingMethod,
            includeDepreciation = filters.includeDepreciation,
            openingBalances = data.openingBalances,
            capitalEntries = data.capitalEntries,
            transactions = data.transactions,
            payments = data.payments,
            expenses = data.expenses,
            otherIncomes = data.otherIncomes,
            parties = data.parties,
            items = data.items,
            costLayers = data.stockCostLayers,
            bankAccounts = data.bankAccounts,
            cashEntries = data.cashEntries,
            bankEntries = data.bankEntries,
            loans = data.loans,
            payrollLines = data.payrollLines,
            advanceLoans = data.advanceLoans,
            accountMappings = data.accountHeadMappings,
            fixedAssets = data.fixedAssets,
            assetBlocks = data.assetBlocks,
            taxSetting = activeTaxSetting
        )
    }

    fun computeTrialBalanceFor(
        data: ReportsScreenData,
        datePreset: String,
        filters: ReportFilterOptions = ReportFilterOptions()
    ): TrialBalanceReport {
        val window = resolveWindow(datePreset, filters, data.fyStartMonth)
        val activeTaxSetting = resolveTaxSettingForFy(data, window.fyCode)
        return FinancialStatementsEngine.computeTrialBalance(
            window = window,
            fyStartMonth = data.fyStartMonth,
            costingMethod = filters.valuationMethod ?: data.stockCostingMethod,
            includeDepreciation = filters.includeDepreciation,
            openingBalances = data.openingBalances,
            capitalEntries = data.capitalEntries,
            transactions = data.transactions,
            payments = data.payments,
            expenses = data.expenses,
            otherIncomes = data.otherIncomes,
            parties = data.parties,
            items = data.items,
            costLayers = data.stockCostLayers,
            bankAccounts = data.bankAccounts,
            cashEntries = data.cashEntries,
            bankEntries = data.bankEntries,
            loans = data.loans,
            payrollLines = data.payrollLines,
            advanceLoans = data.advanceLoans,
            accountMappings = data.accountHeadMappings,
            fixedAssets = data.fixedAssets,
            assetBlocks = data.assetBlocks,
            taxSetting = activeTaxSetting
        )
    }

    fun computeCashFlowFor(
        data: ReportsScreenData,
        datePreset: String,
        filters: ReportFilterOptions = ReportFilterOptions()
    ): CashFlowReport {
        val window = resolveWindow(datePreset, filters, data.fyStartMonth)
        return FinancialStatementsEngine.computeCashFlowStatement(
            window = window,
            openingBalances = data.openingBalances,
            capitalEntries = data.capitalEntries,
            cashEntries = data.cashEntries,
            bankEntries = data.bankEntries,
            bankAccounts = data.bankAccounts,
            loans = data.loans,
            loanSchedules = data.loanSchedules
        )
    }

    private fun filterItems(items: List<ItemEntity>, filters: ReportFilterOptions): List<ItemEntity> {
        return items.filter { item ->
            !item.isDeleted &&
                (filters.categoryName == "All" || item.categoryName.equals(filters.categoryName, ignoreCase = true)) &&
                (filters.warehouseName == "All" || item.warehouseName.equals(filters.warehouseName, ignoreCase = true))
        }
    }

    private fun buildItemFiltersDesc(filters: ReportFilterOptions): String {
        val cat = if (filters.categoryName == "All") "All Categories" else "Category: ${filters.categoryName}"
        val wh = if (filters.warehouseName == "All") "All Godowns" else "Godown: ${filters.warehouseName}"
        return "$cat • $wh"
    }

    private fun filterTxnsByDate(txns: List<TxnEntity>, datePreset: String): List<TxnEntity> {
        if (datePreset == "All Time" || datePreset == "This FY") return txns
        val (startMs, endMs) = resolvePeriodRangeMs(datePreset)
        return txns.filter { it.txnDate in startMs..endMs }
    }

    private fun filterMovements(
        movements: List<StockLedgerEntity>,
        datePreset: String,
        filters: ReportFilterOptions
    ): List<StockLedgerEntity> {
        val (startMs, endMs) = resolvePeriodRangeMs(datePreset)
        return movements.filter { mv ->
            val dateOk = (datePreset == "All Time" || datePreset == "This FY") || (mv.movementDate in startMs..endMs)
            val whOk = filters.warehouseName == "All" || mv.warehouseName.equals(filters.warehouseName, ignoreCase = true)
            val typeOk = when (filters.movementType) {
                "All" -> true
                "Purchase" -> mv.movementType.contains("PURCHASE", ignoreCase = true)
                "Sale" -> mv.movementType.contains("SALE", ignoreCase = true)
                "Adjustment" -> mv.movementType.contains("ADJUSTMENT", ignoreCase = true) || mv.movementType == "OPENING"
                "Transfer" -> mv.movementType.contains("TRANSFER", ignoreCase = true)
                "Production" -> mv.movementType.contains("PRODUCTION", ignoreCase = true)
                "Return" -> mv.movementType.contains("RETURN", ignoreCase = true) || mv.movementType.contains("DEBIT", ignoreCase = true) || mv.movementType.contains("CREDIT", ignoreCase = true)
                else -> true
            }
            !mv.isDeleted && dateOk && whOk && typeOk
        }
    }

    /**
     * Builds the unified [ReportPdfDocumentSpec] for any report ID. Used identically for PDF rendering
     * AND Excel (.xlsx) / CSV exports so column ordering and totals never diverge.
     */
    fun buildReportSpec(
        reportId: String,
        data: ReportsScreenData,
        datePreset: String,
        selectedPartyId: String? = null,
        filters: ReportFilterOptions = ReportFilterOptions()
    ): ReportPdfDocumentSpec {
        val window = resolveWindow(datePreset, filters, data.fyStartMonth)
        val periodLabel = window.label
        val filteredItems = filterItems(data.items, filters)
        val filteredItemIds = filteredItems.map { it.id }.toSet()
        val effectiveCostingMethod = filters.valuationMethod ?: data.stockCostingMethod
        val stockMetrics = StockLedgerCalculator.computeRealTimeStockMetrics(filteredItems, data.itemBatches)
        val rangedTxns = if (datePreset == "All Time") {
            data.transactions
        } else {
            data.transactions.filter { it.txnDate in window.startMs..window.endMs }
        }
        val supplierFilteredTxns = if (!filters.supplierId.isNullOrBlank()) {
            rangedTxns.filter { it.partyId == filters.supplierId }
        } else {
            rangedTxns
        }
        val rangeStartMs = if (datePreset == "All Time") 0L else window.startMs
        val rangeEndMs = if (datePreset == "All Time") Long.MAX_VALUE else window.endMs
        val rangedExpenses = data.expenses.filter { exp ->
            !exp.isDeleted &&
                exp.expenseDate in rangeStartMs..rangeEndMs &&
                (filters.expenseCategory == "All" || exp.categoryName.equals(filters.expenseCategory, ignoreCase = true)) &&
                (filters.expensePaymentMode == "All" || exp.paymentMode.equals(filters.expensePaymentMode, ignoreCase = true))
        }
        val rangedOtherIncomes = data.otherIncomes.filter { inc ->
            !inc.isDeleted &&
                inc.incomeDate in rangeStartMs..rangeEndMs &&
                (filters.expensePaymentMode == "All" || inc.paymentMode.equals(filters.expensePaymentMode, ignoreCase = true))
        }
        val expenseRows = if (rangedExpenses.isNotEmpty()) {
            rangedExpenses.map { exp ->
                ExpenseReportRowInput(
                    dateMs = exp.expenseDate,
                    voucherNo = exp.expenseNumber.ifBlank { exp.billNumber },
                    category = exp.categoryName.ifBlank { "Miscellaneous" },
                    description = exp.vendorName.ifBlank { exp.note.ifBlank { exp.categoryName } },
                    paymentMode = exp.paymentMode,
                    amountPaise = exp.amountPaise
                )
            }
        } else {
            deriveExpenseRowsFromPayments(data.payments)
        }
        val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(Date())

        return when (reportId) {
            "sale_report" -> SalesAndPartyReportPdfGenerators.buildSaleReportSpec(
                transactions = rangedTxns,
                periodLabel = periodLabel
            )
            "purchase_report" -> SalesAndPartyReportPdfGenerators.buildPurchaseReportSpec(
                transactions = supplierFilteredTxns,
                periodLabel = periodLabel,
                filtersApplied = if (!filters.supplierId.isNullOrBlank()) {
                    val supName = data.parties.firstOrNull { it.id == filters.supplierId }?.name ?: "Supplier"
                    "Supplier: $supName • Active Purchases"
                } else {
                    "All Suppliers • Active Purchases"
                }
            )
            "daybook" -> {
                if (data.cashEntries.isNotEmpty() || data.bankEntries.isNotEmpty()) {
                    val (startMs, endMs) = resolvePeriodRangeMs(datePreset)
                    val rangedCash = if (datePreset == "All Time" || datePreset == "This FY") data.cashEntries else data.cashEntries.filter { it.entryDate in startMs..endMs }
                    val rangedBank = if (datePreset == "All Time" || datePreset == "This FY") data.bankEntries else data.bankEntries.filter { it.entryDate in startMs..endMs }
                    StockAndFinanceReportPdfGenerators.buildUnifiedDayBookOrAllTransactionsSpec(
                        reportId = "daybook",
                        title = "DAY BOOK",
                        transactions = rangedTxns,
                        cashEntries = rangedCash,
                        bankEntries = rangedBank,
                        periodLabel = periodLabel
                    )
                } else {
                    SalesAndPartyReportPdfGenerators.buildDayBookSpec(
                        transactions = rangedTxns,
                        periodLabel = periodLabel
                    )
                }
            }
            "all_transactions" -> {
                if (data.cashEntries.isNotEmpty() || data.bankEntries.isNotEmpty()) {
                    val (startMs, endMs) = resolvePeriodRangeMs(datePreset)
                    val rangedCash = if (datePreset == "All Time" || datePreset == "This FY") data.cashEntries else data.cashEntries.filter { it.entryDate in startMs..endMs }
                    val rangedBank = if (datePreset == "All Time" || datePreset == "This FY") data.bankEntries else data.bankEntries.filter { it.entryDate in startMs..endMs }
                    StockAndFinanceReportPdfGenerators.buildUnifiedDayBookOrAllTransactionsSpec(
                        reportId = "all_transactions",
                        title = "ALL TRANSACTIONS",
                        transactions = rangedTxns,
                        cashEntries = rangedCash,
                        bankEntries = rangedBank,
                        periodLabel = periodLabel
                    )
                } else {
                    SalesAndPartyReportPdfGenerators.buildAllTransactionsSpec(
                        transactions = rangedTxns,
                        periodLabel = periodLabel
                    )
                }
            }
            "party_wise_sales" -> SalesAndPartyReportPdfGenerators.buildPartyWiseSalesPurchaseSpec(
                transactions = rangedTxns,
                isPurchase = false,
                periodLabel = periodLabel
            )
            "party_wise_purchase" -> SalesAndPartyReportPdfGenerators.buildPartyWiseSalesPurchaseSpec(
                transactions = supplierFilteredTxns,
                isPurchase = true,
                periodLabel = periodLabel
            )
            "item_wise_sales" -> SalesAndPartyReportPdfGenerators.buildItemWiseSalesPurchaseSpec(
                transactions = rangedTxns,
                txnLines = data.txnLines,
                isPurchase = false,
                periodLabel = periodLabel
            )
            "item_wise_purchase" -> SalesAndPartyReportPdfGenerators.buildItemWiseSalesPurchaseSpec(
                transactions = supplierFilteredTxns,
                txnLines = data.txnLines,
                isPurchase = true,
                periodLabel = periodLabel
            )
            "bill_wise_profit" -> SalesAndPartyReportPdfGenerators.buildBillWiseProfitSpec(
                transactions = rangedTxns,
                periodLabel = periodLabel
            )
            "discount_report" -> SalesAndPartyReportPdfGenerators.buildDiscountReportSpec(
                transactions = rangedTxns,
                periodLabel = periodLabel
            )
            "party_statement" -> {
                val activeParties = data.parties.filter { !it.isDeleted }
                val targetParty = activeParties.firstOrNull { it.id == selectedPartyId }
                    ?: activeParties.firstOrNull()
                    ?: PartyEntity(
                        id = "none",
                        companyId = data.activeCompany?.id ?: "",
                        name = "No Party Selected",
                        partyType = "CUSTOMER",
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                val entries = data.partyLedgerEntries.filter { it.partyId == targetParty.id && !it.isDeleted }
                val aging = PartyLedgerCalculator.computeAgingBuckets(entries)
                SalesAndPartyReportPdfGenerators.buildPartyStatementSpec(
                    party = targetParty,
                    entries = entries,
                    aging = aging,
                    periodLabel = periodLabel
                )
            }
            "receivable_aging", "ageing" -> SalesAndPartyReportPdfGenerators.buildAgingReportSpec(
                parties = data.parties,
                ledgerEntries = data.partyLedgerEntries,
                isPayable = false,
                periodLabel = periodLabel
            )
            "payable_aging" -> SalesAndPartyReportPdfGenerators.buildAgingReportSpec(
                parties = data.parties,
                ledgerEntries = data.partyLedgerEntries,
                isPayable = true,
                periodLabel = periodLabel
            )
            "stock_summary" -> StockAndFinanceReportPdfGenerators.buildStockSummarySpec(
                items = filteredItems,
                metrics = stockMetrics,
                periodLabel = periodLabel,
                filtersApplied = buildItemFiltersDesc(filters),
                stockCostLayers = data.stockCostLayers,
                costingMethod = effectiveCostingMethod
            )
            "stock_valuation" -> StockAndFinanceReportPdfGenerators.buildStockValuationSpec(
                items = filteredItems,
                metrics = stockMetrics,
                periodLabel = periodLabel,
                stockCostLayers = data.stockCostLayers,
                costingMethod = effectiveCostingMethod,
                filtersApplied = buildItemFiltersDesc(filters)
            )
            "low_stock" -> StockAndFinanceReportPdfGenerators.buildLowStockSpec(
                items = filteredItems,
                periodLabel = periodLabel
            )
            "dead_stock" -> StockAndFinanceReportPdfGenerators.buildDeadStockSpec(
                items = filteredItems,
                stockLedger = data.stockLedger,
                noMovementDays = filters.deadStockDays,
                stockCostLayers = data.stockCostLayers,
                costingMethod = effectiveCostingMethod,
                periodLabel = periodLabel,
                filtersApplied = "${buildItemFiltersDesc(filters)} • Idle >= ${filters.deadStockDays}d"
            )
            "expiry_report" -> StockAndFinanceReportPdfGenerators.buildExpiryReportSpec(
                batches = data.itemBatches.filter { it.itemId in filteredItemIds || filteredItemIds.isEmpty() },
                items = filteredItems,
                horizonDays = filters.expiryHorizonDays,
                periodLabel = periodLabel,
                filtersApplied = "${buildItemFiltersDesc(filters)} • ${if (filters.expiryHorizonDays > 0) "Within ${filters.expiryHorizonDays}d" else "All Batches"}"
            )
            "item_movement_ledger" -> StockAndFinanceReportPdfGenerators.buildItemMovementLedgerSpec(
                movements = filterMovements(data.stockLedger, datePreset, filters),
                periodLabel = periodLabel
            )
            "item_wise_profit" -> StockAndFinanceReportPdfGenerators.buildItemWiseProfitSpec(
                transactions = rangedTxns,
                txnLines = if (filters.categoryName == "All" && filters.warehouseName == "All") {
                    data.txnLines
                } else {
                    data.txnLines.filter { it.itemId in filteredItemIds }
                },
                items = filteredItems,
                periodLabel = periodLabel,
                filtersApplied = "${buildItemFiltersDesc(filters)} • $datePreset"
            )
            "item_price_catalogue" -> StockAndFinanceReportPdfGenerators.buildItemPriceListSpec(
                items = filteredItems,
                periodLabel = periodLabel
            )
            "cash_book", "cashflow" -> {
                if (data.cashEntries.isNotEmpty()) {
                    val (startMs, endMs) = if (datePreset == "All Time" || datePreset == "This FY") 0L to Long.MAX_VALUE else resolvePeriodRangeMs(datePreset)
                    val summary = CashBookCalculator.computePeriodSummary(
                        allEntries = data.cashEntries,
                        periodStartMs = startMs,
                        periodEndMs = endMs
                    )
                    StockAndFinanceReportPdfGenerators.buildRealCashBookSpec(
                        summary = summary,
                        periodLabel = periodLabel,
                        filtersApplied = "Cash Book • $datePreset"
                    )
                } else {
                    StockAndFinanceReportPdfGenerators.buildCashOrBankBookSpec(
                        payments = data.payments,
                        isBank = false,
                        openingBalancePaise = 0L,
                        periodLabel = periodLabel
                    )
                }
            }
            "bank_statement" -> {
                val activeBanks = data.bankAccounts.filter { !it.isDeleted }
                val targetBank = activeBanks.firstOrNull { it.id == filters.bankAccountId }
                    ?: activeBanks.firstOrNull { it.isDefault }
                    ?: activeBanks.firstOrNull()
                if (targetBank != null) {
                    val (startMs, endMs) = if (datePreset == "All Time" || datePreset == "This FY") 0L to Long.MAX_VALUE else resolvePeriodRangeMs(datePreset)
                    val stmt = BankAccountCalculator.computeBankStatement(
                        account = targetBank,
                        allBankEntries = data.bankEntries,
                        periodStartMs = startMs,
                        periodEndMs = endMs
                    )
                    StockAndFinanceReportPdfGenerators.buildRealBankStatementSpec(
                        summary = stmt,
                        periodLabel = periodLabel,
                        filtersApplied = datePreset
                    )
                } else {
                    StockAndFinanceReportPdfGenerators.buildCashOrBankBookSpec(
                        payments = data.payments,
                        isBank = true,
                        openingBalancePaise = 0L,
                        periodLabel = periodLabel
                    )
                }
            }
            "expense_report" -> {
                val filterSummary = buildString {
                    append("Group: ${filters.expenseGroupBy}")
                    if (filters.expenseCategory != "All") append(" • Category: ${filters.expenseCategory}")
                    if (filters.expensePaymentMode != "All") append(" • Mode: ${filters.expensePaymentMode}")
                }
                Step5BReportPdfGenerators.buildGroupedExpenseReportSpec(
                    expenses = rangedExpenses,
                    groupBy = filters.expenseGroupBy,
                    periodLabel = periodLabel,
                    filtersApplied = filterSummary
                )
            }
            "expense_transactions" -> {
                val filterSummary = buildString {
                    append(if (filters.expenseCategory == "All") "All Categories" else "Category: ${filters.expenseCategory}")
                    append(" • ")
                    append(if (filters.expensePaymentMode == "All") "All Modes" else "Mode: ${filters.expensePaymentMode}")
                }
                Step5BReportPdfGenerators.buildExpenseTransactionsSpec(
                    expenses = rangedExpenses,
                    periodLabel = periodLabel,
                    filtersApplied = filterSummary
                )
            }
            "other_income_report" -> Step5BReportPdfGenerators.buildOtherIncomeReportSpec(
                incomes = rangedOtherIncomes,
                periodLabel = periodLabel,
                filtersApplied = if (filters.expensePaymentMode == "All") "All Categories • All Modes" else "Mode: ${filters.expensePaymentMode}"
            )
            "budget_vs_actual" -> Step5BReportPdfGenerators.buildBudgetVsActualSpec(
                budgets = data.budgets,
                expenses = data.expenses,
                monthKey = Step5BConstants.monthKeyFor(System.currentTimeMillis())
            )
            "loan_statement" -> {
                val targetLoan = filters.loanId?.let { id -> data.loans.firstOrNull { !it.isDeleted && it.id == id } }
                Step5BReportPdfGenerators.buildLoanStatementSpec(
                    loan = targetLoan,
                    allLoans = data.loans,
                    schedules = data.loanSchedules,
                    periodLabel = periodLabel
                )
            }
            "emi_schedule" -> {
                val targetLoan = filters.loanId?.let { id -> data.loans.firstOrNull { !it.isDeleted && it.id == id } }
                Step5BReportPdfGenerators.buildEmiScheduleSpec(
                    loan = targetLoan,
                    allLoans = data.loans,
                    schedules = data.loanSchedules
                )
            }
            "sale_by_category" -> Step7B1ReportPdfGenerators.buildSaleByCategorySpec(
                rows = BusinessReportsEngine.saleByCategory(data.transactions, data.txnLines, data.items, window),
                periodLabel = periodLabel
            )
            "sale_by_salesperson" -> Step7B1ReportPdfGenerators.buildSaleBySalespersonSpec(
                rows = BusinessReportsEngine.saleBySalesperson(data.transactions, window, filters.salesperson),
                periodLabel = periodLabel,
                salespersonFilter = filters.salesperson
            )
            "sale_returns" -> Step7B1ReportPdfGenerators.buildSaleReturnsSpec(
                transactions = rangedTxns,
                periodLabel = periodLabel
            )
            "party_wise_pnl" -> Step7B1ReportPdfGenerators.buildPartyWiseProfitAndLossSpec(
                rows = BusinessReportsEngine.partyWiseProfitAndLoss(data.transactions, window),
                periodLabel = periodLabel
            )
            "pending_orders" -> Step7B1ReportPdfGenerators.buildPendingOrdersSpec(
                transactions = rangedTxns,
                orderTypeFilter = filters.orderType,
                periodLabel = periodLabel
            )
            "delivery_challan_status" -> Step7B1ReportPdfGenerators.buildDeliveryChallanStatusSpec(
                transactions = rangedTxns,
                periodLabel = periodLabel
            )
            "top_customers" -> Step7B1ReportPdfGenerators.buildTopCustomersSpec(
                transactions = rangedTxns,
                periodLabel = periodLabel
            )
            "top_items" -> Step7B1ReportPdfGenerators.buildTopItemsSpec(
                rows = BusinessReportsEngine.saleByItem(data.transactions, data.txnLines, data.items, window, filters.categoryName),
                periodLabel = periodLabel
            )
            "slow_moving_items" -> Step7B1ReportPdfGenerators.buildSlowMovingItemsSpec(
                rows = BusinessReportsEngine.slowMovingItems(filteredItems, data.stockLedger, filters.deadStockDays),
                thresholdDays = filters.deadStockDays,
                periodLabel = periodLabel
            )
            "margin_analysis" -> {
                val rows = if (filters.marginGroupBy.equals("Category", ignoreCase = true)) {
                    BusinessReportsEngine.saleByCategory(data.transactions, data.txnLines, data.items, window)
                } else {
                    BusinessReportsEngine.saleByItem(data.transactions, data.txnLines, data.items, window, filters.categoryName)
                }
                Step7B1ReportPdfGenerators.buildMarginAnalysisSpec(
                    rows = rows,
                    groupByLabel = if (filters.marginGroupBy.equals("Category", ignoreCase = true)) "Category" else "Item",
                    periodLabel = periodLabel
                )
            }
            "month_on_month" -> Step7B1ReportPdfGenerators.buildMonthOnMonthComparisonSpec(
                rows = BusinessReportsEngine.monthOnMonthComparison(data.transactions, data.expenses, window.fyCode, data.fyStartMonth),
                fyCode = window.fyCode
            )
            "pnl" -> Step7B1ReportPdfGenerators.buildProfitAndLossSpec(
                pnl = computeProfitAndLossFor(data, datePreset, filters)
            )
            "balancesheet" -> Step7B1ReportPdfGenerators.buildBalanceSheetSpec(
                bs = computeBalanceSheetFor(data, datePreset, filters)
            )
            "trial_balance" -> Step7B1ReportPdfGenerators.buildTrialBalanceSpec(
                tb = computeTrialBalanceFor(data, datePreset, filters)
            )
            "cash_flow" -> Step7B1ReportPdfGenerators.buildCashFlowStatementSpec(
                cf = computeCashFlowFor(data, datePreset, filters)
            )
            "gstr1" -> GstAndPayrollReportPdfGenerators.buildGstr1Spec(
                transactions = rangedTxns,
                periodLabel = periodLabel
            )
            "gstr3b" -> {
                val setting = GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), data.activeCompany?.id.orEmpty(), data.activeCompany)
                val period = GstPeriodHelper.currentPeriod(setting.filingFrequency, setting.fyStartMonth).copy(
                    label = periodLabel,
                    startMs = rangeStartMs,
                    endMs = rangeEndMs
                )
                val g3b = Step7A1GstEngine.computeGstr3b(period, setting, rangedTxns, data.txnLines, data.txnTaxLines, data.txnLinks, rangedExpenses)
                Step7A1GstReportPdfGenerators.buildGstr3bFullSpec(g3b)
            }
            "hsn_summary" -> {
                val setting = GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), data.activeCompany?.id.orEmpty(), data.activeCompany)
                val period = GstPeriodHelper.currentPeriod(setting.filingFrequency, setting.fyStartMonth).copy(
                    label = periodLabel,
                    startMs = rangeStartMs,
                    endMs = rangeEndMs
                )
                val g1 = Step7A1GstEngine.computeGstr1(period, setting, rangedTxns, data.txnLines, data.txnTaxLines, data.txnLinks, data.payments)
                Step7A1GstReportPdfGenerators.buildSplitHsnSummarySpec(g1)
            }
            "sale_gst_register" -> Step7A1GstReportPdfGenerators.buildSaleGstRegisterSpec(
                transactions = rangedTxns,
                periodLabel = periodLabel
            )
            "purchase_gst_register" -> Step7A1GstReportPdfGenerators.buildPurchaseGstRegisterSpec(
                transactions = rangedTxns,
                expenses = rangedExpenses,
                periodLabel = periodLabel
            )
            "tax_rate_summary" -> Step7A1GstReportPdfGenerators.buildTaxRateWiseFromLinesSpec(
                transactions = rangedTxns,
                txnLines = data.txnLines,
                periodLabel = periodLabel
            )
            "gst_head_ledger" -> {
                val setting = GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), data.activeCompany?.id.orEmpty(), data.activeCompany)
                val period = GstPeriodHelper.currentPeriod(setting.filingFrequency, setting.fyStartMonth).copy(
                    label = periodLabel,
                    startMs = rangeStartMs,
                    endMs = rangeEndMs
                )
                val g3b = Step7A1GstEngine.computeGstr3b(period, setting, rangedTxns, data.txnLines, data.txnTaxLines, data.txnLinks, rangedExpenses)
                Step7A1GstReportPdfGenerators.buildGstHeadLedgerSpec(g3b, periodLabel)
            }
            "itc_register" -> Step7A1GstReportPdfGenerators.buildPurchaseGstRegisterSpec(
                transactions = rangedTxns,
                expenses = rangedExpenses,
                periodLabel = periodLabel,
                filterSummary = "ITC Register – Eligible & Ineligible Input Tax Credit"
            )
            "rcm_register" -> Step7A1GstReportPdfGenerators.buildReverseChargeRegisterSpec(
                transactions = rangedTxns,
                periodLabel = periodLabel
            )
            "nil_exempt_register" -> {
                val setting = GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), data.activeCompany?.id.orEmpty(), data.activeCompany)
                val period = GstPeriodHelper.currentPeriod(setting.filingFrequency, setting.fyStartMonth).copy(
                    label = periodLabel,
                    startMs = rangeStartMs,
                    endMs = rangeEndMs
                )
                val g1 = Step7A1GstEngine.computeGstr1(period, setting, rangedTxns, data.txnLines, data.txnTaxLines, data.txnLinks, data.payments)
                Step7A1GstReportPdfGenerators.buildNilExemptRegisterSpec(g1)
            }
            "documents_issued_register" -> {
                val setting = GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), data.activeCompany?.id.orEmpty(), data.activeCompany)
                val period = GstPeriodHelper.currentPeriod(setting.filingFrequency, setting.fyStartMonth).copy(
                    label = periodLabel,
                    startMs = rangeStartMs,
                    endMs = rangeEndMs
                )
                val g1 = Step7A1GstEngine.computeGstr1(period, setting, rangedTxns, data.txnLines, data.txnTaxLines, data.txnLinks, data.payments)
                Step7A1GstReportPdfGenerators.buildDocumentsIssuedSpec(g1)
            }
            "cmp08_summary" -> {
                val setting = GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), data.activeCompany?.id.orEmpty(), data.activeCompany)
                val period = GstPeriodHelper.currentPeriod(GstConstants.FREQ_QUARTERLY_QRMP, setting.fyStartMonth).copy(
                    label = periodLabel,
                    startMs = rangeStartMs,
                    endMs = rangeEndMs
                )
                val cmp08 = Step7A1GstEngine.computeCmp08(period, setting, rangedTxns)
                Step7A1GstReportPdfGenerators.buildCmp08SummarySpec(cmp08)
            }
            "gst_filing_status" -> {
                val now = System.currentTimeMillis()
                val setting = GstConstants.effectiveSetting(data.gstSettings, now, data.activeCompany?.id.orEmpty(), data.activeCompany)
                val cal = Calendar.getInstance().apply { timeInMillis = rangeStartMs.takeIf { it > 0L } ?: now }
                val fyYear = GstPeriodHelper.fyStartYearFor(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, setting.fyStartMonth)
                val allItems = GstFilingCalendarEngine.buildEnhancedCalendar(
                    fyStartYear = fyYear,
                    setting = setting,
                    dueRules = data.gstDueDates,
                    snapshots = data.gstReturnSnapshots,
                    allTransactions = data.transactions,
                    allTxnLines = data.txnLines,
                    allTxnTaxLines = data.txnTaxLines,
                    allTxnLinks = data.txnLinks,
                    allPayments = data.payments,
                    allExpenses = data.expenses,
                    nowMs = now
                )
                val filtered = allItems.filter { item ->
                    val statusOk = filters.gstComplianceStatus == "All" || item.status.equals(filters.gstComplianceStatus, ignoreCase = true)
                    val typeOk = filters.gstReturnType == "All" || item.returnType.equals(filters.gstReturnType, ignoreCase = true)
                    statusOk && typeOk
                }
                val summary = listOfNotNull(
                    filters.gstReturnType.takeIf { it != "All" }?.let { "Return: $it" },
                    filters.gstComplianceStatus.takeIf { it != "All" }?.let { "Status: $it" }
                ).joinToString(" • ")
                Step7A2GstReportPdfGenerators.buildFilingStatusReportSpec(
                    items = filtered,
                    periodLabel = GstPeriodHelper.fyLabelFor(fyYear),
                    filterSummary = summary
                )
            }
            "gst_einvoice_register" -> {
                val setting = GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), data.activeCompany?.id.orEmpty(), data.activeCompany)
                val einvMap = data.einvoiceInfos.associateBy { it.txnId }
                val eligible = rangedTxns.filter { EinvoiceEwayEngine.isEinvoiceEligible(setting.copy(eInvoiceApplicable = true), it) }
                val filtered = eligible.filter { t ->
                    val st = EinvoiceEwayEngine.resolveEinvoiceStatus(einvMap[t.id])
                    filters.gstComplianceStatus == "All" || st.equals(filters.gstComplianceStatus, ignoreCase = true)
                }
                Step7A2GstReportPdfGenerators.buildEinvoiceRegisterSpec(
                    txns = filtered,
                    einvoiceMap = einvMap,
                    periodLabel = periodLabel,
                    filterSummary = filters.gstComplianceStatus.takeIf { it != "All" }?.let { "Status: $it" }.orEmpty()
                )
            }
            "gst_eway_register" -> {
                val setting = GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), data.activeCompany?.id.orEmpty(), data.activeCompany)
                val ewayMap = data.ewayInfos.associateBy { it.txnId }
                val eligible = rangedTxns.filter { EinvoiceEwayEngine.supportsEwayBill(it) }
                val filtered = eligible.filter { t ->
                    val ew = ewayMap[t.id]
                    when (filters.gstComplianceStatus) {
                        "EWB_ADDED" -> ew?.ewayBillNo?.isNotBlank() == true
                        "REQUIRED_MISSING" -> EinvoiceEwayEngine.isEwayRequiredWarning(setting, t, ew)
                        else -> true
                    }
                }
                Step7A2GstReportPdfGenerators.buildEwayRegisterSpec(
                    txns = filtered,
                    ewayMap = ewayMap,
                    thresholdPaise = setting.ewayThresholdPaise,
                    periodLabel = periodLabel,
                    filterSummary = filters.gstComplianceStatus.takeIf { it != "All" }?.let { "Filter: $it" }.orEmpty()
                )
            }
            "gst_gstr2b_reconciliation" -> {
                val latestImp = data.gstr2bImports.firstOrNull { !it.isDeleted }
                val baseRows = if (latestImp != null) {
                    data.gstr2bRows.filter { !it.isDeleted && it.importId == latestImp.id }
                } else data.gstr2bRows.filter { !it.isDeleted }
                val filtered = baseRows.filter { r ->
                    filters.gstComplianceStatus == "All" || r.matchStatus.equals(filters.gstComplianceStatus, ignoreCase = true)
                }
                Step7A2GstReportPdfGenerators.buildGstr2bReconciliationSpec(
                    importEntity = latestImp,
                    rows = filtered,
                    periodLabel = latestImp?.periodLabel?.ifBlank { periodLabel } ?: periodLabel,
                    filterSummary = filters.gstComplianceStatus.takeIf { it != "All" }?.let { "Match: $it" }.orEmpty()
                )
            }
            "gst_gstr9_helper" -> {
                val now = System.currentTimeMillis()
                val setting = GstConstants.effectiveSetting(data.gstSettings, now, data.activeCompany?.id.orEmpty(), data.activeCompany)
                val cal = Calendar.getInstance().apply { timeInMillis = rangeStartMs.takeIf { it > 0L } ?: now }
                val fyYear = GstPeriodHelper.fyStartYearFor(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, setting.fyStartMonth)
                val g9 = Gstr9HelperEngine.computeGstr9Helper(
                    fyStartYear = fyYear,
                    setting = setting,
                    allTransactions = data.transactions,
                    allTxnLines = data.txnLines,
                    allTxnTaxLines = data.txnTaxLines,
                    allTxnLinks = data.txnLinks,
                    allPayments = data.payments,
                    allExpenses = data.expenses,
                    allSnapshots = data.gstReturnSnapshots
                )
                Step7A2GstReportPdfGenerators.buildGstr9HelperSpec(report = g9)
            }
            "gst_changes_after_filing" -> {
                val setting = GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), data.activeCompany?.id.orEmpty(), data.activeCompany)
                val filedSnaps = data.gstReturnSnapshots.filter {
                    !it.isDeleted && it.status == GstConstants.STATUS_FILED &&
                        (filters.gstReturnType == "All" || it.returnType.equals(filters.gstReturnType, ignoreCase = true))
                }
                val now = System.currentTimeMillis()
                val nowCal = Calendar.getInstance().apply { timeInMillis = now }
                val baseFy = GstPeriodHelper.fyStartYearFor(nowCal.get(Calendar.YEAR), nowCal.get(Calendar.MONTH) + 1, setting.fyStartMonth)
                val allPeriodsByKey = ((baseFy - 2)..(baseFy + 1)).flatMap { yr ->
                    GstPeriodHelper.periodsForFy(yr, GstConstants.FREQ_MONTHLY, setting.fyStartMonth) +
                        GstPeriodHelper.periodsForFy(yr, GstConstants.FREQ_QUARTERLY_QRMP, setting.fyStartMonth)
                }.associateBy { it.periodKey }
                val diffs = filedSnaps.map { snap ->
                    val snapPeriod = allPeriodsByKey[snap.periodKey]
                        ?: GstPeriodHelper.currentPeriod(setting.filingFrequency, setting.fyStartMonth).copy(
                            periodKey = snap.periodKey,
                            label = snap.periodLabel.ifBlank { snap.periodKey }
                        )
                    GstFilingCalendarEngine.detectChangesAfterFiling(
                        snapshot = snap,
                        period = snapPeriod,
                        setting = setting,
                        allTransactions = data.transactions,
                        allTxnLines = data.txnLines,
                        allTxnTaxLines = data.txnTaxLines,
                        allTxnLinks = data.txnLinks,
                        allPayments = data.payments,
                        allExpenses = data.expenses
                    )
                }
                Step7A2GstReportPdfGenerators.buildChangesAfterFilingSpec(
                    diffs = diffs,
                    periodLabel = periodLabel
                )
            }
            "itr_summary" -> GstAndPayrollReportPdfGenerators.buildCaPackSpec(
                transactions = rangedTxns,
                parties = data.parties,
                stockMetrics = stockMetrics,
                periodLabel = periodLabel
            )
            "daily_attendance" -> Step6AReportPdfGenerators.buildDailyAttendanceSpec(
                employees = data.employees,
                attendanceRecords = data.attendanceRecords,
                holidays = data.holidays,
                dateKey = Step6AConstants.toDateKey(System.currentTimeMillis()),
                departmentFilter = filters.staffDepartment,
                statusFilter = filters.staffStatus
            )
            "attendance_sheet", "payroll_sheet" -> {
                val cal = Calendar.getInstance()
                val yr = cal.get(Calendar.YEAR)
                val mo = cal.get(Calendar.MONTH) + 1
                GstAndPayrollReportPdfGenerators.buildAttendanceSheetSpec(
                    rowsInput = Step6AReportPdfGenerators.toCalendarGridRows(
                        employees = data.employees,
                        attendanceRecords = data.attendanceRecords,
                        holidays = data.holidays,
                        year = yr,
                        month1Based = mo,
                        departmentFilter = filters.staffDepartment
                    ),
                    daysInMonth = Step6AConstants.daysInMonth(yr, mo),
                    monthLabel = Step6AConstants.formatMonthLabel(yr, mo)
                )
            }
            "employee_attendance_summary" -> {
                val cal = Calendar.getInstance()
                Step6AReportPdfGenerators.buildEmployeeAttendanceSummarySpec(
                    employees = data.employees,
                    attendanceRecords = data.attendanceRecords,
                    holidays = data.holidays,
                    year = cal.get(Calendar.YEAR),
                    month1Based = cal.get(Calendar.MONTH) + 1,
                    departmentFilter = filters.staffDepartment
                )
            }
            "leave_balance" -> Step6AReportPdfGenerators.buildLeaveBalanceSpec(
                employees = data.employees,
                leaveTypes = data.leaveTypes,
                leaveBalances = data.leaveBalances,
                year = Calendar.getInstance().get(Calendar.YEAR),
                departmentFilter = filters.staffDepartment
            )
            "employee_list" -> Step6AReportPdfGenerators.buildEmployeeListSpec(
                employees = data.employees,
                departmentFilter = filters.staffDepartment,
                statusFilter = filters.staffStatus
            )
            "salary_register" -> {
                val targetMonth = filters.payrollMonthKey.ifBlank {
                    data.payrollRuns.firstOrNull { !it.isDeleted }?.monthKey
                        ?: Step6BConstants.currentMonthKey()
                }
                Step6BReportPdfGenerators.buildLiveSalaryRegisterSpec(
                    payrollLines = data.payrollLines,
                    monthKey = targetMonth,
                    departmentFilter = filters.staffDepartment
                )
            }
            "payroll_cost_summary" -> Step6BReportPdfGenerators.buildPayrollCostSummarySpec(
                payrollRuns = data.payrollRuns,
                payrollLines = data.payrollLines,
                periodLabel = periodLabel,
                departmentFilter = filters.staffDepartment
            )
            "pf_esi_pt_summary" -> {
                val targetMonth = filters.payrollMonthKey.ifBlank {
                    data.payrollRuns.firstOrNull { !it.isDeleted }?.monthKey
                        ?: Step6BConstants.currentMonthKey()
                }
                Step6BReportPdfGenerators.buildLivePfEsiPtSummarySpec(
                    payrollLines = data.payrollLines,
                    monthKey = targetMonth,
                    departmentFilter = filters.staffDepartment
                )
            }
            "advance_ledger" -> Step6BReportPdfGenerators.buildLiveAdvanceLedgerSpec(
                advances = data.advanceLoans,
                recoveries = data.advanceRecoveries,
                periodLabel = periodLabel,
                departmentFilter = filters.staffDepartment,
                employeeIdFilter = filters.payrollEmployeeId
            )
            "employee_annual_summary" -> Step6BReportPdfGenerators.buildEmployeeAnnualSummarySpec(
                employees = data.employees,
                payrollLines = data.payrollLines,
                employeeIdFilter = filters.payrollEmployeeId
            )
            "salary_payments_report" -> Step6BReportPdfGenerators.buildSalaryPaymentsReportSpec(
                payments = data.payrollPayments,
                periodLabel = periodLabel,
                monthKeyFilter = filters.payrollMonthKey
            )
            // Step 7B-2: Income-Tax Support Data Reports
            "tax_presumptive_summary" -> {
                val fy = window.fyCode
                val setting = resolveTaxSettingForFy(data, fy)
                val pnl = computeProfitAndLossFor(data, "This FY", filters.copy(selectedFyCode = fy))
                val rep = PresumptiveTaxCalculator.calculate(fy, setting, data.lawSectionMaps, data.transactions, data.payments, pnl.netProfitPaise, data.fyStartMonth)
                Step7B2TaxReportPdfGenerators.buildPresumptiveSummarySpec(rep)
            }
            "tax_depreciation_schedule" -> {
                val fy = window.fyCode
                val setting = resolveTaxSettingForFy(data, fy)
                val sched = DepreciationScheduleEngine.computeSchedule(
                    fyCode = fy,
                    blocks = data.assetBlocks,
                    assets = data.fixedAssets,
                    savedOverrides = data.depreciationEntries,
                    lawMaps = data.lawSectionMaps,
                    halfYearDaysDefault = setting.depreciationHalfYearDays,
                    useTaxDepreciationInPnl = setting.useTaxDepreciationInPnl,
                    fyStartMonth = data.fyStartMonth
                )
                Step7B2TaxReportPdfGenerators.buildDepreciationScheduleSpec(sched)
            }
            "tax_fixed_asset_register" -> {
                val fy = window.fyCode
                val ctx = TaxLawVersionResolver.resolveContext(fy)
                val sec = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_DEPRECIATION, fy, data.lawSectionMaps)
                Step7B2TaxReportPdfGenerators.buildFixedAssetRegisterSpec(ctx, data.fixedAssets, sec)
            }
            "tax_tds_receivable" -> {
                val fy = window.fyCode
                val ctx = TaxLawVersionResolver.resolveContext(fy)
                val sec = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_TDS_GENERAL, fy, data.lawSectionMaps)
                Step7B2TaxReportPdfGenerators.buildTdsLedgerSpec(ctx, Step7B2Constants.TDS_RECEIVABLE, data.tdsEntries, sec)
            }
            "tax_tds_payable" -> {
                val fy = window.fyCode
                val ctx = TaxLawVersionResolver.resolveContext(fy)
                val sec = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_TDS_GENERAL, fy, data.lawSectionMaps)
                Step7B2TaxReportPdfGenerators.buildTdsLedgerSpec(ctx, Step7B2Constants.TDS_PAYABLE, data.tdsEntries, sec)
            }
            "tax_tcs_register" -> {
                val fy = window.fyCode
                val ctx = TaxLawVersionResolver.resolveContext(fy)
                val sec = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_TCS_GENERAL, fy, data.lawSectionMaps)
                Step7B2TaxReportPdfGenerators.buildTcsLedgerSpec(ctx, data.tcsEntries, sec)
            }
            "tax_advance_tax_schedule" -> {
                val fy = window.fyCode
                val setting = resolveTaxSettingForFy(data, fy)
                val pnl = computeProfitAndLossFor(data, "This FY", filters.copy(selectedFyCode = fy))
                val bizInc = if (setting.presumptiveEnabled) {
                    PresumptiveTaxCalculator.calculate(fy, setting, data.lawSectionMaps, data.transactions, data.payments, pnl.netProfitPaise, data.fyStartMonth).presumptiveProfitPaise
                } else pnl.netProfitPaise.coerceAtLeast(0L)
                val tdsRecv = data.tdsEntries.filter { !it.isDeleted && it.fyCode == fy && it.direction == Step7B2Constants.TDS_RECEIVABLE }.sumOf { it.tdsAmountPaise }
                val tcsPaid = data.tcsEntries.filter { !it.isDeleted && it.fyCode == fy && it.direction == Step7B2Constants.TCS_PAID }.sumOf { it.tcsAmountPaise }
                val est = AdvanceTaxEstimator.calculate(
                    fyCode = fy,
                    setting = setting,
                    slabs = data.taxSlabs,
                    instalmentDates = data.taxInstalmentDates,
                    lawMaps = data.lawSectionMaps,
                    payments = data.advanceTaxPayments,
                    tdsReceivablePaise = tdsRecv,
                    tcsPaidCreditPaise = tcsPaid,
                    businessIncomePaise = bizInc
                )
                Step7B2TaxReportPdfGenerators.buildAdvanceTaxSpec(est, data.advanceTaxPayments)
            }
            "tax_other_itr_data" -> {
                val fy = window.fyCode
                val pnl = computeProfitAndLossFor(data, "This FY", filters.copy(selectedFyCode = fy))
                val other = OtherTaxDataAndGstRecoEngine.computeOtherItrData(
                    fyCode = fy,
                    openingBalances = data.openingBalances,
                    capitalEntries = data.capitalEntries,
                    advanceTaxPayments = data.advanceTaxPayments,
                    loans = data.loans,
                    loanSchedules = data.loanSchedules,
                    bankAccounts = data.bankAccounts,
                    bankEntries = data.bankEntries,
                    booksNetProfitPaise = pnl.netProfitPaise,
                    fyStartMonth = data.fyStartMonth
                )
                Step7B2TaxReportPdfGenerators.buildOtherItrDataSpec(other)
            }
            "tax_itr_data_sheet" -> {
                val fy = window.fyCode
                val setting = resolveTaxSettingForFy(data, fy)
                val sheet = com.example.core.model.ItrDataSheetEngine.compute(
                    fyCode = fy,
                    company = data.activeCompany,
                    setting = setting,
                    lawMaps = data.lawSectionMaps,
                    assetBlocks = data.assetBlocks,
                    fixedAssets = data.fixedAssets,
                    depreciationEntries = data.depreciationEntries,
                    tdsEntries = data.tdsEntries,
                    tcsEntries = data.tcsEntries,
                    advanceTaxPayments = data.advanceTaxPayments,
                    taxSlabs = data.taxSlabs,
                    taxInstalmentDates = data.taxInstalmentDates,
                    transactions = data.transactions,
                    payments = data.payments,
                    expenses = data.expenses,
                    otherIncomes = data.otherIncomes,
                    parties = data.parties,
                    items = data.items,
                    stockCostLayers = data.stockCostLayers,
                    bankAccounts = data.bankAccounts,
                    cashEntries = data.cashEntries,
                    bankEntries = data.bankEntries,
                    loans = data.loans,
                    loanSchedules = data.loanSchedules,
                    payrollLines = data.payrollLines,
                    advanceLoans = data.advanceLoans,
                    openingBalances = data.openingBalances,
                    capitalEntries = data.capitalEntries,
                    accountHeadMappings = data.accountHeadMappings,
                    gstReturnSnapshots = data.gstReturnSnapshots,
                    datasheetNotes = data.itrDatasheetNotes,
                    stockCostingMethod = data.stockCostingMethod,
                    fyStartMonth = data.fyStartMonth
                )
                com.example.core.pdf.Step7B3ItrAndCaPackPdfGenerators.buildItrDataSheetSpec(sheet)
            }
            "tax_gst_turnover_reco" -> {
                val fy = window.fyCode
                val setting = resolveTaxSettingForFy(data, fy)
                val reco = OtherTaxDataAndGstRecoEngine.computeGstTurnoverReconciliation(
                    fyCode = fy,
                    transactions = data.transactions,
                    gstSnapshots = data.gstReturnSnapshots,
                    userNotes = setting.gstRecoNotes,
                    fyStartMonth = data.fyStartMonth
                )
                Step7B2TaxReportPdfGenerators.buildGstTurnoverRecoSpec(reco)
            }
            else -> SalesAndPartyReportPdfGenerators.buildSaleReportSpec(
                transactions = rangedTxns,
                periodLabel = periodLabel
            )
        }
    }

    /**
     * Renders any report ID to a PDF file using the unified offline engine, routing specialized
     * visual layouts (Item Photo Catalogue grid, Landscape Attendance Calendar Grid, A4 Payslip)
     * to their dedicated renderers while sharing the exact same fonts, accent palette & B&W config.
     */
    fun renderReportToPdf(
        context: Context,
        reportId: String,
        data: ReportsScreenData,
        datePreset: String,
        printSettings: PdfPrintSettings,
        selectedPartyId: String? = null,
        filters: ReportFilterOptions = ReportFilterOptions()
    ): GeneratedPdfResult {
        val periodLabel = resolvePeriodLabel(datePreset)
        val monthLabel = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(Date())
        return when (reportId) {
            "item_price_catalogue" -> StockAndFinanceReportPdfGenerators.generateItemCataloguePdf(
                context = context,
                company = data.activeCompany,
                items = filterItems(data.items, filters),
                periodLabel = periodLabel,
                printSettings = printSettings
            )
            "attendance_sheet", "payroll_sheet" -> {
                val cal = Calendar.getInstance()
                val yr = cal.get(Calendar.YEAR)
                val mo = cal.get(Calendar.MONTH) + 1
                GstAndPayrollReportPdfGenerators.generateAttendanceCalendarPdf(
                    context = context,
                    company = data.activeCompany,
                    employees = Step6AReportPdfGenerators.toCalendarGridRows(
                        employees = data.employees,
                        attendanceRecords = data.attendanceRecords,
                        holidays = data.holidays,
                        year = yr,
                        month1Based = mo,
                        departmentFilter = filters.staffDepartment
                    ),
                    daysInMonth = Step6AConstants.daysInMonth(yr, mo),
                    monthLabel = Step6AConstants.formatMonthLabel(yr, mo),
                    printSettings = printSettings
                )
            }
            "payslip_sheet" -> {
                val slip = data.payslips.firstOrNull { ps ->
                    !ps.isDeleted &&
                        (filters.payrollMonthKey.isBlank() || ps.monthKey == filters.payrollMonthKey) &&
                        (filters.payrollEmployeeId.isNullOrBlank() || ps.employeeId == filters.payrollEmployeeId)
                } ?: data.payslips.firstOrNull { !it.isDeleted }

                if (slip != null) {
                    Step6BReportPdfGenerators.generatePayslipPdfFromEntity(
                        context = context,
                        company = data.activeCompany,
                        payslip = slip,
                        printSettings = printSettings
                    )
                } else {
                    GstAndPayrollReportPdfGenerators.generatePayslipPdf(
                        context = context,
                        company = data.activeCompany,
                        payslip = PayslipDocumentInput(
                            payMonthLabel = monthLabel,
                            payslipNumber = "PS-${SimpleDateFormat("yyyyMM", Locale.ENGLISH).format(Date())}-001",
                            employeeId = "—",
                            employeeName = "No Approved Payroll Run Yet",
                            role = "Run & approve monthly payroll in Staff tab",
                            workingDays = Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH),
                            presentDays = 0.0,
                            leaveDays = 0.0,
                            overtimeHours = 0.0,
                            earnings = emptyList(),
                            deductions = emptyList()
                        ),
                        printSettings = printSettings
                    )
                }
            }
            else -> {
                val spec = buildReportSpec(reportId, data, datePreset, selectedPartyId, filters)
                VanijyaReportPdfEngine.renderReportPdf(
                    context = context,
                    company = data.activeCompany,
                    spec = spec,
                    printSettings = printSettings
                )
            }
        }
    }

    private fun deriveExpenseRowsFromPayments(payments: List<PaymentEntity>): List<ExpenseReportRowInput> {
        return payments
            .filter { !it.isDeleted && it.paymentType.equals("PAYMENT_OUT", ignoreCase = true) && it.partyId.isBlank() }
            .sortedBy { it.paymentDate }
            .map { p ->
                ExpenseReportRowInput(
                    dateMs = p.paymentDate,
                    voucherNo = p.paymentNumber,
                    category = p.notes.substringBefore(":").takeIf { it.isNotBlank() } ?: "Operating Expense",
                    description = p.notes.ifBlank { p.partyName.ifBlank { "Business Expense" } },
                    paymentMode = p.primaryMode,
                    amountPaise = p.totalAmountPaise
                )
            }
    }
}
