# AI Handover — Parts Picker (partly-2)

Read this first when starting a new AI chat on this repo, then continue from "Open work".

## Project
Android app (Kotlin, Jetpack Compose, Material 3). Application ID `com.partspicker.app`. User-facing overview: `docs/README.md`.

## Release and signing (already in place on `main`)
- `.github/workflows/release.yml` builds and publishes a signed APK on every push to `main` (ignores `.md`-only changes) and on manual dispatch.
- Signing is wired through `app/build.gradle.kts` (`signingConfigs.release`), which reads environment variables only: `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- The workflow decodes the keystore from the GitHub Actions secret `KEYSTORE_BASE64` at build time. Secrets used: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- `versionCode` = `github.run_number`; `versionName` = `1.2.<run_number>`, so updates always install over the previous signed build.
- `.github/workflows/verify.yml` runs unit tests and a debug build on PRs and pushes (no signing).

## Hard rules
- Never generate replacement signing keys.
- Never commit keystores, passwords or key material.
- Preserve the existing signing identity; keep credentials in GitHub Actions secrets.

## Open work
- UX audit follow-ups (search, part management, validation, navigation, Google Sheets sync). Findings were drafted in chat but are not yet written into the repo.
- Signing workflow: no new workflow is needed; release.yml already covers it.

## After finishing work
Share the relevant link (Actions run, Release or PR).
