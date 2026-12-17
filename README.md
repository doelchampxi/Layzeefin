<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="120" alt="Layzeefin icon">
</p>

<h1 align="center">Layzeefin</h1>

<p align="center">
  A personal finance tracker designed for lazy people.<br>
  Open the app, log a transaction in seconds, done. 100% offline.
</p>

<p align="center">
  <a href="https://github.com/doelchampxi/Layzeefin/releases"><img src="https://img.shields.io/github/v/release/doelchampxi/Layzeefin" alt="Latest release"></a>
  <a href="https://www.gnu.org/licenses/gpl-3.0"><img src="https://img.shields.io/badge/License-GPL_v3%2B-blue.svg" alt="License: GPL v3+"></a>
  <a href="https://github.com/doelchampxi/Layzeefin/actions/workflows/ci.yml"><img src="https://github.com/doelchampxi/Layzeefin/actions/workflows/ci.yml/badge.svg" alt="Build status"></a>
  <a href="https://github.com/doelchampxi/Layzeefin/releases"><img src="https://img.shields.io/github/downloads/doelchampxi/Layzeefin/total.svg?label=GitHub%20Downloads&logo=github" alt="GitHub Downloads"></a>
</p>

<p align="center">
  <img src="docs/assets/banner.png" alt="Layzeefin screenshots" width="100%">
</p>

<p align="center">
  <a href="#download">Download</a> &bull;
  <a href="#features">Features</a> &bull;
  <a href="#screenshots">Screenshots</a> &bull;
  <a href="#privacy">Privacy</a> &bull;
  <a href="#verify-the-apk">Verify the APK</a> &bull;
  <a href="#build-from-source">Build from source</a> &bull;
  <a href="#license">License</a>
</p>

## Download

<!-- F-Droid and IzzyOnDroid badges return here when those listings go live. -->

<p align="center">
  <a href="https://github.com/doelchampxi/Layzeefin/releases"><picture><img alt="Get it on GitHub" src="docs/assets/badge-github-v2.webp" height="60"></picture></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/doelchampxi/Layzeefin"><picture><img alt="Get it on Obtainium" src="docs/assets/badge-obtainium-v2.webp" height="60"></picture></a>
  <a href="https://doelchampxi.github.io/layzee-fdroid/repo"><picture><img alt="Get it on my F-Droid repo" src="https://raw.githubusercontent.com/doelchampxi/layzee-fdroid/main/assets/f-repo-crop.png" height="60"></picture></a>
</p>

The signed APK is published on GitHub Releases and in the [Layzee F-Droid repository](https://doelchampxi.github.io/layzee-fdroid/repo), which any F-Droid client can add for automatic updates. Layzeefin can also be tracked with [Obtainium](https://github.com/ImranR98/Obtainium) straight from the Releases page, so new versions are picked up automatically.

## Features

- **Multiple wallets**: cash, bank, and e-wallet accounts, with balance transfers between them
- **Expense and income tracking**: categories, subcategories, and stores, entered from one form on the home screen
- **Credit cards and paylater accounts**: spending limits, due dates, flat-interest installments, and early payoff
- **Debts and receivables**: money owed both ways, with payment history
- **Savings goals**: targets with progress tracking and deposit history
- **Reports**: daily, weekly, monthly, and yearly views with charts, plus budgets with spending pace
- **Export**: Excel (.xlsx) and PDF (portrait A4)
- **Backup and restore**: a single encrypted file you create and keep yourself
- **App lock**: PIN and fingerprint
- 15 currencies, English and Indonesian UI, light and dark themes

## Screenshots

<p align="center">
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="180" alt="Log a transaction"></a>
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="180" alt="Debts and installments"></a>
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="180" alt="Reports and balance"></a>
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="180" alt="Reports"></a>
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="180" alt="Log a transaction, dark theme"></a>
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png" width="180" alt="Savings goals, dark theme"></a>
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/7.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7.png" width="180" alt="All transactions, dark theme"></a>
  <a href="fastlane/metadata/android/en-US/images/phoneScreenshots/8.png"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/8.png" width="180" alt="Reports, dark theme"></a>
</p>

## Privacy

100% offline. No accounts, no ads, no tracking, and no internet permission, so the app itself cannot send your data anywhere. The only way data leaves your phone is a backup you export yourself. Backup files are encrypted (AES-256-GCM, key derived from your password), so they stay private even in cloud storage and only you can open them.

`android:allowBackup="false"` is set, so the database is not included in Android's automatic backup to Google Drive. The only way to move data is the encrypted `.lzenc` backup file you create manually.

## Verify the APK

- Package name: `com.layzee.finance`
- SHA-256 of the signing certificate:

```text
54:51:E3:A3:16:10:13:8B:50:53:F1:06:41:95:5B:87:
C7:54:F3:92:98:D6:B2:3A:72:67:02:86:A4:1D:D2:BB
```

Every official Layzee app (Layzeefin, Layzeela, Layzeecon, Layzeemon) is signed with this same family certificate.

## Build from source

Requirements: JDK 21 and the Android SDK.

```bash
git clone https://github.com/doelchampxi/Layzeefin.git
cd Layzeefin
./gradlew assembleDebug
```

Release builds are reproducible. Building the same tag twice from a clean checkout produces an identical APK.

## Tech stack

- 100% Kotlin
- Jetpack Compose UI
- Room database
- Phosphor icons

## Backup file format (.lzenc)

Layzeefin uses its own `.lzenc` backup container with industry-standard encryption inside (AES-256-GCM with PBKDF2, 120,000 iterations).

| Part | Size | Content |
|---|---|---|
| Magic | 4 bytes | `"LZF1"` |
| Salt | 16 bytes | Random per file |
| IV | 12 bytes | Random per file |
| Ciphertext | rest | Encrypted backup data |

## Contributing

Bug reports and feature requests are welcome in the Issues tab. Pull requests are reviewed one at a time.

## License

Layzeefin is free software: you can redistribute it and/or modify it under the terms of the [GNU General Public License](LICENSE) as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

## Acknowledgments

- [Phosphor Icons](https://phosphoricons.com/), used for the in-app icon set
- The Android open source community, for the libraries this app is built on
