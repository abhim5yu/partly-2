# Contributing

Thanks for helping improve Parts Picker.

## Before opening an issue

- Search existing issues for duplicates.
- Use the bug report or feature request template.
- Include the app version and Android version when relevant.
- Remove personal inventory data from screenshots and logs.

## Development

- Use JDK 17 and Gradle 8.13.
- Keep changes focused and preserve existing inventory data and workflows.
- Avoid adding dependencies for functionality already available in the project.
- Add or update unit tests when changing data handling, duplicate detection, import/export or other business logic.

Run the project checks before submitting changes:

```bash
gradle test assembleDebug
```

## Pull requests

Explain the user-visible change, list affected files or modules, and include screenshots for UI changes. Mention any migration, compatibility or backup implications.
