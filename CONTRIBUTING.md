# Contributing to AAC

Thanks for helping improve AAC. Keep changes focused, explain user-visible behavior, and update relevant documentation and localization when needed.

## Build

Use the repository Gradle wrapper from the project root:

```sh
./gradlew build
```

On Windows, `gradlew.bat build` is also available. Do not commit generated build output.

## Code style

- Follow the conventions of the surrounding module and keep names and responsibilities clear.
- Prefer small, focused changes and avoid unrelated formatting or behavior changes.
- Handle client/version-specific behavior at the appropriate integration boundary.
- Keep user-facing text localized and avoid hard-coded UI strings where the localization system applies.
- Include useful context in errors and logs; do not include secrets or personal data.

## Versions and clients

Before adding or changing a Minecraft version, client, or loader integration, read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md). Keep compatibility-specific code within the documented boundaries and update compatibility documentation as appropriate.

## Pull requests

1. Create a focused branch from the project’s active integration branch.
2. Make the change and run the relevant checks, including `./gradlew build` when practical.
3. Open a pull request using the repository template. Describe the problem, the change, supported versions/clients affected, and verification performed.
4. Link related issues, include screenshots for meaningful GUI/HUD changes when useful, and call out known limitations.
5. Respond to review feedback and keep the PR up to date until maintainers can merge it.

Do not include unrelated changes, generated artifacts, or credentials in a pull request.
