# Parts Picker per-user sync service

This Worker is the server-side GitHub writer for Parts Picker. It is deliberately separate from the Android APK so no repository write token is shipped in the app.

## Data isolation

- The Worker validates the supplied GitHub OAuth access token with GitHub's `GET /user` endpoint.
- The authenticated GitHub login determines the only writable path: `users/<login>.json`.
- A username or file path supplied by the app is never trusted.
- Sync merges records by case-insensitive part number and updates the same user's file on every upload.
- Only canonical part fields are accepted. Location assignments and location lists are never accepted or stored.
- There is no remote delete endpoint.

## Deploy

1. Create a GitHub fine-grained token for this private sync service. Grant access only to `abhim5yu/partly-2`, with Contents read/write permission.
2. From the Cloudflare dashboard, create a Worker and upload `src/index.js`.
3. Set the Worker variables from `wrangler.toml` and add `GITHUB_TOKEN` as a Worker secret. Never put this token in the Android app or commit it.
4. Confirm `GET /health` returns `{"ok":true}`.

The Android client is not connected by this server-only commit. End-to-end sync must not be enabled in the app until GitHub OAuth sign-in, secure token storage, and the deployed Worker URL are configured and tested. Do not add a personal access token to the APK.
