# Vanijya Privacy Policy (`PRIVACY.md`)

**Effective Date:** December 2026  
**Architecture:** 100% Air-Gapped Local Storage

## 1. Data Never Leaves Your Device

Vanijya is engineered from the ground up as a **100% offline-first** Android application:

- **Zero Network Access**: Vanijya does **not** request `android.permission.INTERNET`, `ACCESS_NETWORK_STATE`, `CHANGE_NETWORK_STATE`, `ACCESS_WIFI_STATE`, or `CHANGE_WIFI_STATE` (all explicitly stripped from merged manifests and enforced at build time by `:app:verifyOfflineSecurity`). The application is technically incapable of opening network sockets or transmitting data over Wi-Fi or mobile data.
- **No Cloud Servers or Third-Party SDKs**: There are no Firebase services, no Google Analytics, no crash-reporting beacons, no advertising SDKs, and no external AI/LLM API calls.

## 2. On-Device Encryption at Rest & Screen Privacy

- All business profiles, customer/supplier ledgers, invoices, inventory records, GST returns, and staff payroll records are stored inside an on-device **SQLCipher 256-bit AES encrypted database** (`vanijya_encrypted_v1.db`).
- The encryption passphrase is protected by a hardware-backed master key generated inside the **Android Keystore** (`AndroidKeyStore`) and never leaves the device's secure enclave.
- Android automatic cloud backup and device-to-device transfer are explicitly disabled (`android:allowBackup="false"` with full exclusion rules) so unencrypted copies are never uploaded by the OS.
- Sensitive identifiers (Aadhaar, PAN, staff bank accounts) are masked in UI displays and shared summaries, and `FLAG_SECURE` + Recents screenshot blocking protect sensitive screens when enabled or while locked.

## 3. Biometric & PIN Access Control

- Biometric verification uses Android's system `BiometricPrompt` APIs locally on your device hardware. Biometric templates are verified by the Android OS TEE/StrongBox and are never accessible to the app.
- App PINs are salted and hashed locally using **PBKDF2-HMAC-SHA256 (100,000 iterations)** with persistent brute-force rate limiting.

## 4. On-Device Diagnostics

- `Settings > About > Diagnostics` stores up to 50 local diagnostic events strictly on your device to help troubleshoot crashes or storage errors.
- Before saving or copying any diagnostic summary, Vanijya automatically scrubs GSTINs, PANs, Aadhaar numbers, 10-digit phone numbers, and monetary amounts. Diagnostics are never transmitted automatically; they are only copied when you explicitly tap **Copy**.

## 5. Backups & PDF Exports

- Backups (`.vbk` archives), auto-backups, Excel/CSV exports, and PDF exports (invoices, payslips, statements, CA Packs) are created **strictly on your device** and saved only to folders or share targets that you explicitly choose via the Android Storage Access Framework (SAF) or Android Share Sheet.
- **Never Uploaded by Vanijya**: Vanijya never uploads your backups to any server or cloud service. Any copy you move to another phone, external drive, email, or messaging app is shared solely by your explicit action.
- **Your Responsibility**: Because Vanijya has no cloud copy and cannot access your files or backup passwords, **you are solely responsible for keeping your backup copies safe and remembering your backup password**. If you lose your phone without an off-device copy or forget your backup password, Vanijya cannot recover your data.
