# Development Workflow

## Branch strategy

- `main`: stable baseline/release branch. Do not develop features directly here.
- `dev`: integration branch for ongoing work.
- `feature/<short-name>`: task branches created from latest `dev`.
- `fix/<short-name>`: bug-fix branches created from latest `dev`.

Normal flow:
1. Fetch latest state and inspect `dev`.
2. Create focused feature/fix branch from `dev`.
3. Implement a coherent task.
4. Run relevant unit tests and Android build.
5. Update documentation and `docs/PROJECT_STATE.md`.
6. Push and open PR targeting `dev`.
7. Inspect CI and review diff.
8. Merge only after checks pass.

Tiny documentation-only corrections may be committed directly to `dev`. Never force-push shared branches.

## Required checks

- `./gradlew :simulation-core:test`
- `./gradlew :simulation-runner:test`
- `./gradlew :app:assembleDebug`
- `./gradlew :simulation-runner:run --args="batch 25 10 1 5 0.05,0.25,0.45 0.30 batch-summary-25y.csv"`
- `./gradlew :simulation-runner:run --args="batch 100 10 1001 3 0.05,0.25,0.45 0.30 batch-summary-100y.csv"`

Add/update tests for every economic rule change. Formula changes must include the expected effect and the experiment used to verify it.

## Documentation rules

After every task:
- update `docs/PROJECT_STATE.md` with changes, test results and next task;
- update `docs/GAME_DESIGN.md` when game rules/decisions change;
- update `docs/TECHNICAL_ARCHITECTURE.md` when module boundaries or data flow change;
- keep unresolved questions open until evidence or explicit decision resolves them.

Do not silently turn provisional numbers into final rules.

## Simulation experiment rules

- Every experiment records config and random seed.
- The batch runner crosses player strategies, research levels, volatility levels and a fixed seed range.
- Use identical seed sets when comparing engine versions.
- Use at least five seeds per scenario cell for management-sensitivity conclusions; smaller samples are exploratory only.
- Review both scenario summaries and `batch-epochs-*.csv`; the epoch report separates AI-only operating profitability, segment preference, bankruptcies and actual AI focus changes.
- Do not infer balance from a single seed or treat pooled epoch totals as a controlled causal comparison between configurations.
- Test short/long, low/high volatility, low/high company entry.
- Preserve CSV/report outputs when they explain a change.
- One run is not evidence of balance.

## Code quality

Keep simulation-core independent from Android. Prefer immutable public results and isolated internal state. Avoid hidden randomness/global state. Name units explicitly (dollars, units/quarter, share 0..1). Avoid dependencies when Kotlin standard library is enough.


## Standard simulation matrices

The current CI checks a 25-year matrix (360 runs), a 100-year persistence matrix (216 runs across three volatility levels), and a director-management matrix (1,260 runs: 6 strategies × 7 directors × 2 research levels × 3 volatility levels × 5 seeds). The management run also exports a decade-by-segment epoch report. Keep the CSV outputs separate and compare the same strategies/research levels. Before calling the economy balanced, inspect forecast error, actual operating profitability, bankruptcies and AI pivots alongside cash outcomes.


## Stacked feature development

When a substantial feature depends on an unmerged Draft PR, do not branch from an older dev and accidentally omit that work. Create a follow-on feature branch from the current feature PR head and open a stacked Draft PR targeting that feature branch. After the base PR is reviewed and merged into dev, retarget the stacked PR to dev and rerun checks. Do not merge either PR without explicit review/approval.


## Matched reference quarter experiments

- Pin the source snapshot and branch adapters from that exact commit; never move or rewrite the pinned reference SHA.
- Extract pure formulas only when the production SimulationEngine can be switched to call the extracted helper unchanged. Add regression tests for the refactor.
- A matched test adapter may compose real MarketEconomy, BrandEconomy and DirectorEconomy functions with explicit exogenous inputs and company orders. Label it test-only and list which orchestration rules are reproduced; do not describe it as SimulationEngine.run() or as a production quarter API.
- Keep the adapter inputs explicit: segment, buyers, budget, elasticity, offer prices/quality/brand/age, capacities, cash, production orders, input-cost index, demand multiplier and director traits.
- Keep forecast/AI, macro/random processes, company entry and black-swan events outside the first controlled Q1. They need separate scenarios once the common one-quarter ledger is reconciled.
- Before marking a Draft PR validated, inspect the complete CI workflow and actual job logs. A completed JVM test step does not mean the later scenario matrices and APK build passed.


## Matched reference Q1 — verified adapter and CI

- Review branch: `feature/controlled-quarter-reference-fixture`; Draft PR #11; base PR #6 / pinned source SHA `fbab5fd0707ba4cb573ff11b1a3005f37b82be22`.
- Current tested code SHA: `fff9a602f2168e93fd7304e4a73238a755e4dd13`; [CI #146 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53237394951) passed JVM tests, 25-year matrix, 100-year multi-volatility matrix, director matrix, Android debug APK and artifact upload.
- [CI #144 SUCCESS](https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53236893458) on `6cc886a...` additionally confirmed that `REFERENCE_MATCHED_Q1` stdout diagnostics are visible in Actions logs.
- The controlled reference Q1 outputs demand 2,095; truncation allocates 1,047 to each supplier and leaves one buyer unallocated. Each firm produces 1,800, sells 1,047, closes with 753 inventory; revenue USD 18.4272m; production cost USD 28.1952m; fixed costs USD 6.5230875m; storage USD 94,359.936; obsolescence USD 47,179.968; prototype result/cash change -USD 16.432627404m.
- The fixture explicitly sets marketing and research expenses to zero to isolate shared formulas. Document the mismatch against production SimulationEngine defaults; do not treat it as full engine parity.
