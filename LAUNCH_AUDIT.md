# Vanijya Launch Clean-Up Audit (`LAUNCH_AUDIT.md`)

**Date:** 2026-12-12  
**App Identity:** `applicationId = "com.aistudio.vanijya.kxpqzm"` (auto-generated placeholder — NOT modified per project constraint; must be updated before Play Store release), `namespace = "com.example"`, `app_name = "Vanijya"`, `versionName = "1.0.0"`, `versionCode = 1`, Room schema `v19`.  
**Offline Security:** Zero `INTERNET` permission, zero analytics SDKs, zero network libraries.

This audit catalogs every place in the codebase where dummy/sample data, pre-populated rows, hardcoded placeholders, debug leftovers, stale defaults, or first-launch hazards currently exist before the user enters anything — alongside legitimate per-company reference data that must be preserved.

---

## 1. Database Callbacks, Pre-Populated Files, Seed Objects & First-Run Initialisers

| # | Location | Current Behaviour | Action |
|---|---|---|---|
| 1.1 | `app/src/main/java/com/example/core/database/DataIntegrityAndSampleEngine.kt` (`object SampleBusinessSeeder`, lines 146–503) | Ships an entire hardcoded sample firm (`vanijya_sample_demo_firm`, `"Vanijya Demo Traders (Sample)"`, fake GSTIN `27AABCV1234F1Z5`, fake address/phone/bank, 4 parties, 6 items, invoices, purchase bill, expenses, employees, party notes) in `src/main`. | **Remove** `SampleBusinessSeeder` from `src/main`. Move a test-only fixture helper into `app/src/test/` only for existing unit tests that explicitly test sample-firm isolation. |
| 1.2 | `CoreRepository.kt` (`init`, lines 156–236; `createBusinessWithDefaults`, lines 1192–1211) | On EVERY company creation and EVERY app start with an active company, `CoreRepository` automatically executes: (a) `ensureStep2MasterDataSeeded` (inserts 3 fake Pune godowns with fake managers/phones, 7 fake B2B parties with fake GSTINs/phones/balances, fake items/batches/stock ledgers); (b) `ensureStep3ADataSeeded` (inserts 4 fake tax invoices, 2 quotations, 1 sale order, 1 delivery challan, credit notes, payments, cheques, recurring templates); (c) `ensureStep5ACashBankSeeded` (inserts fake HDFC & ICICI bank accounts with ₹1,45,000 + ₹65,000 + ₹85,000 opening balances and fake cash/bank entries). | **Delete** all fake party, item, warehouse, transaction, payment, cheque, recurring template, bank account, and cash/bank entry seeding from `CoreRepository.kt`. Keep ONLY clean per-company reference defaults (units, unit conversions, bundled HSN, tax rates, expense categories, role permissions, leave types, payroll defaults with PF/ESI/PT off, GST/tax settings, account head mappings, number series) executed atomically inside ONE Room transaction on company creation. |
| 1.3 | `CoreRepository.kt` (`loadSampleBusiness` & `deleteSampleBusiness`, lines 6154–6176) + `VanijyaViewModel.kt` (lines 1392–1406) + `MainActivity.kt` (lines 498–499) + `VanijyaNavigation.kt` (lines 296–297, 1592–1593) + `SettingsScreen.kt` (lines 165–166, 1357–1363) + `SettingsDataIntegrityAndHelpSubScreens.kt` (lines 56, 86–96, 266–341) | Exposes `"Load Sample Business"` / `"Try With Sample Business"` in production Settings > Data Integrity & Sample Data. | **Remove** all sample-business actions, cards, callbacks, and `"Sample Data"` wording from production UI, ViewModel, Navigation, and Repository. Rename Settings sub-screen to `"Data Integrity & Repair"`. |
| 1.4 | `DatabaseModule.kt` / `VanijyaDatabase.kt` | No `RoomDatabase.Callback` `onCreate`/`onOpen` row inserts, no `createFromAsset`/`createFromFile` pre-populated DBs. | Verified clean. |
| 1.5 | `app/src/main/assets/` | Contains only `hsn_sac_directory.csv` (bundled Indian HSN/SAC reference directory). Zero sample JSON/CSV business files. | **Keep** `hsn_sac_directory.csv` (legitimate tax reference data). |
| 1.6 | In-UI fake fallback lists when Room returns empty: `PartiesFoundationScreen.kt` (`fallbackParties` lines 169–231 & `sampleContacts` lines 2221–2267), `ItemsFoundationScreen.kt` (`fallbackItems` lines 271–298), `SalesFoundationScreen.kt` (`localFallbackDocs` & `localFallbackPayments` lines 859–1046) | Whenever the real database is empty (i.e. brand-new user!), these three primary tabs silently render fake parties (`Mehta Kirana & Traders`, `Apex Packaging Industries`, etc.), fake items (`Royal Basmati Rice`), and fake invoices/payments! | **Delete** all fake fallback lists from `PartiesFoundationScreen`, `ItemsFoundationScreen`, and `SalesFoundationScreen`, and remove `sampleContacts` from phone-contact import. Empty Room lists MUST render clean `VanijyaEmptyState` with a clear first CTA. |

---

## 2. Default / Demo Companies & Hardcoded Users

| # | Location | Current Behaviour | Action |
|---|---|---|---|
| 2.1 | `CoreRepository.kt` (`createBusinessWithDefaults`, lines 959–960, 984–1019) | Falls back to `"Shree Ganesh Traders"`, owner name `"Business Owner"`, owner PIN `"123456"`, and automatically creates **4 hardcoded dummy staff users** (`Store Manager` PIN `222222`, `Sales Counter` PIN `333333`, `Senior Accountant` PIN `444444`, `Audit Viewer` PIN `555555`) for every new company! | **Remove** the 4 hardcoded staff users and all `"Shree Ganesh Traders"` / `"123456"` fallbacks. Require non-blank business name; create ONLY the Owner user (with user-chosen PIN if app lock is enabled, or lock disabled if skipped). |
| 2.2 | `VanijyaViewModel.kt` (`createAdditionalCompany`, line 1188) | Passes hardcoded `ownerPin = "123456"` when adding a second firm. | **Fix**: reuse the active Owner user's existing PIN hash/salt (or empty PIN if app lock is off), never hardcoding `"123456"`. |
| 2.3 | `MainActivity.kt` (line 137) | Routes based only on `!prefs.onboardingCompleted` without checking `companies.isNotEmpty()`. | **Fix**: once startup prefs & companies load, route to Dashboard ONLY when `prefs.onboardingCompleted && companies.isNotEmpty()`. If 0 companies exist, ALWAYS show Welcome/Onboarding. |

---

## 3. Hardcoded Placeholders, Fake Data & PIN Hints in Code, Strings & Previews

| # | Location | Hardcoded Content Found | Action |
|---|---|---|---|
| 3.1 | `OnboardingScreen.kt` (lines 137, 171–190, 905, 1008, 1095) | Pre-fills `businessName = "Shree Ganesh Enterprises"`, `address = "MG Road, Pune"`, `phone = "9876543210"`, `email = "accounts@ganeshtraders.in"`, `upiId = "ganeshtraders@okicici"`, `bankName = "HDFC Bank"`, `pinInput = "123456"`, `pinConfirm = "123456"`; PIN helper text lists `Manager (222222), Salesperson (333333), Accountant (444444), Viewer (555555)`. | **Replace** all initial field values with `""` (blank) and neutral field placeholders (`"Business name"`, `"10-digit mobile number"`, `"15-character GSTIN"`, `"UPI ID (optional)"`, etc.). Remove hardcoded role PIN text. |
| 3.2 | `HomeDashboardScreen.kt` (lines 311–316, 559–560, 1065, 1083, 2207, 2395) | Fallback business name `"A.K. Enterprises"`; hardcoded fake trend badges (`"12.4% vs yesterday"`, `"18.6% vs last month"`, `"+18.4%"`, `"+6.2%"`); Switch User PIN dialog lists `Manager (222222), Salesperson (333333), Accountant (444444), Viewer (555555)`. | **Replace** firm fallback with `""` / `"Your business"`, compute or hide trend badges when there is no prior-period data (never show hardcoded fake percentages!), and replace Switch User PIN helper with `"Enter a user's 6-digit PIN"`. |
| 3.3 | `VanijyaComponents.kt` (`RingChart`, lines 751 & 757) | Shows hardcoded `"55%"` Cash when `cashAmount == 0` and `bankAmount == 0`. | **Fix**: render neutral empty track and `"0%"` when total balance is ₹0 (no NaN, no fake 55%). |
| 3.4 | `Step7B1BusinessReportsAndInsightsEngine.kt` (`BusinessInsightsEngine`, lines 388–425) | Synthesizes filler insights even on an empty database. | **Fix**: when there are 0 transactions/parties/items/expenses, return empty list (or have `BusinessInsightsCard` display a clean, short getting-started tip when empty). |
| 3.5 | `VanijyaNavigation.kt` (lines 2318, 2526, 2678) | Fallback `"A.K. Enterprises"`; Help & Switch User dialogs mention `Owner 123456, Manager 222222, Sales 333333, Accountant 444444, Viewer 555555`. | **Remove** `"A.K. Enterprises"` and all hardcoded PIN values. |
| 3.6 | `SettingsComponents.kt` (line 864), `SettingsInvoiceAndTaxSubScreens.kt` (line 554), `SettingsRemainingSubScreens.kt` (line 358), `PartiesFoundationScreen.kt` (lines 1969–1970), `SalesFoundationScreen.kt` (line 5038) | Fallbacks `"Shree Ganesh Traders"`, `"Shree Ganesh Enterprises"`, `"ganeshtraders@okicici"`, `"Mehta Kirana & Traders"`. | **Replace** with neutral fallbacks (`"Your business"`, `""`, `"Walk-in Customer"`). |
| 3.7 | `TabularImportExportEngine.kt` (lines 716–730) & `Step2CalculatorsAndExporters.kt` (lines 470–477) | Downloadable CSV/XLSX import templates contain real-looking sample rows (`Deccan Hardware Traders`, `Reliance Metro Cash & Carry`, `Havells 9W LED Bulb`, `Suresh Patil`, realistic phones/GSTINs). | **Replace** with clearly neutral template format hints (e.g., `Example Customer`, `0000000000`, `Optional GSTIN`, `Example Product`). |
| 3.8 | `Validators.kt` (line 78) | GSTIN error message shows format example `27AAPFU0939F1ZV`. | **Replace** with generic structural pattern `e.g. 22AAAAA0000A1Z5 (2-digit state + 10-char PAN + 1Z + checksum)`. |
| 3.9 | `InvoicePrintSettingsSection.kt` (lines 530–712) | Uses an in-memory preview object (`id = "sample_txn"`) strictly to render a live print-layout preview inside Settings > Invoice Print Settings when the user taps "Preview layout". Uses the user's real active `CompanyEntity` header. | **Neutralise** preview customer/item strings to clearly generic placeholders (`"Preview Customer"`, `"Preview Item"`) and never write to DB. |
| 3.10 | `res/values*/strings.xml` (EN, HI, BN, GU, MR, TA, TE, KN) | Grep audit confirmed zero occurrences of `TODO`, `FIXME`, `lorem`, `dummy`, `sample`, `demo`, `Shree Ganesh`, `A.K.`, `9876543210`, or default PINs across all 8 language files. | Verified clean. |

---

## 4. Debug-Only Features, Logging & Release Hygiene

| # | Location | Current Behaviour | Action |
|---|---|---|---|
| 4.1 | `Log.d / v / i / w / e / wtf` & `println` / `printStackTrace` | Zero occurrences across `app/src/main/java`. | Verified clean. |
| 4.2 | `VanijyaApp.kt` (lines 84–98) | `StrictMode` is strictly gated inside `if (BuildConfig.DEBUG)`. | Verified clean. |
| 4.3 | `AppDiagnosticsStore.kt` | 100% on-device ring buffer (100 entries max) with regex redaction for GSTIN, PAN, Aadhaar, phone, rupee amounts, and passwords. Never transmitted. | Verified clean; ensure cleared during `Reset app`. |
| 4.4 | `KeystoreSqlCipherManager.kt` & `AutoBackupPasswordVault` | Catch all Keystore errors and silently fall back to plaintext/base64 keys in `SharedPreferences` even on real Android devices. | **Tighten**: allow JVM/Robolectric test fallback ONLY when running under Robolectric (`Build.FINGERPRINT.equals("robolectric", ignoreCase = true)`); on real devices, throw typed `VaultKeystoreException` so `StartupDbRecoveryScreen` shows a friendly recovery flow (Retry + Restore from backup) without creating a half-baked DB. |
| 4.5 | `app/build.gradle.kts` & `AndroidManifest.xml` | `applicationId = "com.aistudio.vanijya.kxpqzm"` (auto-generated placeholder; must be reported to user, NOT changed). Zero `INTERNET` permission. `MainActivity` lacks `android:launchMode="singleTop"`. `res/values-night/themes.xml` is missing (causes light splash flash on dark-theme devices). | Add `android:launchMode="singleTop"` to `MainActivity`, add `res/values-night/themes.xml` for dark splash background, and add a Gradle/test guard rejecting sample seeders or sample assets in `src/main`. |

---

## 5. First-Launch, Startup & State Persistence Issues

| # | Location | Current Issue | Action |
|---|---|---|---|
| 5.1 | `MainActivity.kt` (`onCreate`) + `VanijyaApp.kt` + `CoreRepository.kt` | Accessing `viewModel` inside `onCreate` forces Hilt to instantiate `CoreRepository` -> `VanijyaDatabase` -> `KeystoreSqlCipherManager` -> `System.loadLibrary("sqlcipher")` + Keystore + `SharedPreferences.commit()` **synchronously on the main thread**. Also `installSplashScreen()` does not call `setKeepOnScreenCondition`, and `appPrefs` starts before DataStore hydration finishes. | Initialize SQLCipher/Keystore/DataStore asynchronously on `Dispatchers.IO` via a `StartupCoordinator` state (`Initializing` -> `Ready` / `Failed`), hold `SplashScreen` briefly (`setKeepOnScreenCondition`) with a clean `"Preparing your app"` progress screen fallback if init exceeds ~400ms, and never touch SQLCipher or Keystore on the main thread. |
| 5.2 | `VanijyaViewModel.completeOnboarding` (line 1078) | Sets `_isVaultLocked.value = form.appLockEnabled` right after onboarding finishes, immediately locking the user out on the LockScreen instead of opening the Dashboard! Also lacks idempotency protection and `database.withTransaction`. | Keep `_isVaultLocked.value = false` on fresh setup completion so the user lands directly on the Dashboard; wrap all company creation writes in ONE `database.withTransaction`; add an in-flight mutex + one-time `setupOperationId` deduplication guard; disable `"Create business"` button with progress indicator on tap; persist onboarding draft + step cleanly across rotation/process death. |
| 5.3 | `CoreRepository.resetEntireApp()` (lines 5762–5888) & `ResetAppSubScreen` (lines 2400–2600) | Only clears DB tables, `vanijya_app_prefs`, and `vanijyaDataStore`. Leaves behind: DB files (`-wal`/`-shm`), app-private media/exports/PDF caches, `vanijya_vault_keystore_prefs`, `vanijya_autobackup_pw_vault`, `PinRateLimiter` prefs, `WidgetSnapshotStore` prefs, `AppDiagnosticsStore` prefs, `DraftPersistenceStore` prefs, `VanijyaNotificationCenter` prefs, `Step5BAlertsWorker` prefs, Android Keystore aliases (`vanijya_sqlcipher_master_key_v1`, `vanijya_autobackup_pw_key_v1`), WorkManager jobs, notifications, dynamic shortcuts, and persisted SAF URI permissions. Also skips typed `RESET` confirmation when lock is on. | Upgrade `resetEntireApp()` to perform a **complete factory wipe** (DB files + WAL/SHM, all `filesDir`/`cacheDir`, DataStore + all `SharedPreferences`, Android Keystore aliases, WorkManager jobs, notifications, SAF URI permissions, dynamic shortcuts, widget reset) and cleanly restart into Welcome. Require BOTH typed `RESET` confirmation and PIN/biometric verification (when lock is enabled), while keeping `"Back up before resetting"`. |
| 5.4 | Firm deletion & company-scoped state (`FirmDeleteEngine.kt`, `CoreRepository.kt`) | Recent searches, drafts, widget snapshot, and notification state should be cleared/reset cleanly when a firm is permanently deleted or switched. | Clear company-scoped drafts/caches on permanent firm delete and refresh widget snapshot on company switch. |

---

## 6. Legitimate Reference Data That MUST STAY (Per-Company on Setup)

These statutory/master reference rows contain **zero** personal or fake business data and are intentionally seeded inside the single atomic company-creation transaction:
1. **Bundled HSN/SAC directory** (`app/src/main/assets/hsn_sac_directory.csv`) — Indian GST tariff lookup table.
2. **Indian State & UT codes** (`Validators.indianStateMap`, 37 official GST state codes).
3. **Standard GST tax rate slabs** (`0%`, `5%`, `12%`, `18%`, `28%`, `Exempt`, `Nil Rated`).
4. **Default measurement units & standard conversions** (`PCS`, `BOX`, `KG`, `GM`, `LTR`, `BAG`, `DOZ`; standard conversions like `1 DOZ = 12 PCS`).
5. **Default 16 expense categories** (Rent, Electricity, Salaries, Transport, etc. via `seedDefaultExpenseCategoriesIfEmpty`).
6. **Default RBAC role-permission matrix** (`Owner`, `Manager`, `Salesperson`, `Accountant`, `Viewer` permission rules — **without** creating dummy user rows).
7. **Default leave types** (`Casual Leave`, `Sick Leave`, `Earned Leave` via `seedDefaultLeaveTypesIfEmpty`).
8. **Default payroll statutory settings** (PF, ESI, PT all **OFF** by default via `seedDefaultPayrollSettingIfEmpty`).
9. **Default GST settings & statutory due-date calendar** (`GstConstants.defaultSetting`, `Step7A2Constants.defaultDueDates`).
10. **Default account-head mappings** (`Step7B1Constants.defaultAccountHeadMappings` for P&L and Balance Sheet classification).
11. **Default Income-Tax statutory reference tables** (Law section maps for IT Act 1961 & IT Act 2025, WDV asset block depreciation rates, TDS sections & thresholds, tax slabs, advance-tax instalment dates via `Step7B2Constants`).
12. **Default document number series** (`INV`, `EST`, `SO`, `DC`, `CN`, `PUR`, `PO`, `DN`, `RCPT`, `PAY`, `EXP` starting at `1`) and active Financial Year record.

---

## 7. Part 2 Audit — Blank State Fix (Every Hardcoded `"Maharashtra"` / `"27"` / Fallback Found)

| # | Location | Current Behaviour | Action |
|---|---|---|---|
| 7.1 | `CoreEntities.kt:25-28` (`CompanyEntity`) | `stateCode = "27"`, `stateName = "Maharashtra"`, `businessType = "Retail & Wholesale"`, `gstMode = "REGULAR_GST"` | Change Kotlin property defaults to `""` (zero Room schema change; SQLite `NOT NULL` columns remain intact, existing saved rows untouched). |
| 7.2 | `Step2Entities.kt:38-39, 76-77` (`PartyEntity`, `PartyAddressEntity`) | `stateCode = "27"`, `stateName = "Maharashtra"` | Change Kotlin defaults to `""`. |
| 7.3 | `Step3AEntities.kt:54-55, 349-350` (`TxnEntity`, `RecurringTemplateEntity`) | `placeOfSupplyStateCode = "27"`, `placeOfSupplyStateName = "Maharashtra"` | Change Kotlin defaults to `""`. |
| 7.4 | `Step7A1Entities.kt:31-32` (`GstSettingEntity`) | `stateCode = "27"`, `stateName = "Maharashtra"` | Change Kotlin defaults to `""`. |
| 7.5 | `OnboardingScreen.kt:127-129, 136, 199-201, 207, 710-749` | Pre-fills `stateCode = "27"`, `stateName = "Maharashtra"`, `businessType = "Retail & Wholesale"`, `gstMode = "REGULAR_GST"`, uses non-searchable dropdown. | Start all 4 blank (`""`). Replace state dropdown with reusable searchable **`StatePickerField`** (`"Select state"` placeholder, clear `×`, required error `"Select your state"`, GSTIN auto-fill + `"State does not match GSTIN"` warning chip blocking save). Require state for GST-registered & Composition setup; gentle prompt for Non-GST. |
| 7.6 | `VanijyaViewModel.kt:1247-1250` (`createAdditionalCompany`) | Hardcodes `stateCode = "27"`, `stateName = "Maharashtra"`, `businessType = "Retail & Wholesale"`, `gstMode = "REGULAR_GST"`. | Pass blank `""` defaults (or user-picked state from Add Firm dialog). |
| 7.7 | `SettingsRemainingSubScreens.kt:365-366` (`BusinessProfileSubScreen`) | Falls back to `"27"` / `"Maharashtra"` when `activeCompany?.stateCode` is null. | Default to `""`; use **`StatePickerField`** with GSTIN auto-fill, `"State does not match GSTIN"` warning chip, and block saving GST-registered profile when state is blank or mismatched. |
| 7.8 | `GstDetailsSubScreen.kt:167-168, 238` | Keeps blank/current state without picker; placeholder shows `"27AAPFU0939F1ZV"`. | Add **`StatePickerField`**, sync GSTIN <-> state with `"State does not match GSTIN"` warning chip, block saving GST-registered profile if state blank/mismatched, replace placeholder with `"Enter 15-character GSTIN"`. |
| 7.9 | `CoreRepository.kt:2691, 3235-3238` | `.ifBlank { "27" }` and `.ifBlank { "Maharashtra" }` on recurring template & GST settings save. | Remove `"27"`/`"Maharashtra"` fallback; preserve `""` when unset. |
| 7.10 | `SalesFoundationScreen.kt:1696-1716, 1882-1896, 1982, 2196, 3700-3701, 4863-4864` | Falls back to `"Rajesh Traders"`, `"27AABCU9603R1ZM"`, `"India Gate Classic Basmati Rice"`, `supplierStateCode = "27"`, `placeOfSupplyStateCode = "27"`, `posStateName = "Maharashtra"`, quick-add party & recurring template fallback `"27"`/`"Maharashtra"`. | Remove all fake fallbacks and `"27"`/`"Maharashtra"`. If business state is blank on GST invoice, show banner **`"Set your business state to calculate GST"`** with button opening **Business Profile** and block GST save. If selected party has blank state, default POS to business state (intra-state CGST+SGST), show hint **`"Party state not set, treated as same state"`**, and allow changing POS. Cash/retail sales with no party default POS to business state once set. |
| 7.11 | `BillingComponents.kt:732, 927, 963, 1275-1341` | `posStateName` defaults to `"Maharashtra"`; POS selector sheet only lists 9 hardcoded states starting with `"27 - Maharashtra"`. | Show `"Not set"` when blank; replace 9-state chip list with full reusable **`StatePicker`** (`includeOtherTerritory = true`, `includeOtherCountry = true`). |
| 7.12 | `PartiesFoundationScreen.kt:949, 955-957, 966, 981, 985, 989, 1033, 1193, 1227-1235` | Pre-fills `stateCode = "27"`, `stateName = "Maharashtra"`, `partyType = "CUSTOMER"`, `groupName = "Wholesale Buyers"`, `creditLimit = "50000"`, `city = "Pune"`, `pincode = "411001"`, `customFieldKey = "FSSAI / Drug License"`, fake fallback phone `"9800000000"`, placeholder `"27AAPFU0939F1ZV"`, read-only state field. | Start all blank (`""`) for new parties; replace read-only state box with **`StatePickerField`** (billing + optional shipping state) with GSTIN auto-fill & mismatch warning; require explicit party type (`Customer` / `Supplier` / `Both`). |
| 7.13 | `GstCalculationEngine.kt:160-161` | Default parameters `supplierStateCode = "27"`, `placeOfSupplyStateCode = "27"`. | Change defaults to `""` (calculation math unchanged: when `supplierStateCode` is set and `placeOfSupplyStateCode` is blank, treated as intra-state). |
| 7.14 | `Step7A1GstEngine.kt:66-67, 1087, 1610, 1930`, `InvoicePrintSettingsSection.kt:619-620`, `Step2CalculatorsAndExporters.kt:503-504`, `TabularImportExportEngine.kt:945`, `Step7B3CaPackBuilder.kt:426-427`, `Step7A1GstReportPdfGenerators.kt:64`, `Step7A2GstExportAndReportEngine.kt:76, 258`, `GstAndPayrollReportPdfGenerators.kt:166` | `.ifBlank { "27" }` / `.ifBlank { "Maharashtra" }` fallbacks in GST engines, CSV/XLSX imports, and PDF generators. | Remove silent `"27"`/`"Maharashtra"` fallbacks; keep `""` (or `"-"` in PDF display cells) when unset. |
| 7.15 | **Legitimate Non-Default References (KEPT)** | `Validators.kt:41` (`IndianState("27", "Maharashtra")` in the 36-state master list + added `97 Other Territory`, `96 Other Country (Export)`), `Step7A2GstComplianceEngine.kt:65` (GSTN Group-1 statutory state list), `Step6ACalculators.kt:139` (`"Labour Day / Maharashtra Day"` Indian holiday preset). | Kept untouched (statutory/reference data). |

---

## 8. Part 2 Audit — Light Theme on First Launch & Flash-Free Startup

| # | Location | Current Issue | Action |
|---|---|---|---|
| 8.1 | `CoreRepository.kt:80, 244, 255` (`AppPreferencesState`, DataStore default) | Defaults to `ThemeMode.SYSTEM` (so phones in system Dark Mode open dark on first launch). | Change default to **`ThemeMode.LIGHT`**. Mirror every theme update, restore, and reset to synchronous `ThemePreferenceMirror` + `AppCompatDelegate.setDefaultNightMode(...)`. |
| 8.2 | `Theme.kt:190` (`VanijyaTheme`) | Default parameter `themeMode: ThemeMode = ThemeMode.SYSTEM`. Dynamic color already disabled; system bar icons already derive from `effectiveMode == ThemeMode.LIGHT`. | Change default parameter to **`ThemeMode.LIGHT`**. |
| 8.3 | `VbkDatabaseSnapshotHelper.kt:85, 145` | Backup default `ThemeMode.SYSTEM`. | Change default to **`ThemeMode.LIGHT`**; on backup restore, write restored `themeMode` to both DataStore and `ThemePreferenceMirror` + `AppCompatDelegate.setDefaultNightMode(...)`. |
| 8.4 | `VanijyaApp.kt` (`onCreate`, `finalizeHardResetAsync`) | Does not read synchronous theme mirror or set `AppCompatDelegate.setDefaultNightMode(...)` before first frame. | Read `ThemePreferenceMirror.read(this)` (default `ThemeMode.LIGHT`) early in `VanijyaApp.onCreate()` before StrictMode disk policy, call `AppCompatDelegate.setDefaultNightMode(...)` (`LIGHT -> MODE_NIGHT_NO`, `DARK/AMOLED -> MODE_NIGHT_YES`, `SYSTEM -> MODE_NIGHT_FOLLOW_SYSTEM`). Reset to `LIGHT` + `MODE_NIGHT_NO` during hard reset. |
| 8.5 | `MainActivity.kt:87-123` (`onCreate`, `Checking`/`Corrupted` states) | Calls `enableEdgeToEdge()` with default system-following bar styles, and `PreparingAppScreen` / `StartupDbRecoveryScreen` use `if (systemDark) DARK else LIGHT`, causing a **dark flash** on fresh installs when the phone is in system Dark Mode! | Read `ThemePreferenceMirror.read(application)` before `enableEdgeToEdge(...)`, configure explicit light/dark `SystemBarStyle`, and theme `Checking` & `Corrupted` screens with the mirrored theme (`LIGHT` on fresh install; user's saved theme after changing in Settings). |
| 8.6 | `res/values/themes.xml` & `res/values-night/themes.xml` | `values/themes.xml` lacked explicit `android:windowBackground` on `Theme.Vanijya`; `values-night/themes.xml` overrode `Theme.Vanijya.Splash` to dark `#0E1117` (which Android 12+ resolves *before* `Application.onCreate()` runs `AppCompatDelegate.setDefaultNightMode(MODE_NIGHT_NO)`, causing a dark splash flash on fresh installs on dark-mode phones). | Set explicit `android:windowBackground = #FAF8F4` on `Theme.Vanijya` (`values/themes.xml`) and `#0E1117` (`values-night/themes.xml`). Keep `Theme.Vanijya.Splash` light (`#FAF8F4`, `windowLightStatusBar = true`) in `values-night/themes.xml` so fresh installs on dark-mode phones show zero dark splash flash before first Compose frame. |

---

## 9. Part 2 Audit — Other Pre-Selected User-Identity / Business Choices vs Sensible Technical Defaults

### Cleared (Start Blank with Clear Placeholders)
1. **GST registration type (`gstMode`)** in `OnboardingScreen.kt` & `CompanyEntity` — no pre-selected card (`""`); user explicitly picks Regular GST, Composition, or Non-GST before continuing.
2. **Business category (`businessType`)** in `OnboardingScreen.kt` & `CompanyEntity` — starts blank (`""`) with `"Select business type"` helper prompt instead of pre-selecting `"Retail & Wholesale"`.
3. **Party type (`partyType`)**, **party group (`groupName`)**, **credit limit (`creditLimit`)**, **city**, **pincode**, **custom field key** in `PartiesFoundationScreen.kt` — start blank (`""`) for new parties instead of pre-selecting `"CUSTOMER"`, `"Wholesale Buyers"`, `"50000"`, `"Pune"`, `"411001"`, `"FSSAI / Drug License"`.
4. **Tax entity constitution (`constitution`)** and **nature of business (`natureOfBusiness`)** in `TaxDetailsSettingsScreen.kt` & `TaxSettingEntity` — for unsaved/new tax settings, display `"Select constitution"` and `"Select nature of business"` placeholders instead of silently pre-selecting `"INDIVIDUAL_PROPRIETOR"` / `"TRADING"` (while pure calculation previews safely evaluate only once chosen or clearly indicate unset).
5. **Bank account editor (`BankAccountsTab.kt`)** — already starts all fields blank (`""`); neutralise example bank placeholders (`"HDFC Current A/C"` / `"HDFC Bank"`) to generic placeholders (`"e.g. Current Account"`, `"Bank name"`).

### Kept (Sensible Technical Defaults)
- **Currency:** INR (`₹`)
- **Financial Year:** April–March (`fyStartMonth = 4`)
- **Language:** English (`en`)
- **Theme:** Light (`ThemeMode.LIGHT`)
- **Payment Mode:** Cash (default voucher payment mode)
- **Document Number Series & Prefixes:** Standard `INV`, `EST`, `SO`, `DC`, `CN`, `PUR`, `PO`, `DN`, `RCPT`, `PAY`, `EXP` starting at `1`.

