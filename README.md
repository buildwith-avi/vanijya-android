<div align="center">

<!-- Add your logo file at docs/logo.png (or remove this line) -->
<img src="docs/logo.png" alt="Vanijya logo" width="110" />

# Vanijya

### Your business, in your pocket. Fully offline.

**वाणिज्य** (*Vanijya*) means *commerce*. A premium, offline-first business management and GST billing app for Android, built for India's small businesses.

![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Material 3](https://img.shields.io/badge/Design-Material%203%20Glassmorphism-5B3FD9?style=for-the-badge)
![Offline](https://img.shields.io/badge/Data-100%25%20Offline-0FB57F?style=for-the-badge)
![Encrypted](https://img.shields.io/badge/Storage-AES--256%20Encrypted-2A1B6B?style=for-the-badge)

<!-- Replace <your-username>, <repo-name> and <workflow-file> with your own values -->
[![Build](https://github.com/<your-username>/<repo-name>/actions/workflows/<workflow-file>.yml/badge.svg)](https://github.com/<your-username>/<repo-name>/actions)

**[🌐 Live demo](https://<your-username>.github.io/vanijya-demo/)** · **[📱 Download APK](#-try-it)** · **[🎬 Walkthrough video](#-walkthrough)** · **[📂 Source code](#%EF%B8%8F-project-structure)**

</div>

---

## 📌 Overview

Vanijya is a complete business management app for shopkeepers, traders and service businesses. It handles **GST billing, inventory, customers and suppliers, staff attendance and payroll, cash book and expenses, financial reports and income-tax data**, all on the phone, with **no server, no account and no internet permission**.

The idea behind it: small businesses should not have to hand their sales and customer data to a cloud service. Vanijya stores everything in an **encrypted local database** and moves between phones through a **single encrypted backup file**.

| | |
|---|---|
| **Type** | Native Android application (portfolio project) |
| **Domain** | Small-business accounting, billing and compliance (India) |
| **Focus** | Offline-first architecture, financial correctness, premium UI |
| **Stack** | Kotlin · Jetpack Compose · Room · SQLCipher · Hilt · Coroutines |

---

## 🎬 Walkthrough

> Add a short screen recording (60 to 90 seconds) of the real app here. On GitHub you can drag an MP4 into this file's editor to upload it, then paste the link.

```text
docs/media/walkthrough.mp4
```

---

## 📱 Screenshots

> Put your screenshots in `docs/screenshots/` and update the file names.

| Dashboard (Light) | Dashboard (Dark) | Invoice builder |
|:---:|:---:|:---:|
| ![Dashboard light](docs/screenshots/dashboard-light.png) | ![Dashboard dark](docs/screenshots/dashboard-dark.png) | ![Invoice builder](docs/screenshots/invoice-builder.png) |

| Invoice PDF | Stock | Staff and payroll |
|:---:|:---:|:---:|
| ![Invoice PDF](docs/screenshots/invoice-pdf.png) | ![Stock](docs/screenshots/stock.png) | ![Staff](docs/screenshots/staff.png) |

| GST reports | Backup and restore | Settings |
|:---:|:---:|:---:|
| ![GST](docs/screenshots/gst.png) | ![Backup](docs/screenshots/backup.png) | ![Settings](docs/screenshots/settings.png) |

---

## ✨ Highlights

- 🔒 **Private by design:** no `INTERNET` permission, no analytics, no ads, no cloud account.
- 🧾 **GST-correct billing:** CGST/SGST vs IGST by place of supply, inclusive and exclusive pricing, discounts, round-off, HSN summaries and amount in words in the Indian system.
- 📦 **Real inventory:** batches, serials, expiry, godowns, stock ledger and weighted-average or FIFO valuation.
- 🧑‍💼 **Payroll built in:** attendance-driven salary, overtime, advances with automatic recovery and branded payslips.
- 📊 **Accounting and compliance:** Profit and Loss, Balance Sheet, Trial Balance, GSTR-1 and GSTR-3B data, and a one-click **CA Pack** for the accountant.
- 🧾 **Print-ready PDFs:** invoices, quotations, challans, receipts, payslips and every report, from a custom offline PDF layout engine.
- 💾 **Portable one-file backup:** encrypted `.vbk` file that restores everything on a fresh install of a new phone.
- 💎 **Premium UI:** glassmorphism design system with Light, Dark and AMOLED themes, English, Hindi and Bengali.

---

## 🚀 Features

### 🧾 Sales and Billing
- Tax Invoice, Bill of Supply, Retail Sale, Quotation, Sale Order, Delivery Challan, Proforma, Credit and Debit Notes
- One shared itemised invoice builder with live bill summary, per-line discount and GST, and automatic CGST/SGST or IGST
- One-tap conversion: Quotation → Order → Invoice → Return, with a linked trail
- Partial payments, multiple payment modes, cheque register, recurring invoices
- Professional PDF templates with logo, signature, UPI QR, bank details and thermal receipt support

### 📦 Stock and Inventory
- Items with HSN/SAC, unit conversions, barcode scanning, images and variants
- Batch, serial and expiry tracking, multiple godowns, low-stock and expiry alerts
- Stock adjustments, transfers, production entries and valuation reports

### 👥 Parties
- Customers and suppliers with GSTIN validation, credit limits and running balances
- Party ledger, PDF statements, ageing analysis and reminder templates

### 💰 Cash Book, Bank and Expenses
- Automatic day book, bank accounts, transfers, reconciliation and cheque handling
- Expense categories, receipts, budgets with alerts, recurring expenses, loans and EMI schedules

### 🧑‍💼 Staff, Attendance and Payroll
- Employee profiles, daily attendance, leave and holiday calendar
- Payroll engine with overtime, advances, recovery and payslip PDFs

### 📊 Reports and Compliance
- Financial statements, business reports and local business insights
- GSTR-1 and GSTR-3B data with validation, portal-ready JSON and Excel exports
- Income-tax support: presumptive helper, depreciation schedule, TDS and TCS ledger, advance-tax tracker
- Every report exports as PDF, Excel or CSV

### 🔐 Security and Backup
- Fingerprint or PIN unlock (switchable in Settings), auto-lock, hide amounts, screenshot blocking
- Local roles and permissions: Owner, Manager, Salesperson, Accountant, Viewer
- Encrypted backup with optional password, restore on a new phone, and "restore as a new business"

---

## 🧠 Engineering Highlights

| Challenge | Approach |
|---|---|
| **Exact money maths** | All amounts are stored as integer paise through a `Money` value class. No floating point anywhere in billing, tax or payroll. |
| **GST correctness** | A pure-Kotlin GST engine, separate from the UI, covers intra-state, inter-state, inclusive pricing, discounts, returns and round-off, with unit tests against hand-calculated cases. |
| **Books that never go out of balance** | Multi-table changes (invoice, stock, ledger, payment) are written in a single Room transaction, and editing or deleting a document reverses its old effects. A reconciliation tool checks balances against ledgers. |
| **Encrypted database that is still portable** | The live database is encrypted with SQLCipher and a Keystore-protected key. Backups export the data, re-encrypt it with a user password, and re-import it on the new phone under that phone's own key. |
| **Reliable restore** | Restores run into a temporary database, validate checksums and integrity, then swap atomically, with a safety snapshot and an ID-remapping mode for "restore as a new business". |
| **Print-quality PDFs without a server** | A custom offline PDF layout engine with percentage-width tables, repeating headers, page-break rules and bundled fonts for the rupee symbol and Hindi or Bengali text. |
| **Law that changes** | GST rates, tax slabs, thresholds and due dates are editable data with effective dates, and the app keeps the 1961 and 2025 income-tax law mappings separate by financial year. |
| **A consistent, premium UI** | A small design system (glass cards, sheets, chips, filter bars, bottom action bar) with one snackbar host, theme-safe colours and keyboard-safe sheets. |

---

## 🏗️ Architecture

```mermaid
flowchart TD
    UI["UI layer<br/>Jetpack Compose · Material 3 · Glass design system"] --> VM["Presentation<br/>ViewModels · StateFlow · MVVM"]
    VM --> UC["Domain layer<br/>Use cases · GST engine · Payroll engine · Money · Report builders"]
    UC --> REPO["Data layer<br/>Repositories"]
    REPO --> DB[("Room + SQLCipher<br/>encrypted local database")]
    REPO --> FILES["Local files<br/>images · attachments · PDFs"]
    UC --> PDF["Offline PDF engine"]
    UC --> BK["Backup and restore engine<br/>.vbk container · AES-GCM · checksums"]
    BG["WorkManager<br/>reminders · auto-backup · recurring entries"] --> REPO
    SEC["Security<br/>Keystore · BiometricPrompt · PIN"] --> UI
```

**Principles:** clean architecture with package-by-feature, a pure Kotlin domain layer, single source of truth in the database, Flow-based reactive UI, dependency injection with Hilt.

---

## 🧱 Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3, custom glassmorphism design system |
| Architecture | Clean Architecture, MVVM, package-by-feature |
| Dependency injection | Hilt |
| Database | Room (SQLite) with SQLCipher |
| Async | Kotlin Coroutines and Flow, Paging 3 |
| Security | Android Keystore, AndroidX BiometricPrompt |
| PDF | Custom offline layout engine on Android PdfDocument |
| Background work | WorkManager |
| Scanning | CameraX with on-device ML Kit, ZXing |
| Quality | JUnit, Compose UI tests, screenshot tests, GitHub Actions CI |

---

## 🗂️ Project Structure

```text
vanijya/
├── app/                  # Application entry point, navigation, DI setup
├── core/                 # Design system, database, PDF engine, backup, security, common
└── feature/              # parties, items, sales, purchases, cash, staff,
                          # payroll, gst, reports, tax, settings
```

---

## 📲 Try It

- **Live web demo:** an interactive simulation with sample data: [open the demo](https://<your-username>.github.io/vanijya-demo/)
- **Android APK:** download the latest build from the **Releases** page, or from **Actions → latest successful run → Artifacts**. Installing needs Android 8.0 or newer, and you may have to allow "Install unknown apps" for your browser or file manager.

> If a newer test build refuses to install over an older one, create a backup first (Settings → Data → Backup and Restore), uninstall, install the new APK and restore.

---

## 🛠️ Build From Source

**Requirements:** Android Studio (latest stable), JDK 17, Android SDK 26 or higher.

```bash
git clone https://github.com/<your-username>/<repo-name>.git
cd <repo-name>
./gradlew assembleDebug        # debug APK in app/build/outputs/apk/debug/
./gradlew test                 # unit tests
./gradlew connectedAndroidTest # instrumented tests (needs an emulator or phone)
```

---

## 🔒 Privacy and Security

- The app does not request the `INTERNET` permission, and a build check fails if a network or analytics dependency appears.
- The database is encrypted at rest, and sensitive fields are masked in lists.
- Backups are created only where the user chooses to save them, and are never uploaded by the app.
- Android cloud backup is disabled, because the `.vbk` file is the only backup path.

---

## 🤖 Development Approach

<!-- Edit this section so it matches how you really built the project. -->
Designed, directed and tested by **<Your Name>**. The product requirements, UX decisions, feature specifications and bug triage are mine, and the code was produced with AI-assisted development in Google AI Studio, working in small, tested steps with prompts documented in the repository history. Every module was run on a device or emulator and checked against hand-calculated examples for GST, stock and payroll.

---

## 📚 What I Learned

- Designing an **offline-first** product where the backup and restore path matters as much as the features
- Modelling **financial data safely**: integer money, atomic transactions, reversible edits and reconciliation
- Building a **document and report engine** with correct pagination and typography
- Creating a **cohesive design system** in Jetpack Compose, and chasing down real device issues such as window insets and keyboard behaviour
- Writing software around **changing regulations** by keeping rules in editable data instead of code

---

## 🗺️ Roadmap

- [x] Billing, stock, parties, cash book, payroll and reports
- [x] GST and income-tax support data
- [x] Encrypted backup and restore
- [x] Release pipeline and APK builds
- [ ] Play Store listing
- [ ] Optional cloud-free device-to-device transfer
- [ ] More regional languages

---

## ⚠️ Disclaimer

Vanijya helps prepare GST, payroll and income-tax data. It is not tax or legal advice and does not file returns. Rates, thresholds and rules change, so a qualified accountant should verify filings.

---

## 📬 Contact

**<Your Name>** · Android developer
[LinkedIn](https://linkedin.com/in/<your-handle>) · [Portfolio](https://<your-site>) · [Email](mailto:<your-email>)

## 📄 License

Add your license here (for example MIT, or "All rights reserved" if you prefer not to open the code).

---

<div align="center">

**Built with ❤️ for small businesses.**

*Vanijya: your business, in your pocket.*

</div>
**Built with ❤️ for small businesses.**

*Vanijya: your business, in your pocket.*

</div>
