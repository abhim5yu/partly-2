# Google Play release checklist

This checklist tracks the remaining work before submitting Parts Picker to Google Play. A successful GitHub build is not equivalent to Play Console approval.

## Developer and policy information

- [ ] Replace the contact placeholder in the privacy policy with a monitored developer email.
- [ ] Publish the privacy policy at a stable public HTTPS URL.
- [ ] Verify the policy against the final release build and all SDK behavior.
- [ ] Complete the Play Console Data safety form accurately, including the Google Sheets integration and Google Play services barcode scanner.
- [ ] Complete the app-content declarations and target-audience settings in Play Console.
- [ ] Confirm developer account and app ownership details.

## Store listing assets

- [ ] Upload a 512 × 512 PNG app icon.
- [ ] Upload a 1024 × 500 feature graphic.
- [ ] Capture current screenshots from a physical Android device or representative emulator.
- [ ] Write the short description and full description.
- [ ] Add release notes.
- [ ] Confirm app name, category, contact details, and support URL.

## Technical release checks

- [ ] Run the latest Verify Android build workflow.
- [ ] Build a signed release APK and AAB from the final commit.
- [ ] Verify the AAB signature and package ID.
- [ ] Confirm the release signing key matches the existing app signing lineage, if this app has previously been distributed.
- [ ] Confirm the version code is greater than every version code previously uploaded to Play Console.
- [ ] Test install, upgrade, and backup/restore on physical Android devices.
- [ ] Test barcode scanning with Google Play services available and unavailable.
- [ ] Test Google Sheets read, add, update, invalid-token, and network-failure behavior.
- [ ] Test on current supported Android versions and different screen sizes.
- [ ] Upload the AAB to an internal testing track and resolve Play Console warnings before production.

## Important release constraints

- Keep the application ID com.partspicker.app unchanged for updates to the same app.
- Never generate a new signing key for an existing Play Store app unless the Play App Signing/key-upgrade process explicitly requires it.
- Do not publish a release until the Play Console version code and signing configuration have been confirmed.
- The repository's GitHub release workflow publishes APK and AAB assets to GitHub Releases. It does not upload to Google Play Console.
