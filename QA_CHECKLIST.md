# Vanijya Manual QA & Release Checklist (`QA_CHECKLIST.md`)

Use this end-to-end checklist before publishing any production release to Google Play.

---

## 1. Fresh Install, Onboarding & Offline Guarantee

- [ ] Install release APK/AAB on a device with **Airplane Mode ON** (zero Wi-Fi, zero mobile data).
- [ ] Confirm Android App Info > Permissions lists **no Internet, Network, Storage, or Location permissions**.
- [ ] Verify Welcome screen renders in Light Glass theme even when system Dark Mode is active, with both **"Set up new business"** and **"Restore from backup"** clearly reachable on 360dp phones at 1.3× font scale.
- [ ] Complete 4-step business setup (Business Name, valid 15-char GSTIN with Mod-36 checksum, State, Financial Year Apr–Mar, 6-digit PIN + Biometric enrollment).
- [ ] Confirm Dashboard opens cleanly with zero placeholder/mock numbers and no crashes.

---

## 2. Core Billing, Parties, Stock & Accounting Flow

- [ ] **Parties**: Create 1 intra-state customer, 1 inter-state customer (different state code), and 1 GST supplier; verify Contacts import on a real device.
- [ ] **Items & Stock**: Create 3 items (18% GST, 5% GST, Exempt) with HSN codes, opening stock, and barcodes. Test CameraX live barcode scanning on a real device.
- [ ] **Purchase Bill**: Record a Purchase Bill from the supplier; verify stock increases, supplier payable increases, and ITC appears in GST Hub > GSTR-3B Table 4.
- [ ] **Intra-State Sale**: Create a Tax Invoice for the intra-state customer; verify CGST + SGST split (9% + 9%), stock decreases, customer receivable increases, and PDF preview shows crisp `₹`, Indian Lakh/Crore words, and valid UPI QR code.
- [ ] **Inter-State Sale**: Create a Tax Invoice for the inter-state customer; verify IGST (18%) instead of CGST+SGST.
- [ ] **Credit Note / Sale Return**: Create a Sale Return linked to the original invoice; verify stock restores, receivable reduces, and GSTR-1 Table 9B updates.
- [ ] **Payments & Cash/Bank**: Record Payment In (Bank) and Payment Out (Cash); verify Cash Book, Bank Statement, Party Ledger, and Reconciliation Self-Check (`Settings > Data > Data Integrity`) all show `OK`.
- [ ] **Expenses & Loans**: Add an Expense with receipt photo (Camera + Gallery Photo Picker), verify Cash/Bank deduction, budget progress bar, and P&L inclusion.
- [ ] **Draft Auto-Save**: Start a half-filled invoice, force-close the app from Recents, reopen, and verify the draft recovery prompt restores unsaved lines.

---

## 3. Staff, Attendance & Payroll

- [ ] Add 2 employees (Monthly & Daily-wage), attach masked Aadhaar/PAN/Bank details, and verify PAN/Aadhaar/Bank numbers display masked on detail & share views.
- [ ] Mark daily attendance (`Mark all present` + 1 exception + Paid Leave) and confirm Leave Balance decrements and Undo restores cleanly.
- [ ] Run Monthly Payroll -> Edit line -> Approve Run -> Mark Paid (Bank) -> verify `"Salaries and Wages"` expense & Bank outflow post atomically.
- [ ] Preview & share individual A4 Payslip PDF and bulk Payslips ZIP.

---

## 4. GST, Income-Tax Support & CA Pack

- [ ] Open GST Hub: inspect GSTR-1 (Tables 4–13, split 12-B2B & 12-B2C HSN), GSTR-3B, Tax Payable Set-Off calculator, and Pre-Export Validator.
- [ ] Export GSTR-1 JSON, GSTR-3B JSON, Excel `.xlsx`, CSV, and PDF via Share Sheet and SAF `CreateDocument`.
- [ ] Verify Law Switch in `Tax and ITR Hub`: select `FY 2025-26` (Income-tax Act, 1961 sections `44AD`, `32`, `194C`) and switch to `FY 2026-27` (Income-tax Act, 2025 `"Tax Year 2026-27"` sections `58`, `33`, `393`) — confirm terms never mix.
- [ ] Build a **CA Pack ZIP** and verify it opens cleanly in an external file manager/spreadsheet viewer with zero corrupt files.

---

## 5. Encrypted `.vbk` Backup, Wipe & Restore Parity

- [ ] Open `Settings > Data > Backup and Restore` -> create a **password-protected `.vbk` backup** to a user-chosen SAF folder.
- [ ] Verify Backup Health Card updates to `Safe`, `"Encrypted"`, exact file size, and logs the entry in Backup History.
- [ ] Configure **Auto-Backup** to a SAF folder, verify WorkManager triggers, and verify old backups rotate while leaving non-Vanijya files untouched.
- [ ] **Full Wipe & Restore Test**: Clear app storage (or install on a second device) -> tap **"Restore from backup"** on the Welcome screen -> pick the `.vbk` file -> enter password -> verify Summary Sheet counts -> complete restore -> set new 6-digit PIN -> verify **exact paisa parity** across Dashboard, Billing, Parties, Stock, Cash/Bank, Expenses, Staff, and GST.
- [ ] **Multi-Firm Restore**: From Avatar Menu > Switch Business, restore a `.vbk` as a **New Business** and verify strict isolation between both firms.

---

## 6. Security, Roles & Reliability

- [ ] **PIN Rate Limiting**: Enter 4 wrong PINs, kill and relaunch the app, confirm cooldown timer persists across restart and biometric unlock still works.
- [ ] **Screenshot Blocking**: Enable `"Block screenshots"` (or lock the app) and verify OS blocks screenshots and blurs/blacks out Android Recents preview.
- [ ] **RBAC**: Switch user from Avatar Menu to `Salesperson` and `Viewer`; verify purchase cost/profit, Settings, Backup, and restricted deletes are hidden/blocked and audit log records the active user.
- [ ] **Diagnostics**: Open `Settings > About > Diagnostics`, confirm DB version (`v18`), `quick_check: OK`, masked/sanitized logs, and one-tap Copy Diagnostics without PII.

---

## 7. Printing, Languages, Accessibility & Form Factors

- [ ] **PDF & Thermal Print**: Test A4 Classic, Compact A5, Letterhead (custom mm margins), and 58 mm / 80 mm Bluetooth ESC/POS thermal printer (confirm crisp `₹` and Hindi/Bengali glyphs).
- [ ] **Languages**: Switch between English, Hindi (`हिन्दी`), and Bengali (`বাংলা`); confirm UI labels, numerals, and PDF exports render cleanly without missing glyphs or clipped buttons.
- [ ] **Themes & Font Scaling**: Inspect Dashboard, Billing, Invoice Builder, Parties, Stock, Staff, Settings, and PDF Preview in **Light**, **Dark**, and **AMOLED** themes at **1.0×** and **1.3×** system font scale.
- [ ] **Navigation & Layouts**: Verify 3-button navigation AND gesture navigation (zero overlap on `BottomActionBar` or floating tab bar), `360dp` narrow phone, landscape orientation, and tablet two-pane / `NavigationRail` layout.
- [ ] **Hardware Edge Cases**: Test with TalkBack enabled, low-storage warning (`< 100 MB` free), low battery during backup, and mid-operation backgrounding/process death.
