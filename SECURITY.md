# Vanijya Security Audit (`SECURITY.md`)

**Audit Date:** December 2026  
**Scope:** Release manifest, runtime dependency graph, database encryption, PIN/biometric authentication, PII masking, `FileProvider` exposure, exported components, temp file hygiene, R8 hardening, and backup/restore cryptography.

---

## 1. Executive Summary

Vanijya is architected as a **100% air-gapped, offline-only Android application**. Every business record is stored inside an on-device **SQLCipher 256-bit AES** encrypted SQLite database wrapped by an **Android Keystore** AES-256-GCM master key. During Step 9C, the merged release manifest, Gradle runtime classpath, source code, `FileProvider` rules, and ProGuard/R8 configuration were audited end-to-end. Eight real hardening findings were identified and fixed, and automated build-time and unit-test gates were added so regressions fail compilation.

---

## 2. Automated Offline & Zero-Network Verification (`:app:verifyOfflineSecurity`)

The Gradle task `:app:verifyOfflineSecurity` (wired to both debug and release manifest merges) inspects:

1. **Merged Manifests** (`debug` and `release`) — fails the build if ANY of these permissions appear:
   - `android.permission.INTERNET`
   - `android.permission.ACCESS_NETWORK_STATE`
   - `android.permission.CHANGE_NETWORK_STATE`
   - `android.permission.ACCESS_WIFI_STATE`
   - `android.permission.CHANGE_WIFI_STATE`
2. **Manifest Backup & Cleartext Flags** — fails unless `android:allowBackup="false"` and `android:usesCleartextTraffic="false"` are present on `<application>`.
3. **Runtime Dependency Classpath** (`debugRuntimeClasspath` and `releaseRuntimeClasspath`) — fails if any forbidden network, cloud, analytics, telemetry, or ad library appears (`firebase`, `play-services`, `okhttp`, `retrofit`, `ktor-client`, `volley`, `sentry`, `crashlytics`, `mixpanel`, `amplitude`, `appsflyer`, `adjust`, `segment`, `admob`, `gms`).

### Verified Merged Release Manifest Permissions
Inspected directly from `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml`:

| Permission | Purpose | Scope / Safeguard |
|---|---|---|
| `android.permission.CAMERA` | Optional CameraX barcode/SKU scanning & receipt photos | Runtime-requested only when user taps Scan/Camera; `android:required="false"` |
| `android.permission.READ_CONTACTS` | Optional single-contact import in Parties | Runtime-requested only when user taps Import Contact |
| `android.permission.POST_NOTIFICATIONS` | Local offline reminders (due payments, low stock, GST due dates, payroll, backup health) | API 33+ runtime-requested; local `WorkManager` only |
| `android.permission.BLUETOOTH_CONNECT` / `BLUETOOTH_SCAN` | Optional local ESC/POS 58 mm / 80 mm thermal receipt printing | API 31+ runtime-requested; `usesPermissionFlags="neverForLocation"` |
| `android.permission.BLUETOOTH` / `BLUETOOTH_ADMIN` | Legacy Bluetooth thermal printing | `maxSdkVersion="30"` |
| `android.permission.USE_BIOMETRIC` | Optional device biometric unlock | System `BiometricPrompt` only |
| `android.permission.WAKE_LOCK` / `RECEIVE_BOOT_COMPLETED` / `FOREGROUND_SERVICE` | AndroidX `WorkManager` local scheduling for offline alerts & auto-backup | Local scheduling only; zero network constraints |
| `com.example.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Internal AndroidX `ContextCompat` non-exported broadcast protection | `protectionLevel="signature"` |

- **Network Permissions:** `0` (`INTERNET`, `ACCESS_NETWORK_STATE`, `CHANGE_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE` explicitly stripped via `tools:node="remove"`).
- **Broad Storage Permissions:** `0` (all media selection uses zero-permission Android Photo Picker `PickVisualMedia`; backups and exports use Android Storage Access Framework `OpenDocument` / `CreateDocument` / `OpenDocumentTree`).
- **Location Permissions:** `0`.

---

## 3. Audit Findings & Fixes Applied (Step 9C)

| # | Area | Finding Before Step 9C | Fix Applied | Verification |
|---|---|---|---|---|
| 1 | Manifest Permissions | `androidx.work:work-runtime-ktx` transitively merged `ACCESS_NETWORK_STATE`. | Added `tools:node="remove"` for all 5 network/Wi-Fi permissions in `AndroidManifest.xml` and enforced via `:app:verifyOfflineSecurity`. | Verified in merged release manifest & `Step9CPerformanceSecurityE2ERobolectricTest`. |
| 2 | Cleartext Traffic Flag | `<application>` did not explicitly declare `android:usesCleartextTraffic="false"`. | Set `android:usesCleartextTraffic="false"` on `<application>` and enforced in `:app:verifyOfflineSecurity`. | Verified in merged release manifest. |
| 3 | Exported WorkManager Receiver | `androidx.work.impl.diagnostics.DiagnosticsReceiver` merged with `android:exported="true"`. | Overrode to `android:exported="false"` with `tools:replace="android:exported"`. | Audited release manifest: only 3 exported components remain (Section 7). |
| 4 | `FileProvider` Exposure | `res/xml/file_paths.xml` was missing specific camera/PDF/employee/expense subpaths while needing strict isolation from `databases/`, `shared_prefs/`, and `.vbk` plaintext staging dirs. | Replaced with an explicit 12-directory least-privilege allowlist (`cache/exports`, `cache/gst_exports`, `cache/vanijya_pdfs`, `cache/backups`, `cache/camera_receipts`, `files/exports`, `files/backups`, `files/item_images`, `files/employee_photos`, `files/employee_docs`, `files/expense_receipts`, `files/supplier_bills`). | Verified zero access to `databases/`, `shared_prefs/`, `vbk_staging/`, `vbk_restore_stage/`, or `ca_pack_tmp_*`. |
| 5 | PIN KDF Iteration Count | `PinHasher` previously used 12,000 PBKDF2-HMAC-SHA256 iterations. | Upgraded new hashes to `v2:100000:<hex>` (**100,000 PBKDF2-HMAC-SHA256 iterations**, 16-byte `SecureRandom` salt, `Arrays.fill` zeroing of PIN char arrays/bytes in `finally`), keeping full backwards compatibility with legacy hashes. | Verified in `Step9CPerformanceSecurityE2ERobolectricTest.securityAudit_pinHasherV2_masking_and_fileProviderLeastPrivilege`. |
| 6 | Employee PII Masking | Employee PAN and Bank Account numbers were rendered/shared unmasked on `EmployeeDetailScreen`. | Added `StaffValidators.maskPan` (`AB***1234F`) and applied `maskBankAccount` + `maskAadhaar` (`XXXX-XXXX-1234`) across detail display and profile sharing. | Verified in unit tests (`maskAadhaar`, `maskPan`, `maskBankAccount`). |
| 7 | Recents & Lock Screen Screenshot Protection | `MainActivity` did not suppress Android Recents thumbnails while locked when `blockScreenshots` was off. | Updated `MainActivity` to enforce `WindowManager.LayoutParams.FLAG_SECURE` when `prefs.blockScreenshots` is enabled and API 33+ `setRecentsScreenshotEnabled(false)` whenever `prefs.blockScreenshots || isLocked` (keeping the live Lock Screen visible on virtual/streaming displays while protecting Recents). | Verified in `MainActivity.kt` lifecycle observer. |
| 8 | Release Logging Strip | No explicit R8 rule stripped `android.util.Log` calls in release builds. | Confirmed zero `android.util.Log` / `println` calls in `app/src/main/java/` and added `-assumenosideeffects` rules in `app/proguard-rules.pro` for defense in depth. | Verified via codebase grep + `:app:minifyReleaseWithR8`. |

---

## 4. Data-at-Rest & Backup Cryptography

1. **Live Database (`vanijya_encrypted_v1.db`)**:
   - Encrypted via **SQLCipher (`net.zetetic:sqlcipher-android`)** with 256-bit AES.
   - Database passphrase is a random 256-bit secret generated via `SecureRandom`, encrypted under a non-exportable AES-256-GCM key (`AndroidKeyStore`, `vanijya_sqlcipher_master_key_v1`), and stored only as IV + ciphertext in app-private `SharedPreferences`.
2. **Android Cloud & Device Transfer Backup Exclusion**:
   - `android:allowBackup="false"`, `android:fullBackupContent="@xml/backup_rules"`, and `android:dataExtractionRules="@xml/data_extraction_rules"` exclude all `<include>` paths (`<exclude domain="root" path="." />`, `database`, `sharedpref`, `file`, `external`).
   - `.vbk` files created explicitly by the user are the sole backup mechanism.
3. **Portable Encrypted Backup Format (`.vbk`)**:
   - Never copies the Keystore-bound SQLCipher binary directly. Instead creates a consistent logical SQLite snapshot (`VACUUM INTO`) inside a private staging directory, writes a SHA-256 checksum manifest, compresses with DEFLATE, and encrypts in streaming 64 KiB chunks using **PBKDF2-HMAC-SHA256 (100,000 iterations)** + **AES-256-GCM** with random 16-byte salt and per-chunk nonces bound to the header AAD.
   - Auto-backup password (when encrypted auto-backup is enabled) is encrypted under a separate Android Keystore AES-256-GCM key (`vanijya_autobackup_pw_key_v1`); plaintext is never displayed or logged and is zeroed after use.
4. **Temp File Cleanup**:
   - `VbkBackupEngine`, `VbkRestoreEngine`, `CaPackExporter`, and `BulkDocumentZipExporter` delete staging directories (`vbk_staging/`, `vbk_restore_stage/`, `ca_pack_tmp_*`) in `finally` blocks, and `VanijyaApp` runs a background sweep on startup to delete any orphaned staging artifacts left by an unexpected process kill.

---

## 5. Authentication, Access Control & Rate Limiting

- **App Lock**: System `BiometricPrompt` (`BIOMETRIC_STRONG | BIOMETRIC_WEAK | DEVICE_CREDENTIAL`) with 6-digit PIN fallback (`PinHasher` v2).
- **Brute-Force Protection (`PinRateLimiter`)**: Persisted exponential backoff (`0s × 3`, `15s`, `30s`, `60s`, `300s`, `900s`) surviving app restart/process kill.
- **Role-Based Access Control (RBAC)**: 5 built-in roles (`Owner`, `Manager`, `Salesperson`, `Accountant`, `Viewer`) + custom roles enforced via `LocalRolePermissions` (`RolePermissionEvaluator`) across screens, actions, purchase prices/profits, exports, settings, and backups.

---

## 6. PII Masking & Diagnostics Hygiene

- **Aadhaar**: Masked as `XXXX-XXXX-1234` everywhere in UI, exports, and profile shares.
- **PAN**: Masked as `AB***1234F` in staff profiles/shares.
- **Bank Account**: Masked to last 4 digits (`XXXX5678`) in staff displays.
- **On-Device Diagnostics (`AppDiagnosticsStore`)**: Stored locally in app-private storage, capped at 50 entries, and sanitized with regex scrubbers that redact GSTINs, PANs, Aadhaar numbers, 10-digit phone numbers, and monetary amounts before saving or copying.

---

## 7. Exported Components Audit (Merged Release Manifest)

Only **3** components have `android:exported="true"` in the merged release manifest:

1. `com.example.MainActivity` — Required `MAIN` / `LAUNCHER` activity (no untrusted external `VIEW`/URL deep-link intent filters).
2. `androidx.work.impl.background.systemjob.SystemJobService` — Protected by `android:permission="android.permission.BIND_JOB_SERVICE"`.
3. `androidx.profileinstaller.ProfileInstallReceiver` — Protected by `android:permission="android.permission.DUMP"`.

All BroadcastReceivers (`VanijyaSalesWidgetProvider`, `VanijyaQuickActionsWidgetProvider` use system `APPWIDGET_UPDATE` only; `DiagnosticsReceiver` forced to `exported="false"`) and `FileProvider` (`exported="false"`, `grantUriPermissions="true"`) are locked down.

---

## 8. Release Build & Signing Security

- **R8 Shrinking & Resource Shrinking**: `isMinifyEnabled = true` and `isShrinkResources = true` verified with `:app:minifyReleaseWithR8` (DEX reduced from `61.7 MB` debug to `11 MB` single-DEX release).
- **Zero Committed Secrets / Keystores**: Release upload keystore credentials are read strictly from CI/environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`); no production keystore or passwords exist in the repository.
