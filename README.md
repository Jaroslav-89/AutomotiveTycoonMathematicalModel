# Automotive Tycoon Mathematical Model

Kotlin simulation core and Android research app for developing and validating the economy of the Automotive Tycoon game.

## Active branch

Normal integration remains through `dev`. The current matched-quarter experiment is Draft PR #11, branch `feature/controlled-quarter-reference-fixture`, stacked on Draft PR #6 / `feature/management-era-diagnostics` at pinned base commit `fbab5fd0707ba4cb573ff11b1a3005f37b82be22`. Read these documents first:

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
- a multi-year cyclical pool of potential buyers, separate from household purchasing power;
- evolving segment preferences and separate buyer budgets by segment;
- price affordability/elasticity that reduces effective buyers when offers exceed budgets;
- positive and negative market events with duration;
- forecast-driven production, inventory costs, paid research accuracy, cash flow, entry and bankruptcy;
- model ageing, periodic facelifts/full-generation refreshes, and sales-based specialist learning;
- reproducible runs through a configurable random seed.

These rules are scaffolding for experimentation, not a balanced or final economy.

## Build

Requirements: JDK 17, Android SDK platform 37.0 (Build Tools 36.0.0), and the Gradle wrapper included in this repository.

~~~bash
./gradlew :simulation-core:test
./gradlew :simulation-runner:run --args="50 8 0.20 42 ADVANCED"
./gradlew :simulation-runner:run --args="batch 25 10 1 5 0.05,0.25,0.45 0.30 batch-summary-25y.csv"
./gradlew :simulation-runner:run --args="batch 100 10 1001 3 0.05,0.25,0.45 0.30 batch-summary-100y.csv"
./gradlew :app:assembleDebug
~~~

Single-run arguments: years, starting companies, demand volatility (0.0–0.5), random seed, and optional research level (`NONE`, `BASIC`, `ADVANCED`, `PREMIUM`). The runner writes `simulation-report.csv`.

Batch arguments: `batch <years> <companies> <firstSeed> <seedsPerScenario> <comma-separated-volatilities> <annualBlackSwanProbability> [summary.csv] [directors] [researchLevels] [epochs.csv]`. The batch runner crosses the requested strategy, director, research, volatility and seed dimensions. It reports player outcomes and a second decade-by-segment CSV with AI-only operating profitability, profitable company-quarter share, market preference, AI focus changes and bankruptcies. CI runs the 25-year matrix (360 runs), 100-year persistence matrix (216 runs), and a management matrix (1,260 runs, five seeds per cell).

## Important

Never treat one successful run as proof of balance. Use fixed seeds, batches of seeds, scenario comparisons, and tests for economic invariants. Update `docs/PROJECT_STATE.md` and relevant design documentation after each task.


## Long-term design direction

The current 0.6.3 simulation remains a market/economic prototype. The long-term game design also plans brand loyalty, multi-model portfolios, engineering projects, contract manufacturing, IP licensing, policy-driven AI directors, competitor intelligence, loans, corporate ownership and M&A, subsidiaries, dividends, and motorsport. These systems are documented as future design/architecture work and are not implemented in the current prototype. See [Game Design](docs/GAME_DESIGN.md), [Technical Architecture](docs/TECHNICAL_ARCHITECTURE.md), and [Project State](docs/PROJECT_STATE.md).


## Brand system foundation (prototype 0.7.0 development)

The next implementation slice separates brand awareness, reputation, customer satisfaction and segment-specific loyalty. These values evolve from marketing, product quality, model freshness, price-value fit and sales fulfilment, then influence market appeal. The previous brandStrength value remains only as a derived compatibility metric. This is a one-brand-per-company foundation; reliability, warranty, service networks and multi-brand corporate ownership remain future work.



## Director management and long-term market cycles (prototype 0.8.0 development)

The simulation now introduces directors with seven management traits. Their skills affect demand forecasting, inventory policy, operating costs, product-refresh decisions, marketing effectiveness, pricing responses and AI strategy pivots. Long-term economic, input-cost and segment-preference cycles gradually change the external environment. Batch output also records cash drawdowns and the worst quarterly operating result so successful firms' difficult periods can be measured. The current branch is an experimental feature and requires CI/market-matrix validation before its coefficients are treated as calibrated. Management validation now uses five seeds per scenario cell and a decade-by-segment AI profitability/pivot report.



## Prototype 0.8.0 — management and market-regime experiment

The current development branch adds selectable director archetypes and seven management traits. AI competitors also receive seeded director profiles. Management skills affect forecasting, inventory, costs, price response, model updates, marketing and AI strategy pivots. Long-term economic, input-cost and segment-preference cycles gradually change which markets are attractive. The first 504-run management matrix showed bankruptcies and survivors in every strategy profile, with outcomes varying substantially by director; coefficients remain experimental. See `docs/MARKET_MODEL_EXPERIMENTS.md` and `docs/PROJECT_STATE.md`.


## Controlled reference Q1 fixture — Draft PR #11

A test-only matched-quarter adapter is being added around the pinned pure market, brand and director formulas. It uses explicit offers, brands, capacities, opening cash, buyer budget/elasticity, fixed production and a fixed exogenous demand multiplier. The adapter does not replace or expose the private-state full SimulationEngine. Its purpose is a controlled reference-stage ledger to compare with the Android game's equivalent Q1 fixture. See docs/PROJECT_STATE.md and docs/MARKET_MODEL_EXPERIMENTS.md.


## Controlled matched reference Q1 fixture — Draft PR #11

Draft PR #11 adds a deterministic, test-only quarter adapter over the pinned reference pure stages. The production offer-attractiveness formula is extracted to `MarketEconomy.offerAttractiveness` and reused by `SimulationEngine.calculateSegmentShares`; the matched adapter composes the existing market, brand and director functions with explicit company/market/order inputs. It is not a new production one-quarter API and does not execute the private-state `SimulationEngine.run()`.

The verified Q1 fixture uses two MASS_MARKET / ECONOMY companies, equal USD 17,600 offers, quality 0.62, cost ratio 0.89, capacity 8,775, 3,000 buyers and explicit 1,800-unit output. Reference CI #146 passed on code SHA `fff9a602f2168e93fd7304e4a73238a755e4dd13`; its logs contain the complete per-company Q1 ledger. See `docs/MARKET_MODEL_EXPERIMENTS.md`.
