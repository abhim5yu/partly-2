# Copilot instructions for partly-2

## Project
- Android application built with Kotlin and Jetpack Compose.
- Follow the existing project architecture and coding conventions.

## Scope
- Implement only the changes explicitly requested by the user.
- Do not add unrelated features, UI changes, dependencies, or refactoring.
- Preserve existing data, behavior, and compatibility unless the request requires a change.
- Keep changes minimal and focused.

## Before changing code
- Inspect the relevant source files and existing GitHub Actions workflows.
- Understand the current implementation before editing.
- Do not assume a build or release has succeeded based on a queued or in-progress run.

## Verification
- Run the relevant Gradle build and tests where available.
- After pushing a change, check the Android verification workflow and APK release workflow.
- Wait for both workflows to finish and inspect their conclusions.
- If a workflow fails, inspect the failed job and its logs, determine the actual cause, make the smallest necessary correction, push it, and check the new workflow runs.
- Repeat until checks pass or a concrete blocker is identified.
- Never report success while a required workflow is still queued or running.

## Release
- Do not claim an APK is ready until the release workflow has succeeded.
- Verify that a new GitHub Release exists and that its APK asset is present before sharing a download link.
- Do not modify signing configuration or secrets unless explicitly required.
- Do not bypass failed verification checks to publish an APK.

## Reporting
- Report the commit SHA and links to the relevant workflow runs.
- Clearly distinguish successful, failed, queued, and in-progress checks.
- If unable to fix a failure, report the failing job and the relevant error rather than guessing.
