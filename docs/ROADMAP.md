# AAC Roadmap

Milestones are delivered when their acceptance criteria are met. The sequence describes project direction; dates and release commitments are not implied.

## M0 — Engineering foundation

- Establish the multi-module Gradle project structure and shared conventions.
- Provide a reproducible local build and baseline CI workflow.
- Define module boundaries for platform integration, features, GUI/HUD, configuration, and localization.

**Acceptance:** A clean checkout builds with the documented Gradle command; CI runs the same build; module responsibilities and supported Java/toolchain expectations are documented.

## M1 — Minecraft 1.8.9 injection

- Support Lunar Client and CheatBreaker integration.
- Support Vanilla, Forge, and OptiFine environments.
- Implement the compatibility and startup path needed to load AAC in each target environment.

**Acceptance:** AAC starts in each listed 1.8.9 client/environment combination; the in-game integration initializes without a crash; a smoke check confirms client/version detection and clean shutdown or disconnect behavior.

## M2 — Core modules, GUI, and HUD

- Deliver the initial core feature modules and their settings.
- Provide the internal GUI for browsing, configuring, and toggling modules.
- Provide configurable HUD elements and persistent configuration profiles.
- Establish localization support for user-facing strings.

**Acceptance:** Users can open and navigate the GUI, change and persist module settings, enable and position HUD elements, switch profiles, and use the available translations without missing-key failures in the shipped baseline language.

## M3 — More Minecraft 1.8.9 modules

- Expand combat, movement, render, world/utility, inventory, and legit/HUD coverage against the feature matrix.
- Keep module behavior integrated with the shared settings, profile, GUI, and localization systems.

**Acceptance:** Every feature marked for the milestone has a documented module and configurable behavior, works in the supported 1.8.9 targets, and is represented correctly in GUI/HUD and saved profiles; regressions in the M1/M2 smoke checks are resolved.

## M4 — Additional clients and loaders

- Extend compatibility to Badlion Client and Feather Client.
- Add Forge and Fabric integration paths where applicable, with explicit supported game versions documented for each.

**Acceptance:** Each declared client/loader/version combination launches AAC and passes the shared startup, GUI, profile persistence, and representative module smoke checks; unsupported combinations are clearly identified.

## M5 — Minecraft version expansion

- Expand from 1.7.10 through the latest version supported by the project at release time.
- Add version-specific adapters while keeping shared feature and UI behavior consistent where APIs allow.

**Acceptance:** Every version claimed as supported has a tested build/integration path, a recorded compatibility entry, and passing startup and representative feature checks; version-specific limitations are documented.

## M6 — Detection resilience and performance

- Improve compatibility resilience, runtime stability, and performance across supported environments.
- Profile startup, rendering, and module update workloads and address measured bottlenecks.

**Acceptance:** A documented compatibility test matrix passes for supported targets; profiling shows no known severe recurring frame-time or startup regressions against the project’s recorded baseline; stability issues found in the matrix have fixes or documented limits.
