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

## Management plan rules

- Annual budgets are spending ceilings, not mandatory spending targets.
- Quarterly budget validation must include year-to-date spending.
- The selected market-research tier's recurring quarterly cost must be represented explicitly in the quarterly spending plan and annual research budget.
- Manual player plans, player-approved director proposals and AI plans must use the same validator and execution mapping.
- Rejected proposals must never produce executable orders.
- Validation must report errors/warnings and must not silently clamp or rewrite submitted decisions.
- Any management-plan integration that changes simulation outcomes requires fixed-seed comparison against the pre-integration baseline.

## Code quality

Keep simulation-core independent from Android. Prefer immutable public results and isolated internal state. Avoid hidden randomness/global state. Name units explicitly (dollars, units/quarter, share 0..1). Avoid dependencies when Kotlin standard library is enough.


## Standard simulation matrices

The current CI checks a 25-year matrix (360 runs), a 100-year persistence matrix (216 runs across three volatility levels), and a director-management matrix (1,260 runs: 6 strategies × 7 directors × 2 research levels × 3 volatility levels × 5 seeds). The management run also exports a decade-by-segment epoch report. Keep the CSV outputs separate and compare the same strategies/research levels. Before calling the economy balanced, inspect forecast error, actual operating profitability, bankruptcies and AI pivots alongside cash outcomes.


## Stacked feature development

When a substantial feature depends on an unmerged Draft PR, do not branch from an older dev and accidentally omit that work. Create a follow-on feature branch from the current feature PR head and open a stacked Draft PR targeting that feature branch. After the base PR is reviewed and merged into dev, retarget the stacked PR to dev and rerun checks. Do not merge either PR without explicit review/approval.


## Management-plan engine integration checklist

- Keep the empty-plan path behavior-compatible with the current simulator.
- Record approved plan values and approval metadata separately from actual quarter outcomes.
- Carry year-to-date marketing and market-research expenses into every scheduled quarter's annual-budget validation.
- Persist the selected player research tier and its recurring expense after a plan changes it.
- Do not simulate unsupported R&D, factory investment or segment pivots as cash-only/no-op decisions; reject them until a real subsystem is available.
- When migrating AI, generate AI plans from deterministic policy inputs and route them through the exact same validator and order executor.
