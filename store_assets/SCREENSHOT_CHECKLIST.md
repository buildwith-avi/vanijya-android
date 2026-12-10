# Play Store Assets & Screenshot Checklist (`store_assets/SCREENSHOT_CHECKLIST.md`)

## Shipped Graphic Assets
- `store_assets/play_store_icon_512x512.png` — 512 × 512 px RGB PNG (Vanijya deep indigo-to-violet gradient `#2A1B6B -> #5B3FD9`, emerald `#0FB57F` + white `#FFFFFF` ascending V mark, gold `#F2B134` dot).
- `store_assets/feature_graphic_1024x500.png` — 1024 × 500 px RGB PNG mock showcasing the Vanijya glassmorphic brand, offline security badges, and sample dashboard card.

## Play Store Listing Metadata Rules (Policy Compliant)
- **App Title (<= 30 chars, no emojis, no ALL CAPS, no buzzwords):** `Vanijya` (7 chars) or `Vanijya: Offline GST Billing` (28 chars)
- **Short Description (<= 80 chars):** `100% offline GST billing, stock, cashbook, payroll & encrypted backups.` (71 chars)
- **Data Safety Declaration:**
  - Data collected: **None**
  - Data shared with third parties: **None**
  - Encrypted in transit: **N/A (App does not transmit data / zero INTERNET permission)**
  - Security practices: On-device SQLCipher AES-256 encryption wrapped by Android Keystore; user-controlled AES-256-GCM `.vbk` backups.

## Phone Screenshot Shot List (1080 × 1920 or 1080 × 2400 px, 16:9 / 20:9)
Capture on a clean physical Android phone (using the built-in Sample Firm `"Demo Electronics & Hardware"` so no real customer PII appears):

1. **01_dashboard_dark.png** — Glassmorphic Dashboard (Dark theme) showing Cash/Bank hero ring chart, Sales/Purchases/Expenses/Profit tiles, Stock summary, and Quick Actions.
2. **02_gst_invoice_builder.png** — Full-screen GST Invoice Builder with item lines, live CGST/SGST breakup, and sticky Grand Total bar.
3. **03_invoice_pdf_preview.png** — Zoomable A4 Classic GST Invoice PDF preview with UPI QR code, HSN summary, template switcher, and Share/Print/Save bottom bar.
4. **04_parties_ledger.png** — Parties tab (`Customers` / `Suppliers`) and Party Statement with aging buckets (`0–30`, `31–60`, `61–90`, `90+`).
5. **05_items_stock_batches.png** — Stock tab showing Weighted Avg / FIFO valuation, Low Stock & Expiring alerts, and Barcode/Catalogue actions.
6. **06_cash_bank_expenses.png** — Cash & Bank Hub with Daily Closing, Bank Accounts, Expenses, and Loan EMI schedule.
7. **07_staff_payroll.png** — Staff & Payroll screen showing Today Attendance, Employee Payslip PDF preview, and Advances.
8. **08_gst_and_ca_pack.png** — GST & Tax Hub showing GSTR-1 / GSTR-3B summaries, Dual-Act Tax Year (`1961 Act` / `2025 Act`), and Streaming CA Pack Builder.
9. **09_backup_restore_offline.png** — Settings > Data > Backup & Restore showing encrypted `.vbk` health card, Auto-backup folder schedule, and Vyapar import.
10. **10_themes_and_languages.png** — Side-by-side composite showing Light Glass, Dark Indigo, and AMOLED Black themes + Hindi (`हिन्दी`) / Bengali (`বাংলা`) UI.

## 7-inch & 10-inch Tablet Screenshots (Optional, Recommended)
- **tablet_01_navigation_rail_dashboard.png** — Expanded width (`>= 600dp`) showing adaptive `NavigationRail` + Bento Dashboard.
- **tablet_02_settings_two_pane.png** — Two-pane Settings master-detail layout (`>= 720dp`).
