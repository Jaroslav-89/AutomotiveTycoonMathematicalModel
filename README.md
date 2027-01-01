# Automotive Tycoon Mathematical Model

Kotlin simulation core and Android research app for developing and validating the economy of the Automotive Tycoon game.

## Active branch

All ongoing development is integrated through the `dev` branch. Read these documents first:

1. `docs/PROJECT_STATE.md` — exact current state and next steps.
2. `docs/GAME_DESIGN.md` — consolidated game concept and decisions.
3. `docs/TECHNICAL_ARCHITECTURE.md` — modules and technical boundaries.
4. `docs/DEVELOPMENT_WORKFLOW.md` — branch, testing, and documentation rules.

## Project modules

- `simulation-core`: pure Kotlin/JVM economy and quarterly simulation. It must not depend on Android.
- `simulation-runner`: command-line runner for large and repeatable experiments; exports CSV.
- `app`: Android Jetpack Compose research UI for choosing simulation parameters and inspecting results.

The Android app is a development laboratory first. It is not yet the final player-facing game.

## First prototype

The first prototype intentionally uses simplified and provisional rules:
- five demand segments;
- one offer per company;
- quarterly market demand and preference changes;
- simple company policies, production, sales, cash flow, entry, and bankruptcy checks;
- reproducible runs through a configurable random seed.

These rules are scaffolding for experimentation, not a balanced or final economy.

## Build

Requirements: JDK 17, Android SDK platform 37.0 (Build Tools 36.0.0), and the Gradle wrapper included in this repository.

~~~bash
./gradlew :simulation-core:test
./gradlew :simulation-runner:run --args="50 8 0.15 42"
./gradlew :app:assembleDebug
~~~

CLI arguments: years, total starting companies (including the player company), demand volatility (0.0–0.5), and random seed. The runner writes `simulation-report.csv` in the working directory.

## Important

Never treat one successful run as proof of balance. Use fixed seeds, batches of seeds, scenario comparisons, and tests for economic invariants. Update `docs/PROJECT_STATE.md` and relevant design documentation after each task.
