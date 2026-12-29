# Dakia

> **Note:** This is a personal hobby project built for my own personal use. It is shared as-is for learning and reference, with no warranty, SLA, or guarantee of ongoing maintenance or support. Use at your own discretion.

A lightweight, strictly offline, AMOLED `#000000` Android SMS organizer built for India.

Dakia decodes Indian **TRAI TCCCPR 2018 / DLT** sender headers on-device using a bundled offline directory of **23,190 registered alphanumeric and numeric headers**, extracts OTPs and actionable text entities without sending a single byte over the network, and protects against SMS phishing scams.

---

## Key Features

### Indian TRAI / DLT Sender Decoding (100% Offline)
- Parses `XY-ABCDEF-T/-S/-G/-P`, legacy `XY-ABCDEF`, bare alphanumeric, and numeric headers (e.g., `80008`, `100001`, `650001`, `611113`).
- Exact **Table A** (11 originating access providers) and **Table B** (22 telecom service areas / LSAs) lookup.
- Bundled offline Principal Entity directory (`app/src/main/assets/trai_headers.tsv`, 23,190 entries, compressed to ~221 KB inside the APK) loaded via sorted parallel arrays with `O(log n)` binary search.
- Automatic inbox categorization: **All**, **Personal**, **Finance (`-S`/`-T`)**, **Govt (`-G`)**, **Promos (`-P`)**, and **Spam**.
- Dedicated **Sender Lookup** screen showing **WHO** (TRAI Registered Principal Entity), **WHAT** (suffix & message purpose), **Operator**, **Service Area**, and live search across all 23,190 headers.

### Smart Extraction & Notifications
- **One-tap OTP Copy** inside inbox cards, thread headers, message bubbles, and **directly in the notification shade** (with `EXTRA_IS_SENSITIVE` on Android 13+).
- **Smart inline chips** inside message bubbles:
  - Shared **phone numbers** (Indian mobile, toll-free `1800`/`1860`, helplines like `1930`/`1909`/`139`) with **Copy** and **Call** (`ACTION_DIAL`) actions
  - **UPI IDs**, **emails**, **PNR / Order / AWB / UTR / Reference IDs**, **promo/coupon codes**, and tap-to-copy **INR amounts**
- **3-mode lock-screen privacy**: *Sender & text*, *Sender only*, or *Hide all*, plus optional OTP digit redaction.
- **Notification actions**: `Copy <code>`, `Mark read`, and inline `Reply` for personal numbers.

### Full SMS Messenger Experience
- **Dual-SIM** subscription tracking with color-coded `SIM 1` / `SIM 2` badges, inbox SIM filter pills, and per-thread SIM switcher.
- **Pin**, **Archive**, **Mute**, **Block**, **Block unknown numbers**, and **Spam keyword rules**.
- **Native Contact Picker** (`ACTION_PICK`) + inline async contact search when `READ_CONTACTS` is granted.
- **Group SMS**, in-app **Forward SMS**, **5-second Delayed Send (Undo)**, **Send on Enter**, **Strip Latin Accents** (preserving Indic scripts), and accurate **GSM-7 / UCS-2 segment counter**.
- **Scheduled SMS** (presets + custom date/time picker) re-armed on reboot.
- **Live Pinch-to-Zoom** (`0.8x`–`1.8x`) across inbox and threads, plus `- 1.0x +` pill and Settings slider.
- **Pure AMOLED `#000000`** canvas with 5 accent presets (*Cobalt*, *Mint*, *Sky*, *Amber*, *Violet*).
- **Encrypted local backups** (`.dakia` using `PBKDF2-HMAC-SHA256` 210,000 iterations + `AES-256-GCM`), plain JSON export/import with deduplication, and blocked senders `.txt` export/import.

---

## Privacy & Security Architecture

- **Zero network permissions:** `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, and `CALL_PHONE` are absent / explicitly stripped from the merged release manifest.
- **Hardened manifest & storage:** `allowBackup="false"`, `fullBackupContent="false"`, `usesCleartextTraffic="false"`, `network_security_config.xml`, and `data_extraction_rules.xml` excluding cloud backup and device transfer.
- **Local encryption:** Android Keystore `AES-256-GCM` for drafts and scheduled SMS; `PBKDF2-HMAC-SHA256` + `AES-256-GCM` for `.dakia` backups with sensitive array zeroing.
- **Safe IPC & anti-phishing:** Strict permission guards on exported `ROLE_SMS` components, `filterTouchesWhenObscured = true`, URI scheme whitelisting (`http`/`https` only for links; `sms`/`smsto`/`mms`/`mmsto` for deep links), address sanitization, and offline scam/APK/lookalike domain detection.
- **Optional Vault Lock:** Biometric / device-credential prompt that re-locks when the app goes to background, plus optional `FLAG_SECURE` screenshot blocking.

---

## Build From Source

- **Requirements:** JDK 17, Android SDK 35 (`buildToolsVersion 35.0.0`).
- **Package ID:** `in.dakia.sms` (`minSdk 26`, `targetSdk 35`).

```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
```

Release APKs are output to `app/build/outputs/apk/release/` (per-ABI splits for `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`, plus `universal`).

---

## Notes & Scope

- Binary **MMS media** (carrier MMSC) and **RCS** require internet connectivity and are intentionally omitted to keep Dakia 100% offline.
- Automated builds use debug signing by default; configure your own private release keystore before public distribution.
- Reference data for operator codes, service areas, and Principal Entity headers comes from public TRAI TCCCPR 2018 publications.
