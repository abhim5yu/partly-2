# Parts Picker Privacy Policy

**Effective date:** 19 December 2026

> **Before publication:** Replace the contact placeholder below with a monitored support email address. Publish this document at a stable, publicly accessible HTTPS URL and enter that URL in Google Play Console. Review this draft against the final release build and all included SDK behavior.

## Summary

Parts Picker helps users record part numbers, names, storage locations, and stock-taking information. The app does not require users to create an account.

## Information stored on your device

Parts Picker stores information you enter, which may include part numbers, part names, variants, storage locations, model-code mappings, app preferences, and Google Sheets connection settings.

This information is stored locally using Android app storage. The manual JSON backup feature exports selected parts and preferences, but does not export Google Sheets connection details or the Apps Script token.

Android system backup is separate from the manual backup feature. The app excludes the encrypted Apps Script token preferences from Android cloud backup and device transfer. Other app preferences, which can include a spreadsheet link and Apps Script URL, may be included by Android backup. Do not share backup files unless you intend to share their contents.

## Google Sheets integration

If you configure the Google Sheets feature, the app sends the spreadsheet identifier, selected tab information, requested action, and data needed for that action to the Google Apps Script web-app URL you provide. The script runs in your Google account and reads or writes the spreadsheet according to the action you request.

Your spreadsheet and Apps Script deployment are governed by Google's services and the permissions you configure. Review the Apps Script deployment access before using the integration. Avoid placing sensitive personal information in spreadsheets unless you have assessed the risks.

The Apps Script access token is stored encrypted on the device using Android Keystore. It is not included in the app's manual backup.

## Barcode scanning

Barcode scanning uses Google's Google Play services code-scanning component. The app receives the scan result to help you enter a part number. Availability and processing are subject to the Google Play services terms and privacy information.

## App updates

The app can contact the public GitHub Releases API to check whether a newer version is available. This request is made to GitHub and is subject to GitHub's privacy practices. A GitHub account is not required for this check.

## AI-assisted import

The app provides a prompt that you can copy into an AI service and lets you paste the resulting text back into Parts Picker. The app's import parser processes the text you paste. If you choose to send a prompt, image, or other information to an external AI service, that submission is made by you through that service and is governed by the service's terms and privacy policy. Parts Picker does not itself upload your image to an AI service through this import feature.

## Sharing and disclosure

Parts Picker does not operate its own user account service or advertising system. Information is sent to third-party services when needed for features you use, such as the Google Sheets integration, barcode-scanning component, or update check described above. Google Sheets data is handled by the Apps Script deployment and Google services you configure.

## Data retention and deletion

Locally stored app data remains on your device until you delete it, clear the app's storage, uninstall the app, or replace it through the app's restore process. Data written to a spreadsheet remains there until you or someone with spreadsheet access deletes it. Android backups, if enabled on your device, are managed by Android and your Google account settings.

To remove spreadsheet data, use the spreadsheet's controls. To remove locally stored app data, use the app's available controls or Android system settings. Deleting the app does not delete data already written to a spreadsheet.

## Children's privacy

Parts Picker is a general-purpose inventory utility and is not designed to collect personal information from children. If you believe a child has provided personal information through a spreadsheet or another connected service, contact the relevant service provider and the app developer.

## Security

The app uses Android app-private storage and Android Keystore encryption for the Apps Script token. No method of storage or transmission is completely risk-free. Keep your device, Google account, spreadsheet, and Apps Script deployment secure.

## Changes to this policy

This policy may be updated when app functionality or data practices change. The effective date above will be revised when a new version is published.

## Contact

For privacy questions or requests, contact:

**Developer email:** [REPLACE WITH A MONITORED SUPPORT EMAIL ADDRESS]
