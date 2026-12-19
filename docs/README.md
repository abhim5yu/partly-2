# Parts Picker

Parts Picker is an Android app for keeping part numbers connected to their storage locations and for entering or viewing stock-taking data in Google Sheets.

## What it does

- **Find parts quickly** — search by part number or location.
- **Browse locations** — saved locations are grouped and sorted in natural alphanumeric order.
- **Save part details** — keep a part number, its location, and an optional variant together.
- **Spot duplicates** — identify part numbers saved in more than one location, with controls for handling duplicate entries.
- **Manage location codes** — add individual locations or generate a sequence from a start and end code.
- **Decode model codes** — maintain your own short-code-to-model-name list.
- **Work with Google Sheets** — connect spreadsheets through a Google Apps Script web app, configure custom input fields, add or edit entries, and view sheet contents inside the app.
- **Back up your data** — export and restore selected app data as a JSON file.
- **Personalize the interface** — choose automatic, light, or dark appearance and adjust the navigation bar transparency.
- **Check for updates** — the app can check the GitHub Releases page for a newer version.

## Data and privacy

Parts, locations, model-code mappings, and app preferences are stored locally on the device. Google Sheets features require the user to configure their own spreadsheet and Apps Script deployment. Data entered through that integration is sent to the connected spreadsheet.

The manual JSON backup excludes Google Sheets connection details and credentials. Android system backup is separate: the encrypted Apps Script token preferences are excluded, but other app preferences may be backed up by Android and can include the configured spreadsheet link and Apps Script URL.

Read the privacy policy before using or distributing the app. The policy must be reviewed against the final release and its contact placeholder must be replaced before publication.

## Google Sheets connection

The Sheets feature uses a Google Apps Script web app as a bridge between Parts Picker and a spreadsheet. The script is generated from the app's Sheets setup screen and must be deployed in the user's Google account. The spreadsheet must be accessible to that script deployment.

## Project details

- Platform: Android
- Language: Kotlin
- UI: Jetpack Compose and Material 3
- Application ID: com.partspicker.app
- Minimum Android version: Android 7.0 (API 24)

## Download

Open the [GitHub Releases](https://github.com/abhim5yu/partly-2/releases) page to find available APK builds and release notes.

## Google Play preparation

See the Google Play release checklist for the remaining store listing, policy, testing, and submission tasks. GitHub release builds do not automatically publish to Google Play.

## Source code

The Android application source code and GitHub Actions workflows are maintained in this repository.
