# Layzee Finance

A personal finance tracker designed for lazy people: open the app, log a transaction in seconds, done.
Kotlin + Jetpack Compose + Room. 100% offline.


## Features

- **Multiple wallets** — cash, bank, e-wallet, with balance transfer between them
- **Expense & income tracking** — categories, subcategories, stores
- **Savings goals** — targets with progress tracking and deposit history
- **Debts & receivables** — money owed both ways, with payment history
- **Credit cards & paylater accounts** — spending limits, flat-interest installments, early payoff
- **Reports** — daily, weekly, monthly, yearly, with charts
- **Budgets** — custom durations with spending pace
- **Export** — Excel (.xlsx) and PDF (portrait A4)
- **Backup & restore** — encrypted (AES-256-GCM + PBKDF2)
- **App lock** — PIN + fingerprint
- **Reset data** — wipe everything back to fresh install
- 15 currencies, English & Indonesian UI

## Privacy

100% offline. No accounts, no ads, no tracking, no internet permission.
Your data never leaves your phone.

`android:allowBackup="false"` — the database is NOT included in Android's
automatic backup to Google Drive. The only way to move data is the encrypted
`.lzenc` backup file you create manually.

## Backup file format (.lzenc)

Layzee Finance uses its own **`.lzenc`** backup format (own container, like
WhatsApp/Signal backups; industry-standard encryption inside).

| Part | Size | Content |
|---|---|---|
| Magic | 4 bytes | `"LZF1"` |
| Salt | 16 bytes | Random per file |
| IV | 12 bytes | Random per file |
| Ciphertext + tag | rest | AES-256-GCM |

- Key derived from password via **PBKDF2-HMAC-SHA256** (120,000 iterations, 256-bit).
- Wrong password → decryption fails (invalid GCM tag) → restore rejected.
- Old unencrypted `.json` backups can still be restored.

## Building

Open in Android Studio (Ladybug or newer), let Gradle sync, then Run,
or build an APK via **Build > Build Bundle(s) / APK(s)**.

Requires: JDK 21, Android SDK Platform 37, min SDK 24 (Android 7.0+).
No proprietary dependencies.

## Code structure

```
app/src/main/java/com/layzee/finance/
├── MainActivity.kt      # Navigation + bottom bar
├── MainViewModel.kt     # State & business logic
├── Database.kt          # Room database (transactions, categories, savings, debts, stores)
├── CryptoUtils.kt       # Backup encryption (AES-256-GCM + PBKDF2)
├── ExcelExport.kt       # .xlsx export (manual SpreadsheetML, no POI)
├── PdfExport.kt         # PDF export (Android PdfDocument, no extra libs)
├── Utils.kt             # Money/date formatting, etc.
└── ui/                  # One file per screen
```

## License

[GNU General Public License v3.0](LICENSE) — free software, share and share alike.
