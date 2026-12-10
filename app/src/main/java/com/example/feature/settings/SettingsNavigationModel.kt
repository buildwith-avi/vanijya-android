package com.example.feature.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.ui.graphics.vector.ImageVector

enum class SettingsDestination(val routeId: String, val title: String, val parent: SettingsDestination? = null) {
    // General
    APPEARANCE("settings_appearance", "Appearance"),
    LANGUAGE("settings_language", "Language"),
    NUMBERS_FORMAT("settings_numbers_format", "Numbers and format"),
    NOTIFICATIONS("settings_notifications", "Notifications"),

    // Business
    BUSINESS_PROFILE("settings_business_profile", "Business profile"),
    GST_DETAILS("settings_gst_details", "GST details"),
    TAX_DETAILS("settings_tax_details", "Tax details"),
    FIRMS("settings_firms", "Firms"),

    // Billing
    INVOICE_PRINT_HUB("settings_invoice_print", "Invoice and print"),
    INVOICE_NUMBERING("settings_invoice_numbering", "Numbering", parent = INVOICE_PRINT_HUB),
    INVOICE_TEMPLATES_COLORS("settings_invoice_templates_colors", "Templates and colours", parent = INVOICE_PRINT_HUB),
    INVOICE_COLUMNS("settings_invoice_columns", "Columns to show on invoice", parent = INVOICE_PRINT_HUB),
    INVOICE_TERMS_FOOTER("settings_invoice_terms_footer", "Terms, notes and footer", parent = INVOICE_PRINT_HUB),
    INVOICE_SIGNATURE_LOGO_QR("settings_invoice_signature_logo_qr", "Signature, logo and QR", parent = INVOICE_PRINT_HUB),
    INVOICE_COPIES_PAPER("settings_invoice_copies_paper", "Copies and paper size", parent = INVOICE_PRINT_HUB),
    INVOICE_THERMAL_PRINTER("settings_invoice_thermal_printer", "Thermal Bluetooth printer", parent = INVOICE_PRINT_HUB),
    TAX_RATES("settings_tax_rates", "Tax rates"),
    PAYMENT_MODES_BANK("settings_payment_modes_bank", "Payment modes and bank accounts"),
    UNITS("settings_units", "Units"),
    EXPENSE_CATEGORIES("settings_expense_categories", "Expense categories"),
    BUDGETS("settings_budgets", "Budgets"),

    // Stock
    STOCK_SETTINGS("settings_stock_settings", "Stock settings"),
    COSTING_METHOD("settings_costing_method", "Costing method"),

    // Staff
    ROLES_USERS("settings_roles_users", "Roles and users"),
    HOLIDAYS("settings_holidays", "Holidays"),
    PAYROLL_SETTINGS("settings_payroll_settings", "Payroll settings"),

    // Security
    APP_LOCK("settings_app_lock", "App lock"),
    PRIVACY("settings_privacy", "Privacy"),

    // Data & About
    OPENING_BALANCES("settings_opening_balances", "Opening balances"),
    CLOSE_FINANCIAL_YEAR("settings_close_financial_year", "Close financial year"),
    ACCOUNT_HEAD_MAPPINGS("settings_account_head_mappings", "Account head mappings"),
    BACKUP_RESTORE("settings_backup_restore", "Backup and Restore"),
    DATA_INTEGRITY("settings_data_integrity", "Data integrity and sample data"),
    RESET_APP("settings_reset_app", "Reset app"),
    HELP_CENTRE("settings_help_centre", "Offline help centre"),
    DIAGNOSTICS("settings_diagnostics", "Diagnostics"),
    ABOUT("settings_about", "About")
}

data class SettingsSearchEntry(
    val id: String,
    val title: String,
    val breadcrumb: String,
    val keywords: String,
    val icon: ImageVector,
    val destination: SettingsDestination,
    val highlightKey: String
)

object SettingsSearchCatalog {
    val entries: List<SettingsSearchEntry> = listOf(
        // General
        SettingsSearchEntry(
            id = "search_appearance",
            title = "Appearance & Theme",
            breadcrumb = "General › Appearance",
            keywords = "theme dark light amoled system appearance colour mode",
            icon = Icons.Default.Palette,
            destination = SettingsDestination.APPEARANCE,
            highlightKey = "theme_mode"
        ),
        SettingsSearchEntry(
            id = "search_reduce_glass",
            title = "Reduce glass effects",
            breadcrumb = "General › Appearance",
            keywords = "reduce glass blur transparency performance battery contrast readability",
            icon = Icons.Default.Palette,
            destination = SettingsDestination.APPEARANCE,
            highlightKey = "reduce_glass_effects"
        ),
        SettingsSearchEntry(
            id = "search_language",
            title = "App Language",
            breadcrumb = "General › Language",
            keywords = "language english hindi bengali bangla devanagari gujarati marathi tamil telugu kannada locale bhasha",
            icon = Icons.Default.Language,
            destination = SettingsDestination.LANGUAGE,
            highlightKey = "app_language"
        ),
        SettingsSearchEntry(
            id = "search_rounding",
            title = "Rounding Mode",
            breadcrumb = "General › Numbers and format",
            keywords = "rounding nearest up down rupee paise decimal format",
            icon = Icons.Default.Numbers,
            destination = SettingsDestination.NUMBERS_FORMAT,
            highlightKey = "rounding_mode"
        ),
        SettingsSearchEntry(
            id = "search_decimals",
            title = "Decimal Places & Date Format",
            breadcrumb = "General › Numbers and format",
            keywords = "decimal places date format lakh crore grouping indian numbers",
            icon = Icons.Default.Numbers,
            destination = SettingsDestination.NUMBERS_FORMAT,
            highlightKey = "decimal_places"
        ),
        SettingsSearchEntry(
            id = "search_notifications",
            title = "Notification channels & reminders",
            breadcrumb = "General › Notifications",
            keywords = "notifications alerts reminders channels due payments stock expiry gst tax payroll backup recurring",
            icon = Icons.Default.Notifications,
            destination = SettingsDestination.NOTIFICATIONS,
            highlightKey = "notifications_channels"
        ),
        SettingsSearchEntry(
            id = "search_quiet_hours",
            title = "Quiet hours (Mute night alerts)",
            breadcrumb = "General › Notifications",
            keywords = "quiet hours mute silence night dnd notification schedule",
            icon = Icons.Default.NotificationsOff,
            destination = SettingsDestination.NOTIFICATIONS,
            highlightKey = "notifications_quiet_hours"
        ),

        // Business
        SettingsSearchEntry(
            id = "search_business_profile",
            title = "Business Profile & GSTIN",
            breadcrumb = "Business › Business profile",
            keywords = "business name trade legal owner card share gstin pan state address phone email logo",
            icon = Icons.Default.Business,
            destination = SettingsDestination.BUSINESS_PROFILE,
            highlightKey = "business_identity"
        ),
        SettingsSearchEntry(
            id = "search_gst_details",
            title = "GST details & filing settings",
            breadcrumb = "Business › GST details",
            keywords = "gst gstin regular composition qrmp monthly quarterly hsn digits b2cl threshold rcm reverse charge due dates set off schema version",
            icon = Icons.Default.Percent,
            destination = SettingsDestination.GST_DETAILS,
            highlightKey = "gst_details"
        ),
        SettingsSearchEntry(
            id = "search_tax_details",
            title = "Tax details & income-tax rules",
            breadcrumb = "Business › Tax details",
            keywords = "pan income tax itr regime new old presumptive 44ad 44ada 44ae section 58 depreciation asset blocks tds tcs advance tax slabs 1961 2025 act tax year",
            icon = Icons.Default.AccountBalance,
            destination = SettingsDestination.TAX_DETAILS,
            highlightKey = "tax_details"
        ),
        SettingsSearchEntry(
            id = "search_firms",
            title = "Firms / Multi-Company",
            breadcrumb = "Business › Firms",
            keywords = "firms companies switch company add business multi company",
            icon = Icons.Default.Storefront,
            destination = SettingsDestination.FIRMS,
            highlightKey = "firms_list"
        ),

        // Billing - Invoice & Print
        SettingsSearchEntry(
            id = "search_invoice_print",
            title = "Invoice and print",
            breadcrumb = "Billing › Invoice and print",
            keywords = "invoice print pdf bill settings template",
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            destination = SettingsDestination.INVOICE_PRINT_HUB,
            highlightKey = "invoice_print_hub"
        ),
        SettingsSearchEntry(
            id = "search_numbering",
            title = "Invoice Numbering & Prefix",
            breadcrumb = "Billing › Invoice and print › Numbering",
            keywords = "prefix starting number sequence financial year fy numbering series bill number",
            icon = Icons.Default.FormatListNumbered,
            destination = SettingsDestination.INVOICE_NUMBERING,
            highlightKey = "invoice_prefix"
        ),
        SettingsSearchEntry(
            id = "search_templates_colors",
            title = "Invoice Templates & Accent Colour",
            breadcrumb = "Billing › Invoice and print › Templates and colours",
            keywords = "template colour color indigo emerald navy maroon teal charcoal thermal classic modern minimal a5 letterhead black white print",
            icon = Icons.Default.ColorLens,
            destination = SettingsDestination.INVOICE_TEMPLATES_COLORS,
            highlightKey = "invoice_color"
        ),
        SettingsSearchEntry(
            id = "search_columns",
            title = "Columns to show on invoice",
            breadcrumb = "Billing › Invoice and print › Columns",
            keywords = "columns hsn sac discount unit gst amount serial batch challan hide prices",
            icon = Icons.Default.ViewColumn,
            destination = SettingsDestination.INVOICE_COLUMNS,
            highlightKey = "col_hsn"
        ),
        SettingsSearchEntry(
            id = "search_terms_footer",
            title = "Terms, notes and footer",
            breadcrumb = "Billing › Invoice and print › Terms, notes and footer",
            keywords = "terms conditions notes footer message generated by vanijya",
            icon = Icons.Default.Description,
            destination = SettingsDestination.INVOICE_TERMS_FOOTER,
            highlightKey = "terms_text"
        ),
        SettingsSearchEntry(
            id = "search_sig_logo_qr",
            title = "Signature, logo and QR",
            breadcrumb = "Billing › Invoice and print › Signature, logo and QR",
            keywords = "signature logo qr upi code bank details authorised signatory",
            icon = Icons.Default.Draw,
            destination = SettingsDestination.INVOICE_SIGNATURE_LOGO_QR,
            highlightKey = "toggle_logo"
        ),
        SettingsSearchEntry(
            id = "search_copies_paper",
            title = "Copies, paper size & letterhead",
            breadcrumb = "Billing › Invoice and print › Copies and paper size",
            keywords = "paper size a4 a5 letter font size copies original duplicate triplicate pdf language hindi letterhead margins share image",
            icon = Icons.Default.Print,
            destination = SettingsDestination.INVOICE_COPIES_PAPER,
            highlightKey = "paper_size"
        ),
        SettingsSearchEntry(
            id = "search_thermal_printer",
            title = "Thermal Bluetooth printer (58mm / 80mm)",
            breadcrumb = "Billing › Invoice and print › Thermal Bluetooth printer",
            keywords = "thermal bluetooth printer esc pos 58mm 80mm receipt pair test print default printer",
            icon = Icons.Default.Print,
            destination = SettingsDestination.INVOICE_THERMAL_PRINTER,
            highlightKey = "thermal_printer"
        ),

        // Billing - Tax Rates, Payment Modes, Units
        SettingsSearchEntry(
            id = "search_tax_rates",
            title = "Tax rates (GST Slabs & Cess)",
            breadcrumb = "Billing › Tax rates",
            keywords = "tax rates gst slab cgst sgst igst cess 0% 5% 12% 18% 28% 40% add rate default tax",
            icon = Icons.Default.Percent,
            destination = SettingsDestination.TAX_RATES,
            highlightKey = "tax_rates_list"
        ),
        SettingsSearchEntry(
            id = "search_payment_bank",
            title = "Payment modes and bank accounts",
            breadcrumb = "Billing › Payment modes and bank accounts",
            keywords = "payment mode bank account ifsc upi id cash cheque transfer",
            icon = Icons.Default.AccountBalance,
            destination = SettingsDestination.PAYMENT_MODES_BANK,
            highlightKey = "bank_upi"
        ),
        SettingsSearchEntry(
            id = "search_units",
            title = "Units & Conversions",
            breadcrumb = "Billing › Units",
            keywords = "units pcs kg box ltr bag mtr doz uqc conversion secondary unit",
            icon = Icons.Default.Straighten,
            destination = SettingsDestination.UNITS,
            highlightKey = "units_list"
        ),
        SettingsSearchEntry(
            id = "search_expense_categories",
            title = "Expense categories",
            breadcrumb = "Billing › Expense categories",
            keywords = "expense categories rent electricity fuel salaries wages icons colours custom category",
            icon = Icons.Default.Category,
            destination = SettingsDestination.EXPENSE_CATEGORIES,
            highlightKey = "expense_categories_list"
        ),
        SettingsSearchEntry(
            id = "search_budgets",
            title = "Monthly Budgets",
            breadcrumb = "Billing › Budgets",
            keywords = "budgets monthly limit expense alert 80% 100% spend cap",
            icon = Icons.Default.Savings,
            destination = SettingsDestination.BUDGETS,
            highlightKey = "budgets_list"
        ),

        // Stock
        SettingsSearchEntry(
            id = "search_stock_settings",
            title = "Stock settings",
            breadcrumb = "Stock › Stock settings",
            keywords = "stock settings low stock alert batch expiry godown warehouse negative stock",
            icon = Icons.Default.Inventory2,
            destination = SettingsDestination.STOCK_SETTINGS,
            highlightKey = "stock_overview"
        ),
        SettingsSearchEntry(
            id = "search_costing_method",
            title = "Stock Costing Method (Avg / FIFO)",
            breadcrumb = "Stock › Costing method",
            keywords = "costing method valuation fifo weighted average cogs inventory value",
            icon = Icons.Default.Calculate,
            destination = SettingsDestination.COSTING_METHOD,
            highlightKey = "costing_method"
        ),

        // Staff
        SettingsSearchEntry(
            id = "search_roles_users",
            title = "Roles and users",
            breadcrumb = "Staff › Roles and users",
            keywords = "users roles permissions rbac owner manager salesperson accountant viewer add user",
            icon = Icons.Default.AdminPanelSettings,
            destination = SettingsDestination.ROLES_USERS,
            highlightKey = "users_list"
        ),
        SettingsSearchEntry(
            id = "search_holidays",
            title = "Holiday Calendar",
            breadcrumb = "Staff › Holidays",
            keywords = "holidays calendar public national diwali independence republic day off attendance",
            icon = Icons.Default.CalendarMonth,
            destination = SettingsDestination.HOLIDAYS,
            highlightKey = "holidays_calendar"
        ),
        SettingsSearchEntry(
            id = "search_payroll_settings",
            title = "Payroll settings",
            breadcrumb = "Staff › Payroll settings",
            keywords = "payroll salary pf esi overtime attendance staff pay cycle",
            icon = Icons.Default.Badge,
            destination = SettingsDestination.PAYROLL_SETTINGS,
            highlightKey = "payroll_overview"
        ),

        // Security
        SettingsSearchEntry(
            id = "search_app_lock",
            title = "App lock, PIN & Biometric",
            breadcrumb = "Security › App lock",
            keywords = "app lock pin change pin fingerprint biometric auto lock timeout security",
            icon = Icons.Default.Lock,
            destination = SettingsDestination.APP_LOCK,
            highlightKey = "app_lock_pin"
        ),
        SettingsSearchEntry(
            id = "search_privacy",
            title = "Privacy (Hide Amounts & Screenshots)",
            breadcrumb = "Security › Privacy",
            keywords = "privacy hide amounts mask screenshots flag_secure screen recording",
            icon = Icons.Default.Security,
            destination = SettingsDestination.PRIVACY,
            highlightKey = "privacy_hide_amounts"
        ),
        SettingsSearchEntry(
            id = "search_hide_widgets_on_lock",
            title = "Hide home-screen widgets when locked",
            breadcrumb = "Security › Privacy",
            keywords = "widgets home screen hide lock privacy sales cash redacted",
            icon = Icons.Default.Security,
            destination = SettingsDestination.PRIVACY,
            highlightKey = "privacy_hide_widgets_on_lock"
        ),

        // Data
        SettingsSearchEntry(
            id = "search_opening_balances",
            title = "Opening balances",
            breadcrumb = "Data › Opening balances",
            keywords = "opening balance cash bank stock debtors creditors loans fixed assets depreciation capital balance sheet difference",
            icon = Icons.Default.AccountBalance,
            destination = SettingsDestination.OPENING_BALANCES,
            highlightKey = "opening_balances"
        ),
        SettingsSearchEntry(
            id = "search_close_fy",
            title = "Close financial year",
            breadcrumb = "Data › Close financial year",
            keywords = "close financial year fy year end carry forward lock unlock snapshot",
            icon = Icons.Default.CalendarMonth,
            destination = SettingsDestination.CLOSE_FINANCIAL_YEAR,
            highlightKey = "close_fy"
        ),
        SettingsSearchEntry(
            id = "search_account_heads",
            title = "Account head mappings",
            breadcrumb = "Data › Account head mappings",
            keywords = "account head mapping direct indirect expense trading pnl debtors creditors",
            icon = Icons.Default.Category,
            destination = SettingsDestination.ACCOUNT_HEAD_MAPPINGS,
            highlightKey = "account_heads"
        ),
        SettingsSearchEntry(
            id = "search_backup_restore",
            title = "Backup, Restore & Reconciliation",
            breadcrumb = "Data › Backup and Restore",
            keywords = "backup restore vbk export encrypted reconciliation self check mismatch ledger fix",
            icon = Icons.Default.Backup,
            destination = SettingsDestination.BACKUP_RESTORE,
            highlightKey = "backup_vbk"
        ),
        SettingsSearchEntry(
            id = "search_reconciliation",
            title = "Reconciliation Self-Check",
            breadcrumb = "Data › Backup and Restore",
            keywords = "reconciliation check mismatch party balance stock ledger audit fix",
            icon = Icons.Default.FactCheck,
            destination = SettingsDestination.BACKUP_RESTORE,
            highlightKey = "reconciliation_check"
        ),
        SettingsSearchEntry(
            id = "search_data_integrity",
            title = "Data integrity, repair & sample business",
            breadcrumb = "Data › Data integrity and sample data",
            keywords = "integrity repair sqlite fts index optimize rebuild sample demo business check mismatch orphan",
            icon = Icons.Default.FactCheck,
            destination = SettingsDestination.DATA_INTEGRITY,
            highlightKey = "data_integrity_check"
        ),
        SettingsSearchEntry(
            id = "search_reset_app",
            title = "Reset app (Factory Wipe)",
            breadcrumb = "Data › Reset app",
            keywords = "reset app wipe delete data factory clear database",
            icon = Icons.Default.DeleteForever,
            destination = SettingsDestination.RESET_APP,
            highlightKey = "reset_app_action"
        ),

        // About
        SettingsSearchEntry(
            id = "search_help_centre",
            title = "Offline help centre & guides",
            breadcrumb = "About › Offline help centre",
            keywords = "help guide faq tutorial how to gst invoice backup restore pin payroll barcode catalogue",
            icon = Icons.Default.Info,
            destination = SettingsDestination.HELP_CENTRE,
            highlightKey = "help_centre"
        ),
        SettingsSearchEntry(
            id = "search_diagnostics",
            title = "Diagnostics & Error Log",
            breadcrumb = "About › Diagnostics",
            keywords = "diagnostics error log crash storage battery hardware copy debug troubleshooting",
            icon = Icons.Default.Info,
            destination = SettingsDestination.DIAGNOSTICS,
            highlightKey = "diagnostics_log"
        ),
        SettingsSearchEntry(
            id = "search_about",
            title = "About Vanijya",
            breadcrumb = "About",
            keywords = "about version offline sqlcipher keystore privacy build",
            icon = Icons.Default.Info,
            destination = SettingsDestination.ABOUT,
            highlightKey = "about_offline"
        )
    )

    fun search(query: String): List<SettingsSearchEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        return entries.filter { entry ->
            val haystack = "${entry.title} ${entry.breadcrumb} ${entry.keywords}".lowercase()
            tokens.all { tok -> haystack.contains(tok) }
        }
    }
}
