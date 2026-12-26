# Simple Finance

**Simple Finance is a 100% Free & Open Source (GNU GPLv3), local-first personal & professional finance manager for Android, part of the Simple Open suite.**

- **Package ID:** `com.simpleopen.finance`
- **License:** [GNU General Public License v3.0](LICENSE)
- **Minimum Android Version:** Android 10 (API 29) · Target SDK 35
- **Privacy & FOSS:** Zero `INTERNET` permission, zero storage permissions (SAF only), zero proprietary services, zero Google Play Services, zero Firebase, zero ads, zero trackers, F-Droid ready.

## Features (v0.1.0)

- **Personal & Professional Spaces:** Organize multiple accounts under `Personal` or `Professional` and switch seamlessly between each space or a consolidated `All` overview.
- **Expenses, Income & Transfers:** Fast manual entry with integer minor-unit precision, editing, search, filters, and Undo on delete.
- **Offline Foreign Currency Converter:** Enter foreign purchases (e.g., USD, EUR) using saved custom exchange rates with zero internet access.
- **Optional Local Voice Entry:** Uses Android `RecognizerIntent` (zero `RECORD_AUDIO` permission) with an offline EN/ES parser to pre-fill amount, type, category, and title.
- **Monthly Analytics & Budgets:** Custom Compose Canvas donut chart, income vs. expense comparison bars, and monthly category budgets with 80% / 100% visual indicators.
- **Savings Goals with Growing Plant:** Minimalist 5-stage procedural plant (Seed → Sprout → Stem → Bud → Bloom) that grows as you contribute toward your goals.
- **Recurring Rules:** Automate daily, weekly, biweekly, monthly, or yearly entries (auto-post on open or review/post/skip manually).
- **Portable Encrypted Vault (`.sfvault`):** Device-independent `AES-256-GCM` + `PBKDF2WithHmacSHA256` (310,000 iterations) + GZIP backup via Android Storage Access Framework — restore on any new phone using your vault passphrase.
- **CSV Export & Import:** UTF-8 CSV interoperability with spreadsheet formula-injection sanitization.
- **Independent App Lock:** Dedicated Simple Finance PIN/password (separate from your phone lock screen), optional biometrics, configurable re-lock timeout (`Immediately` by default), and optional `FLAG_SECURE` recent-apps privacy.
- **Simple Open Standard:** Material Design 3 with System / Light / Dark / AMOLED Black modes, optional Material You (Android 12+), and built-in English & Spanish language switching.

## Building from Source

Requirements: **JDK 21**, **Android SDK Platform 35**, and **Build-Tools 35.0.0**.

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

## License

> Copyright (C) 2026 Simple Open Contributors
>
> This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE) for the full text.
