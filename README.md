<div align="center">

# Parts Picker

**A focused parts inventory for fast, reliable workshop lookups.**

Track part numbers, storage locations, model codes and saved part details in one Android app.

[**Download latest APK**](https://github.com/abhim5yu/partly-2/releases/latest) · [Releases](https://github.com/abhim5yu/partly-2/releases) · [Report a bug](https://github.com/abhim5yu/partly-2/issues/new?template=bug_report.yml)

![Android build](https://github.com/abhim5yu/partly-2/actions/workflows/verify.yml/badge.svg?branch=main)
![Release workflow](https://github.com/abhim5yu/partly-2/actions/workflows/release.yml/badge.svg?branch=main)
![Platform](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white)
![Language](https://img.shields.io/badge/language-Kotlin-7F52FF?logo=kotlin&logoColor=white)

</div>

---

## What it does

Parts Picker keeps the relationship between a part and its physical storage location easy to manage.

- **Parts and locations** — record part numbers, locations and variants, then browse the inventory in a structured list.
- **Fast lookup** — search by part number or location, with matching information helping fill the other field.
- **Part database** — maintain saved part names, model details, variants and prices.
- **Duplicate awareness** — identify duplicate inventory entries and review conflicts instead of silently treating them as separate records.
- **Model codes** — maintain model-code mappings used by the inventory.
- **Barcode scanning** — scan a code, review the detected value and confirm before saving.
- **Backup and restore** — export supported local data to JSON and restore it later.
- **Appearance controls** — choose light, dark or automatic theme settings.

## Download and install

1. Open **[Latest release](https://github.com/abhim5yu/partly-2/releases/latest)**.
2. Download the `.apk` file.
3. Open it on your Android device and approve installation when Android asks.

For an existing installation, install a release signed with the same signing key. Keep a backup before changing devices or reinstalling.

## Build from source

**Requirements**
- Android SDK with API 36 platform tools
- JDK 17
- Gradle 8.13

Run the test suite and build a debug APK:

```bash
gradle test assembleDebug
```

Build a release APK and Android App Bundle:

```bash
gradle assembleRelease bundleRelease
```

A locally built release needs the configured signing environment. The repository's release workflow uses GitHub Actions secrets for the existing release keystore; never commit keystore files or passwords.

## Project structure

```text
app/src/main/
├── java/com/partspicker/app/
│   ├── catalog/       # Room-backed catalog data
│   ├── MainActivity.kt
│   ├── MainScreen.kt
│   ├── DatabaseScreen.kt
│   ├── LocationsScreen.kt
│   ├── SettingsScreen.kt
│   ├── PartsViewModel.kt
│   ├── Logic.kt
│   ├── Storage.kt
│   └── Theme.kt
└── res/               # Android resources
.github/workflows/     # Build verification and release automation
docs/                  # Additional project documentation
```

## Quality checks and releases

Every push to `main` runs the Android verification workflow, including unit tests and a debug build. The release workflow builds and verifies signed APK/AAB outputs, then publishes them to GitHub Releases.

- [Build and test workflow](https://github.com/abhim5yu/partly-2/actions/workflows/verify.yml)
- [Release workflow](https://github.com/abhim5yu/partly-2/actions/workflows/release.yml)
- [All releases](https://github.com/abhim5yu/partly-2/releases)

## Acknowledgements

Parts Picker was developed by its repository owner, with AI assistance from **ChatGPT (OpenAI)** for code review, documentation and selected implementation work. Final decisions, testing and releases remain the responsibility of the maintainer.

## Contributing

Bug reports and focused feature proposals are welcome. Please include reproducible steps, expected behaviour and screenshots where relevant.

- [Open a bug report](https://github.com/abhim5yu/partly-2/issues/new?template=bug_report.yml)
- [Request a feature](https://github.com/abhim5yu/partly-2/issues/new?template=feature_request.yml)

## Data and privacy

Inventory records and app settings are stored locally by the app. JSON backups may contain inventory information, so keep exported files private and store them somewhere secure.

---

<div align="center">

Made for people who need to find the right part without wasting time.

</div>
