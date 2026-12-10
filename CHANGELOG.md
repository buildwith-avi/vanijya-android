# Changelog (`CHANGELOG.md`)

All notable changes to **Vanijya** are documented in this file.

## [1.0.0] — 2026-12-08

### Added — Core Offline Architecture & Security
- **100% Air-Gapped Offline Design**: Zero `INTERNET`, network, broad storage, or location permissions, enforced at build time by Gradle task `:app:verifyOfflineSecurity`.
- **Encrypted SQLCipher Database (Room v1 -> v18)**: 256-bit AES encryption with an Android Keystore AES-256-GCM wrapped passphrase, non-destructive forward migrations (`MIGRATION_1_2` through `MIGRATION_17_18`), and exported Room schemas (`app/schemas/`).
- **App Lock & Multi-User RBAC**: Biometric unlock with 6-digit PIN fallback (`PinHasher` v2: 100,000 PBKDF2-HMAC-SHA256 iterations), persistent exponential-backoff `PinRateLimiter`, `FLAG_SECURE` + API 33+ Recents protection, configurable auto-lock, `"Hide amounts"` privacy mode, and 5 built-in + custom roles enforced end-to-end.
- **UI & Languages**: Frosted glass Material 3 design system in Light, Dark, and AMOLED themes, adaptive tablet `NavigationRail` / two-pane Settings, bundled offline fonts (`Plus Jakarta Sans`, `Noto Sans`, `Noto Sans Devanagari`, `Noto Sans Bengali`), and full offline support for English, Hindi, Bengali, and 5 Indian regional language packs.

### Added — Billing, Parties, Inventory & Printing
- **Complete GST Billing Suite**: Tax Invoice, Bill of Supply, Cash Sale, Quotation/Estimate, Proforma Invoice, Sale Order, Credit/Debit Notes, Sale/Purchase Returns, Purchase Bill, Purchase Order, Delivery Challan, and Payment/Expense/Cash Vouchers — all calculated in exact integer paise (`Money`).
- **Unified Offline PDF & Thermal Print Engine**: 8 customizable invoice templates (Classic, Modern, Minimal, Compact A5, Letterhead, Thermal 58 mm / 80 mm, Detailed), UPI QR codes, E-Invoice IRN/QR printing, direct Bluetooth Classic ESC/POS monochrome bitmap printing (`₹` & Devanagari safe), WhatsApp-ready PNG image sharing, and streaming monthly bulk ZIP export.
- **Parties & Inventory**: Customer/Supplier ledgers, aging, follow-up notes, multi-godown stock tracking, Weighted Average & FIFO costing, batch/expiry tracking, barcode/price label sheets (A4 24/40/65-up & 50×25 mm thermal), shareable digital product catalogues, and CameraX barcode scanning.

### Added — Cash, Bank, Expenses, Staff & Payroll
- **Cash Book, Bank Accounts & CSV Reconciliation**: Atomic double-entry cash/bank postings, bank transfers, and offline bank statement CSV matching.
- **Expenses, Other Income, Budgets & Loans**: 16 default categories, GST/ITC expense tracking, receipt photos, recurring expenses, monthly category budgets with 80%/100% alerts, and reducing/simple interest loan EMI schedules with prepayment recalculation.
- **Staff Attendance & Payroll**: Versioned salary structures, daily attendance & monthly grid, leave balances, holiday calendar, configurable PF/ESI/PT statutory payroll engine, staff advances with EMI auto-recovery, branded A4 payslips, and bulk payslip ZIPs.

### Added — GST Compliance, Financial Statements, Income-Tax Helper & CA Pack
- **GST Hub**: GSTR-1 (Tables 4–13 with split 12-B2B & 12-B2C HSN summaries), GSTR-3B, CMP-08, legal ITC set-off calculator, 15+ pre-export validation rules, filing calendar with post-filing diff detection, offline E-Invoice & E-Way Bill JSON helpers, offline GSTR-2B reconciliation, and GSTR-9 annual helper.
- **Financial Statements & Business Reports**: Profit & Loss, Balance Sheet, Trial Balance, Cash Flow Statement, FY closing & opening balances wizard, 20+ business reports, offline Business Insights, and streaming CA Pack ZIP builder.
- **Income-Tax Helper (Dual-Law 1961 / 2025 Switch)**: Automatic FY law-version resolver (`Income-tax Act, 1961` through FY 2025-26; `Income-tax Act, 2025` from FY 2026-27), Presumptive Tax helper, Fixed Asset Register & WDV/SLM depreciation schedule, TDS/TCS ledger with Form 26AS/AIS reconciliation, and Advance Tax tracker.

### Added — Encrypted `.vbk` Backup, Restore, Import & Finishing Tools
- **Portable `.vbk` Backup & Restore Engine**: Streaming PBKDF2 + AES-256-GCM encrypted SQLite snapshot archives with SHA-256 verification, fresh-install restore, multi-firm restore, scheduled SAF auto-backup with Keystore password vault, Excel/CSV import/export, and Vyapar migration importer.
- **Global Search, Widgets, Shortcuts & Reliability**: Room FTS4 global search (`CROSS JOIN` tuned to 17 ms on 20k items), Room Paging 3 billing list, 2 privacy-aware Home Widgets, 4 App Shortcuts, Business Tools calculators, Isolated Sample Firm, Data Integrity repair screen, `StartupDbRecoveryScreen`, `DraftPersistenceStore`, and PII-sanitized `Settings > About > Diagnostics`.

### Hardened — Performance, Security & Release Build (Step 9C)
- Upgraded Room to v18 (`MIGRATION_17_18`) adding 19 composite indexes and verified 11/11 `EXPLAIN QUERY PLAN` queries.
- Fixed FTS4 query planner regression (`1,428 ms -> 17 ms` on 20,000 items), empty-chart crash in `VanijyaReportPdfEngine`, and small-screen scrolling in `RestoreFromBackupGlassScreen`.
- Added ART Baseline Profile (`baseline-prof.txt` -> `11 KB`), enabled R8 + resource shrinking (`61.7 MB -> 11.0 MB` DEX), stripped WorkManager network permissions & `DiagnosticsReceiver` export, masked employee PAN/bank details, and hardened `FileProvider` to a strict 12-directory allowlist.
