# Project State

Last updated: 2027-01-01

## Repository and branch structure

Repository: Jaroslav-89/AutomotiveTycoonMathematicalModel

Integration branch: dev.

Current base feature branch: feature/segmented-demand-and-product-lifecycle.\n\nCurrent follow-up branch: feature/strategic-systems-foundation (documentation/architecture foundation for long-term strategic systems).

Draft PR #1: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/1
- Base: dev.
- Head: feature/market-dynamics-and-batch-lab.
- Contains the initial market dynamics, forecasting, events, inventory and batch simulation foundation.

Draft PR #2: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/2
- Base: feature/market-dynamics-and-batch-lab (stacked on PR #1).
- Head: feature/segmented-demand-and-product-lifecycle.
- Contains segmented buyer budgets, price affordability, specialization learning, product lifecycle and segment-sensitive economic tuning.

Both PRs intentionally remain Draft. Do not merge either PR without explicit user approval. Do not branch the follow-up feature from stale dev while PR #1 is not merged; use the current stacked branch when extending this work. After PR #1 is merged into dev, retarget PR #2 to dev and rerun CI.

Latest fully validated CI run: #53146297683
https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53146297683

Validated source/CI commit: 1f7694021d9c8d6bfe2812f45e6b9f03af4e2e87.
The run completed successfully: JVM tests, 25-year matrix (360 runs), expanded 100-year matrix (216 runs), Android debug APK and artifact upload.

## Project architecture

- simulation-core: deterministic Kotlin/JVM economic simulation.
- simulation-runner: CLI single-run and batch scenario execution; writes CSV summaries.
- app: Android Jetpack Compose Simulation Lab for internal simulation inspection.
- Four quarters per game year.

The Android app is currently a Simulation Lab, not the finished tycoon gameplay interface.

## Current economic model: prototype 0.6.3

### Buyers, segment preferences and budgets

The market has three separately modeled components:

1. Potential buyer volume: base quarterly buyers multiplied by marketSizeIndex and event demand multiplier. marketSizeIndex follows a noisy multi-year cycle (24–40 quarters), mean reversion and bounds 0.68–1.32. It is independent of household purchasing power.
2. Segment preferences: evolving weights allocate the potential buyer pool to ECONOMY, FAMILY, SUV, SPORT and PREMIUM. They respond to trends/events and to household income.
3. Buyer budgets: each segment has its own buyer budget multiplier and local budget index; the common purchasingPower index affects the money available to households, not the potential buyer count.

Average buyer budget per segment:
referencePrice × buyerBudgetMultiplier × purchasingPower × segmentBudgetIndex.

The segment weights also include a bounded buyerIncomeSensitivity factor. When purchasing power falls, ECONOMY/FAMILY gain relative share; SPORT/PREMIUM gain share as household budgets expand. Buyer volume itself remains a separate market cycle.

### Price affordability

Average offer price is weighted by the production capacity of active companies in each segment. The effective share of potential buyers who can proceed at that price is estimated with a logistic distribution approximation:

affordability = 1 / (1 + exp(4 × priceElasticity × (offerPrice / averageBuyerBudget - 1))).

This is a distribution approximation: the average budget is the centre of heterogeneous household budgets, not a universal hard cutoff. The effective number of buyers is potential buyers × affordability. If no manufacturer offers a product in a segment, potential demand is preserved so new entrants can be attracted.

### Segment economics in latest code

| Segment | Buyer budget multiplier | Fixed overhead | Product development | Income sensitivity | Price elasticity | Design ageing/q |
|---|---:|---:|---:|---:|---:|---:|
| ECONOMY | 1.00 | 0.90 | 0.85 | -1.00 | 1.75 | 0.006 |
| FAMILY | 1.06 | 1.00 | 1.00 | -0.45 | 1.45 | 0.007 |
| SUV | 1.10 | 1.10 | 1.15 | 0.05 | 1.20 | 0.009 |
| SPORT | 1.22 | 1.30 | 1.65 | 0.65 | 1.00 | 0.014 |
| PREMIUM | 1.30 | 1.55 | 2.05 | 1.00 | 0.70 | 0.015 |

Strategy production cost ratios:
- MASS_MARKET: 0.89
- FAMILY: 0.92
- SUV: 0.94
- SPORT: 0.98
- PREMIUM: 1.00
- NICHE: 0.91

The mass-market strategy has an economy-of-scale cost advantage. SPORT/PREMIUM have greater product complexity, model-development and fixed costs. These coefficients remain experimental.

### Specialization and product lifecycle

- Segment experience accrues from actual sales relative to a capacity benchmark, not merely from elapsed time.
- Experience has diminishing returns, increases effective quality up to a cap and lowers effective production costs up to a cap.
- Model attractiveness decays with model age; decay is faster in SPORT/PREMIUM.
- The prototype automatically funds a facelift around model age 16 quarters and a full-generation update around 24 quarters, subject to a liquidity reserve. If cash is insufficient, the model keeps ageing.
- Full-generation/facelift costs are scaled by the segment product-development multiplier and included in operating profit.
- This is automatic prototype behavior. A later gameplay iteration should expose player choices for timing and depth of model updates.

## Research and forecasting

Research levels: NONE, BASIC, ADVANCED, PREMIUM. Research improves noisy player demand forecasts; it reduces forecast error but does not guarantee success.

The latest CI MAPE averages:
- 25-year matrix: NONE 43.3%, BASIC 32.9%, ADVANCED 21.4%, PREMIUM 15.8%.
- 100-year matrix: NONE 41.4%, BASIC 31.1%, ADVANCED 20.1%, PREMIUM 13.6%.

The Simulation Lab displays potential buyers, effective buyers, budgets by segment, affordability, model refresh count and specialist experience.

## Confirmed experiment results

All figures below are medians/averages from batch-summary CSVs, not single simulation runs.

### 25-year matrix — 360 simulations

| Strategy | Median player cash | Player bankruptcies |
|---|---:|---:|
| MASS_MARKET | $0.559bn | 0/60 |
| FAMILY | $1.132bn | 0/60 |
| SUV | $0.815bn | 0/60 |
| SPORT | $0.579bn | 8/60 |
| PREMIUM | $0.945bn | 18/60 |
| NICHE | $0.987bn | 0/60 |

Across the 12 research × volatility cells, leadership changes:
- FAMILY wins 6 cells.
- NICHE wins 4 cells.
- PREMIUM wins 2 cells.

By volatility, FAMILY leads at 0.05 and 0.25; NICHE leads at 0.45. MASS_MARKET survives all 60 standard scenarios. PREMIUM has a substantial short/medium-horizon risk in this matrix (30% player bankruptcies), despite strong upside among survivors.

Other 25-year market averages:
- all-company bankruptcies: 7.82/run;
- entrants: 6.01/run;
- active companies in final snapshot: 8.19;
- unsold industry inventory: 4,044 units;
- potential buyers: 96,282/quarter;
- total potential buyer budget: about $4.02bn/quarter.

### 100-year matrix — 216 simulations

The matrix now covers 3 volatility levels (0.05, 0.25, 0.45), 4 research levels, 6 strategies and 3 seeds per cell.

| Strategy | Median player cash | Player bankruptcies |
|---|---:|---:|
| MASS_MARKET | $1.437bn | 0/36 |
| FAMILY | $2.702bn | 0/36 |
| SUV | $2.504bn | 0/36 |
| SPORT | $0.002bn | 24/36 |
| PREMIUM | $4.402bn | 1/36 |
| NICHE | $2.021bn | 0/36 |

PREMIUM has the highest median cash across each 100-year volatility band, but its relative lead narrows at high volatility (at volatility 0.45: PREMIUM $3.478bn vs SUV $3.091bn and FAMILY $2.703bn). SPORT is too fragile in its current higher-volume/higher-cost configuration (24/36 bankruptcies). NICHE, which operates in the SPORT segment with lower scale and cost, remains viable; this is evidence that focused single-segment play can work, but the mainstream SPORT profile needs further review.

Other 100-year averages:
- all-company bankruptcies: 21.67/run;
- entrants: 20.00/run;
- active companies in final snapshot: 8.32;
- unsold industry inventory: 2,373 units;
- potential buyers: 98,125/quarter;
- total potential buyer budget: about $4.17bn/quarter.

## Interpretation and known limitations

The current model has materially improved versus prototype 0.5:
- Buyer count, buyer budgets and segment shares are independent state variables.
- Price affordability changes the size of effective demand, not only market share.
- Market preferences shift with income, producing different winners across 25-year volatility/research scenarios.
- MASS_MARKET, FAMILY, SUV and NICHE survive all standard 100-year scenarios in this test matrix.
- Bankruptcies now occur through economics, not random bankruptcy percentages.

It is not final balance:
- PREMIUM remains strongest by median capital on 100-year horizons, although it is not the leader in most 25-year scenarios and has meaningful 25-year bankruptcy risk.
- SPORT strategy is too fragile (two-thirds of 100-year scenarios bankrupt). Review its scale/price/cost assumptions without removing its faster product ageing or specialized character.
- The 100-year matrix has only three seeds per research × volatility × strategy cell; treat rankings as a strong diagnostic, not final statistical proof.
- Buyer income sensitivity and segment affordability are approximations, not a micro-simulation of each household's income distribution.
- Player pricing/production planning are still largely automated in this lab. The full game should expose deliberate player choices and forecasts.

## Next tasks

1. Review SPORT strategy fragility and PREMIUM long-run cash advantage; tune only through explicit economic mechanisms, then rerun both matrices.
2. Add player-facing segment trend/buyer-budget forecasts with research-dependent uncertainty, so the player can choose a market segment and estimate production.
3. Expose player choices for price, production volume, marketing and model refresh timing in a future gameplay iteration.
4. Only after the market model is stable, design bankruptcy recovery/continuation systems (restructuring, asset sale, investor, restart, etc.).

Do not add arbitrary bankruptcy probabilities to force outcomes. Preserve deterministic seed reproduction.

## Commands and CI

25-year matrix:
~~~bash
./gradlew :simulation-runner:run --args="batch 25 10 1 5 0.05,0.25,0.45 0.30 batch-summary-25y.csv"
~~~

100-year matrix:
~~~bash
./gradlew :simulation-runner:run --args="batch 100 10 1001 3 0.05,0.25,0.45 0.30 batch-summary-100y.csv"
~~~

CI run #53146297683 completed successfully and published the debug APK plus both CSV reports. Artifact archive expires 2027-04-01. Use the run's uploaded artifact for current build/results.

## Long-term strategic direction — design foundation

A follow-up documentation task records the target direction for Automotive Tycoon as an automotive business ecosystem, not only a single-product manufacturer simulator.

Design coverage includes brand awareness/reputation/satisfaction/loyalty; multi-model portfolios; engineering projects; own and contract manufacturing; IP licensing/royalties; loans and debt service; policy-vector AI directors and competitor intelligence; private investment, shares, voting control, dividends, subsidiaries and corporate groups; M&A and distressed-asset auctions; motorsport teams, partnerships and sponsorship.

Critical architecture rules:
- Corporate cash is distinct from shareholder wealth.
- Equity ownership, voting control and dividend rights are distinct.
- Loyalty belongs to a brand, not automatically to its legal owner.
- IP ownership differs from licensed usage; product development differs from manufacturing.
- Debt is represented by contractual obligations/cash flows.
- AI must not access hidden future information.
- Motorsport effects are delayed and causal, not arbitrary sales multipliers.

These are design/architecture plans only. Prototype 0.6.3 behavior and benchmark results are unchanged. The intended migration is incremental and backward-compatible; no full enterprise architecture rewrite is planned.

## Current development task

Branch: feature/strategic-systems-foundation, created from PR #2 HEAD f4bf4e9c93e093950dfc34c9de3c3aa5e3381bb5.

Documentation commits:
- GAME_DESIGN.md — 77d43f6209346c0121bb84e83728671510faa8ce
- TECHNICAL_ARCHITECTURE.md — 5912d3b42824e8bb5d071ba4c85fc0f432c55fd4
- MARKET_MODEL_EXPERIMENTS.md — 5a9e434ef5bae20a591bad43731b4dbccebdf7d1
- PROJECT_STATE.md and README.md — updated on this branch.

Stacked Draft PR #3: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/3
- Base: feature/segmented-demand-and-product-lifecycle (PR #2).
- Head: feature/strategic-systems-foundation.
- Keep Draft; do not merge without explicit user approval.

## Instructions for the next development session

Read README.md, docs/GAME_DESIGN.md, docs/TECHNICAL_ARCHITECTURE.md, docs/MARKET_MODEL_EXPERIMENTS.md and this file first. Check GitHub branch/PR status before changing code. Continue from feature/strategic-systems-foundation. Keep PR #1, #2 and #3 Draft and do not merge. Run relevant JVM tests and both matrices for economic changes, inspect CSVs, and update this file plus MARKET_MODEL_EXPERIMENTS.md after each completed experiment.


## Current feature — brand reputation and loyalty foundation (prototype 0.7.0)

Branch: feature/brand-reputation-loyalty, created from the strategic architecture foundation branch at 1c9c4050a3b4788066a74a0981fb8673b9b322f5.

Implemented in this development slice:
- A separate internal BrandState with awareness, reputation, satisfaction and loyalty by MarketSegment.
- Pure deterministic BrandEconomy initialization, quarterly update and market appeal calculations.
- Marketing expenditure, sales visibility, product quality, model freshness, price-value fit and demand fulfilment influence brand development.
- Brand metrics are exposed on quarterly and final company snapshots. The legacy brandStrength remains as a derived aggregate for compatibility.
- Batch summary/CSV now reports awareness, reputation, satisfaction and active-focus loyalty.
- Brand loyalty is retained per segment across a company strategy pivot, so a change of focus does not automatically transfer established loyalty to a new segment.

Explicit limitations:
- The company still owns only one implicit brand and has one focus product profile.
- Reliability, warranty claims, reviews, dealer/service network and regional brand awareness are not separate model systems yet.
- Current satisfaction is an approximation based on the available product/market fulfilment signals.
- No stock, shares, acquisitions or multi-brand ownership mechanics are implemented in this slice.
- New brand effects influence market allocation starting with the next quarter after the state update.

New tests cover formula bounds and signal response, segment loyalty development, demand appeal, deterministic simulation and batch metric ranges. Full CI is required before treating the slice as validated. Prototype 0.6.3 benchmark tables above remain historical results and are not recalculated by documentation alone.

Follow-up after CI:
1. Inspect 25-year and 100-year matrix outputs for player cash, bankruptcy, strategy rankings and brand metric stability.
2. Calibrate only when the results reveal a specific issue; do not add arbitrary loyalty bonuses.
3. Next architectural slice: expose brand/product identity explicitly in public snapshots, then add reliability/service/customer-feedback signals before attempting multiple brands or M&A.



## Валидация системы бренда — prototype 0.7.0

Текущий branch: `feature/brand-reputation-loyalty`.  
PR #4: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/4  
Base: `feature/strategic-systems-foundation` (Draft PR #3). PR #4 остаётся Draft; PR #1–#3 также открыты и Draft. Ничего не слито.

Validated commit: `68d7e089df977eedbb7fce2c0670d48e23940096`.

CI run #53151539307 завершился SUCCESS:
- JVM unit tests — PASS.
- 25-year matrix — PASS, 360 runs.
- 100-year matrix — PASS, 216 runs across volatility 0.05 / 0.25 / 0.45.
- Android debug APK — PASS.
- Artifact upload — PASS.

Run: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53151539307  
Artifact ID: `18405893519`, name `automotive-tycoon-lab-debug`, contains Android APK and both batch CSVs.

### Brand matrix findings

25-year median of scenario medians / player bankruptcies:
- MASS_MARKET — $0.599bn / 0 of 60.
- FAMILY — $1.135bn / 0 of 60.
- SUV — $0.807bn / 0 of 60.
- SPORT — $0.495bn / 10 of 60.
- PREMIUM — $0.883bn / 20 of 60.
- NICHE — $0.949bn / 0 of 60.

100-year median of scenario medians / player bankruptcies:
- MASS_MARKET — $1.580bn / 0 of 36.
- FAMILY — $2.595bn / 0 of 36.
- SUV — $2.379bn / 0 of 36.
- SPORT — about $0.006bn / 19 of 36.
- PREMIUM — $2.976bn / 13 of 36.
- NICHE — $2.011bn / 0 of 36.

PREMIUM remains the long-run leader by median capital, but its bankruptcy count has risen substantially from 1/36 in prototype 0.6.3 to 13/36 in this brand prototype. Risk is concentrated in medium/high volatility; at 0.05 it records no bankruptcies, while at 0.45 it records 7/12. SPORT remains fragile but improves from 24 to 19 bankruptcies in the 100-year matrix. These are calibration signals, not final balance claims; the 100-year matrix still uses only three seeds per cell.

Brand values remain bounded. On the 100-year matrix, average final awareness by strategy is approximately 58–64%, reputation 83–92%, satisfaction 85–93%, focus-segment loyalty 62–77%. Awareness saturation/decay is functioning and does not drift toward 100% across all strategies.

### Next tasks after brand foundation

1. Investigate premium bankruptcy increase through causal decomposition: price-to-budget affordability, satisfaction inputs, fulfilment shortfall, loyalty and offer appeal. Do not patch with arbitrary bonuses.
2. Increase seed count in targeted 100-year sensitivity experiments before changing coefficients.
3. Add explicit brand identity/ID to public snapshots so later companies can own multiple brands.
4. Only after explicit identity, introduce independent reliability, warranty/service and customer-feedback signals.



## Current active task — director management and long-term market cycles (prototype 0.8.0)

Active branch: `feature/director-management-and-market-cycles`, created from the latest validated brand foundation commit `e390a100e3e1b8ce05bf2d676e46d6a8ce206940`. This is a stacked feature branch on Draft PR #4.

Implemented in code:
- Seven DirectorTraits and seven DirectorArchetype presets.
- Player-selectable director in Android Simulation Lab; AI directors are assigned seeded profiles with small deterministic trait variation.
- Director traits influence forecast error, target inventory, price reaction, production/fixed costs, model-refresh investment thresholds/cost/quality, marketing effectiveness and AI pivot logic.
- Three slow external cycles: purchasing power, production input costs and segment preference trends.
- Quarterly snapshots expose economic/input-cost/trend indices and company director details.
- Batch summary adds director dimension, peak-to-trough player cash drawdown and worst quarterly operating profit.
- ManagementEconomyTest, engine and batch tests added.
- CI workflow adds a 504-run 100-year director sensitivity matrix across all archetypes and strategies.

Validation pending on this branch. Current commit before workflow/docs update: `52953a13db6dd18b938811a96bc36824a310ca01`. CI must pass JVM tests, baseline 25-year (360 runs), baseline 100-year (216 runs), management 100-year (504 runs) and Android APK before treating this slice as validated.

Important scope limits:
- Directors are assigned for the simulation lifetime in this prototype; CEO succession, dismissal and evolving personal traits are future work.
- Director attributes influence decisions but do not directly add cash or force bankruptcy.
- Long-term preference targets change gradually; no segment is scripted to win.
- Coefficients are experimental. Inspect the director/strategy/volatility matrix and drawdown diagnostics before calibrating.

Next steps after validation:
1. Review whether each strategy has both successful and failed outcomes under plausible directors and environments.
2. Verify segment leaders rotate over decades and formerly successful companies experience measurable drawdowns.
3. Expand seed counts for any strategy/director cells showing extreme or ambiguous results.
4. Tune only specific causal mechanisms; do not introduce arbitrary bankruptcy odds.



## Валидация управления и долгосрочных рыночных циклов — prototype 0.8.0

Активная ветка: `feature/director-management-and-market-cycles`.  
PR #5: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/5 (open, Draft, base = PR #4 branch). PR #1–#5 остаются Draft; ничего не слито.

Последний проверенный code commit: `9415c78dd47973e59fea0f179dd859e42c505c4d`.  
CI run #53154596613 — SUCCESS: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53154596613

Все этапы прошли:
- JVM tests;
- 25-year matrix — 360 runs;
- 100-year matrix — 216 runs;
- director management matrix — 504 runs;
- Android debug APK + artifact upload.

Artifact ID `18407936615`, `automotive-tycoon-lab-debug`: APK, 25-year CSV, 100-year CSV и management-100-year CSV.

### Ключевой результат

В management-матрице каждый из шести стратегических профилей получил и успешные, и банкротные запуски:
- MASS_MARKET — 14/84 банкротств;
- FAMILY — 12/84;
- SUV — 12/84;
- SPORT — 29/84;
- PREMIUM — 38/84;
- NICHE — 12/84.

NICHE использует тот же сегмент SPORT с другой производственной/позиционной конфигурацией. Значит, все пять сегментов могут как пережить 100-летнюю симуляцию, так и потерять компанию в зависимости от директора/условий.

Банкротства по директору:
- BALANCED — 2/72;
- FINANCIAL_STEWARD — 0/72;
- MARKET_ADAPTER — 1/72;
- PRODUCT_VISIONARY — 18/72;
- AGGRESSIVE_EXPANSIONIST — 24/72;
- RECKLESS_PROMOTER — 72/72;
- TURNAROUND_SPECIALIST — 0/72.

Крайние результаты финансового управляющего, антикризисного управляющего и безрассудного промоутера пока предварительны: в ячейке было только два seed. Расширить выборку и стресс-тестировать эти archetypes, прежде чем считать их окончательно сбалансированными.

Результаты показывают, что победитель меняется с профилем руководителя: NICHE лидирует при BALANCED/AGGRESSIVE/PRODUCT_VISIONARY, PREMIUM — при FINANCIAL_STEWARD/MARKET_ADAPTER/TURNAROUND_SPECIALIST. У MARKET_ADAPTER лидер меняется с PREMIUM на NICHE при высокой волатильности.

У успешных компаний есть тяжёлые кварталы и денежные просадки. Например, PREMIUM+BALANCED: 10/12 запусков выжили, при среднем peak-to-trough drawdown около 72.7% и средней худшей квартальной операционной прибыли около −$210m. Для FINANCIAL_STEWARD и TURNAROUND_SPECIALIST худшие квартальные результаты тоже отрицательные, несмотря на отсутствие банкротств в этой выборке.

70-летний детерминированный тест на seed 90817 подтвердил, что каждый сегмент хотя бы однажды становился лидером рыночных предпочтений. Цикл структурных предпочтений имеет период 72–120 кварталов; амплитуда цели 0.20, скорость адаптации 0.045.

### Ограничения и следующие шаги

1. Увеличить seed count для управленческой матрицы (сейчас 2 seed на каждую research × volatility × strategy × director ячейку).
2. Проверить, могут ли FINANCIAL_STEWARD и TURNAROUND_SPECIALIST обанкротиться при низком стартовом капитале/тяжёлых режимах; проверить, может ли RECKLESS_PROMOTER иногда выжить при благоприятном рынке, либо сохранить его как намеренно катастрофический архетип.
3. Подробно проверить сегментные смены AI-компаний и сравнить ротацию предпочтений с фактической прибыльностью по эпохам.
4. После стабилизации менеджмента добавить CEO succession/смену директора и возможность менять стратегию игрока через управленческие решения.



## Дополнительные стресс-тесты управления — CI #120

После первой 504-run матрицы добавлены две адресные проверки в `SimulationEngineTest`, код коммита `8c77602d88f89bdf9d042dc3b9d7e293cef0fbf9`:
1. Даже `FINANCIAL_STEWARD` должен обанкротиться при структурно недостаточном капитале и крайне малом рынке (стартовый cash $40m, 1,500 потенциальных покупателей за квартал, пятилетний горизонт). Это проверяет, что качество руководства не отменяет физические финансовые ограничения.
2. `TURNAROUND_SPECIALIST` в Premium-сегменте проходит 100-летний сценарий при volatility 0.45 и seed 2001, оставаясь активным при отрицательных квартальных операционных результатах и peak-to-trough drawdown выше 2%. Это проверяет, что временные убытки и просадки не равны автоматическому банкротству.

CI run #53155686735 завершился SUCCESS на head `8c77602d88f89bdf9d042dc3b9d7e293cef0fbf9`: JVM tests, 25-year matrix (360 runs), 100-year matrix (216 runs), director matrix (504 runs), Android debug APK и artifact upload — PASS.

Run: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53155686735  
Artifact ID: `18408152163`, `automotive-tycoon-lab-debug` (APK + 25y/100y/management CSV).

Документационный коммит `f5a0d8b142b2dab87da46e4baefe7b0aee8ca6ee` также прошёл CI #119 SUCCESS. Этот текущий Project State фиксирует дополнения к стресс-тестам; PR #5 остаётся Draft.


## Следующий этап менеджмента: прибыльность сегментов по эпохам — PR #6

Активная ветка: `feature/management-era-diagnostics`.  
Draft PR #6: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/6  
Base: `feature/director-management-and-market-cycles` (Draft PR #5). PR #6 открыт, Draft, не слит.

Последний code commit: `fd05a327629a656468ca8b592febe13b32b4ec01`.

### Изменения

- Матрица директора расширена с двух до пяти seed на каждую ячейку: 6 стратегий × 7 архетипов × 2 уровня research × 3 уровня volatility × 5 seed = 1,260 запусков. Используются seed 2001–2005; первые два seed сохранены относительно предыдущей выборки.
- Batch report теперь экспортирует отдельный `batch-epochs-management-100y.csv`: десятилетие × рыночный сегмент, AI-only operating profit/revenue, прибыль на активный AI company-quarter, operating margin, доля прибыльных кварталов, средняя доля рыночных предпочтений, AI pivots in/out и AI bankruptcies.
- Игрок исключён из отраслевых AI-диагностик, чтобы его выбранная стратегия не входила в знаменатель отраслевой прибыли.
- В квартальном снимке отделены `focus` (стратегия после решения о pivot) и `operatingSegment` (сегмент, в котором фактически получен текущий квартальный P&L); `operatedThisQuarter` исключает неработающие snapshots из показателей прибыльности.
- Добавлен тест на покрытие двух десятилетий и пяти сегментов, границы и конечность метрик. Обновлены README, workflow и technical architecture.

### Валидация

CI run #124 завершился SUCCESS на code commit `fd05a327629a656468ca8b592febe13b32b4ec01`: JVM tests, 25-летняя матрица (360 runs), 100-летняя матрица (216 runs), расширенная management matrix (1,260 runs), Android debug APK и artifact upload — PASS.  
Run: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53159621048  
Artifact ID `18409298128`, `automotive-tycoon-lab-debug`; содержит APK и все четыре CSV.

Документационный commit `0f738705deaf55a7b914c97958dea18b777f985a` прошёл CI #125 SUCCESS: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53159864223.  
PR #6 остаётся Draft и не слит.

### Ограничения интерпретации

Epoch report агрегирует AI-компании по всей матрице управления, а не по отдельному сочетанию стратегии игрока/директора/research/volatility. Это описание отраслевой динамики в смешанном наборе сценариев, а не причинное сравнение стратегий. Для контролируемых сравнений использовать scenario summary; не переносить среднюю прибыльность сегмента на любую компанию или любой архетип.
  
Следующий шаг: дождаться полного CI на актуальном head, скачать оба management CSV, проверить размеры/суммы/временные границы отчёта, разобрать десятилетия и обновить раздел результатов фактическими числами. Только после этого обсуждать калибровку правил.


### Результаты расширенной матрицы управления и epoch report

Проверенный артефакт #124:
- management summary — 252 строки (6 стратегий × 7 директоров × 2 research × 3 volatility), ровно 5 seed в каждой ячейке, всего 1,260 запусков;
- epoch report — 50 строк (10 десятилетий × 5 сегментов);
- 4,742,052 реально торговавших AI company-quarters, все значения метрик конечны;
- 322 банкротства компании игрока из 1,260 запусков (25.6%);
- 32,913 банкротств AI-компаний, учтённых отдельно по фактическому операционному сегменту.

#### Банкротства игрока по стратегическим профилям

| Профиль | Запуски | Банкротства | Доля | Медиана сценарных медиан cash | Средняя просадка |
|---|---:|---:|---:|---:|---:|
| MASS_MARKET | 210 | 29 | 13.8% | $1.36bn | 31.7% |
| FAMILY | 210 | 29 | 13.8% | $2.45bn | 25.0% |
| SUV | 210 | 30 | 14.3% | $2.30bn | 36.7% |
| SPORT | 210 | 87 | 41.4% | $0.83bn | 62.1% |
| PREMIUM | 210 | 110 | 52.4% | $0.80bn | 70.6% |
| NICHE | 210 | 37 | 17.6% | $3.51bn | 33.2% |

Каждый профиль получил и выжившие, и банкротные запуски. Денежная метрика — медиана 42 сценарных медиан на профиль, а не медиана всех отдельных запусков. Средняя просадка агрегирована по сценарным ячейкам с одинаковым весом.

#### Банкротства по архетипам директора

| Директор | Запуски | Банкротства | Доля | Медиана сценарных медиан cash | Средняя просадка |
|---|---:|---:|---:|---:|---:|
| BALANCED | 180 | 19 | 10.6% | $2.33bn | 36.5% |
| FINANCIAL_STEWARD | 180 | 0 | 0.0% | $5.00bn | 12.5% |
| MARKET_ADAPTER | 180 | 13 | 7.2% | $2.42bn | 32.0% |
| PRODUCT_VISIONARY | 180 | 51 | 28.3% | $1.21bn | 49.3% |
| AGGRESSIVE_EXPANSIONIST | 180 | 63 | 35.0% | $0.98bn | 60.9% |
| RECKLESS_PROMOTER | 180 | 176 | 97.8% | около $0 | 100.4% |
| TURNAROUND_SPECIALIST | 180 | 0 | 0.0% | $5.19bn | 11.0% |

RECKLESS_PROMOTER больше не является абсолютным 100%-ным банкротством: 4 из 180 запусков выжили. Это были отдельные прогоны MASS_MARKET при NONE на каждом из трёх уровней volatility и FAMILY при NONE/volatility 0.25; в каждой из этих ячеек банкротились 4 из 5 запусков. Финансовый и антикризисный архетипы не обанкротились в основной матрице, но отдельный стресс-тест уже подтверждает, что FINANCIAL_STEWARD может потерять компанию при структурно недостаточном стартовом капитале.

Худшая квартальная operating profit в среднем осталась отрицательной у каждого архетипа — примерно от −$67m до −$122m. Низкая частота банкротств сильного директора не означает отсутствия кризисных кварталов.

#### AI-прибыльность сегментов по десятилетиям

Лидер указан по средней operating profit на фактически торговавший AI company-quarter, а не по объёму продаж или доле предпочтений.

| Эпоха | Лидер прибыльности | Прибыль на AI company-quarter | Operating margin лидера |
|---|---|---:|---:|
| Годы 1–10 | SUV | $8.53m | 5.19% |
| 11–20 | SUV | $9.66m | 7.27% |
| 21–30 | PREMIUM | $9.09m | 4.59% |
| 31–40 | PREMIUM | $5.98m | 3.45% |
| 41–50 | PREMIUM | $8.91m | 5.63% |
| 51–60 | PREMIUM | $7.21m | 4.49% |
| 61–70 | PREMIUM | $7.94m | 5.31% |
| 71–80 | PREMIUM | $5.21m | 3.79% |
| 81–90 | PREMIUM | $7.49m | 5.32% |
| 91–100 | PREMIUM | $5.40m | 4.19% |

В pooled AI-выборке за все 100 лет:
- PREMIUM — $7.13m operating profit на AI company-quarter, 4.3% совокупной маржи и 67.3% прибыльных AI company-quarters;
- FAMILY — $4.22m на company-quarter и наибольшая совокупная маржа 5.4%;
- SUV — $4.07m на company-quarter;
- SPORT — $2.25m;
- ECONOMY — $1.36m.

Средний вес рыночных предпочтений за весь период при этом выше у ECONOMY (29.1%), затем FAMILY (24.2%), SUV (19.4%), PREMIUM (15.0%) и SPORT (12.3%). Высокая прибыльность PREMIUM поэтому не объясняется тем, что у него больше покупателей; это скорее сочетание цены, себестоимости, структуры предложения и отбора выживших компаний.

Наблюдается смена лидера от SUV в первые 20 лет к PREMIUM с 21-го по 100-й год, но затем PREMIUM сохраняет преимущество все восемь последующих десятилетий. Это ещё не демонстрирует частую ротацию прибыльных стратегий. Нужно отдельно исследовать влияние макрорежимов и причинные источники устойчивого преимущества PREMIUM, прежде чем менять коэффициенты.

Epoch report — pooled across all 1,260 runs: 4,742,052 AI company-quarters, 32,913 AI bankruptcies, 190,290 AI pivots into segments and 190,290 pivots out. Средний вес предпочтений ECONOMY лидирует в каждом десятилетии агрегированной таблицы; поскольку фазы долгосрочных циклов различаются между seed, усреднение по матрице сглаживает фазовую ротацию. Нельзя использовать pooled mean preference weight как оценку доли отдельных run-decades, в которых сегмент был лидером. Для этого нужны отдельные per-run epoch leadership counters.

### Следующие исследования после PR #6

1. Добавить подсчёт per-run/per-epoch лидеров по предпочтениям и фактической operating profit, чтобы среднее по случайным фазам не сглаживало ротацию.
2. Разложить преимущество PREMIUM после 20-го года на price, variable cost, fixed overhead, refresh cost, brand appeal и survival bias; не снижать прибыльность произвольным штрафом.
3. Проверить те же лидерства отдельно по volatility и фазам economic/input-cost/preference regimes.
4. После диагностики повторить матрицу на фиксированном расширенном наборе seed и только затем принимать решения по коэффициентам.

## Новая архитектурная задача — предложения директора и ручное управление

**Ветка:** `feature/director-decision-proposals`  
**Основание:** `feature/management-era-diagnostics` (Draft PR #6; не слит).  
**Тип изменения:** только документация; формулы симуляции, код ядра, Android UI и проверенные CSV-эксперименты не изменялись.

Зафиксировано:

- Два режима игрока: `DIRECTOR_ASSISTED` и `MANUAL`.
- При назначенном директоре формируется годовое стратегическое предложение и отдельное квартальное операционное предложение.
- Игрок может принять предложение без изменений, отредактировать и утвердить или отклонить и заполнить план вручную.
- Без директора рекомендации не генерируются; ручной режим использует тот же тип плана и тот же исполнитель.
- Годовой план задаёт бюджеты/ограничения, квартальный план — конкретные исполнимые решения.
- AI-конкуренты используют те же контракты предложения, проверки и исполнения, но автоматически утверждают свои решения.
- Утверждённый план, исходное предложение, правки и план-факт сохраняются для объяснимости и воспроизводимости.
- Зафиксировано требование не учитывать одну характеристику директора дважды — в рекомендуемом решении и в прямом модификаторе исполнения.

Это спецификация будущей механики, а не утверждение, что цикл предложений уже реализован. Текущий prototype 0.8.0 по-прежнему выбирает директора игрока в Simulation Lab и применяет существующие эффекты `DirectorEconomy`.

### Следующие шаги после архитектурного согласования

1. Ввести типы `AnnualManagementPlan`, `QuarterlyOperatingPlan`, `DecisionProposal` и `ApprovedManagementPlan` в `simulation-core` без изменения экономических результатов.
2. Реализовать валидатор и единый контракт исполнения; добавить тесты ручного режима и принятия/редактирования/отклонения.
3. Подключить генератор предложений директора, используя существующие архетипы и характеристики, без двойного учёта эффектов.
4. Добавить в Simulation Lab UI для просмотра, изменения и утверждения плана.
5. После этого расширять список решений вслед за появлением нескольких моделей, проектов, заводов и кредитов.

PR и CI для этой документационной ветки должны оставаться Draft/проверяемыми. Не сливать PR без явного одобрения пользователя.


## Реализация смены директора — feature/director-succession

**Ветка:** `feature/director-succession` (основана на `feature/director-decision-proposals`, Draft PR #7).  
**Тип задачи:** поддержка последовательных назначений директора в квартальной симуляции и интерфейсе Simulation Lab.

### Реализовано в коде

- Добавлена модель `DirectorAppointment(year, quarter, archetype)`.
- `SimulationConfig.playerDirectorAppointments` принимает список замен директора в хронологическом порядке.
- Проверяется, что даты находятся внутри горизонта симуляции, назначения отсортированы и нет двух замен в одном квартале.
- Действующий директор и вектор характеристик теперь обновляются в начале назначенного квартала — до прогнозирования, обновления модели, ценообразования и производства.
- Назначение после банкротства компании игнорируется.
- `QuarterSnapshot.playerDirectorChange` фиксирует предыдущий и новый архетип; обычные квартальные снимки хранят директора, фактически действовавшего в каждом периоде.
- В Simulation Lab добавлен выбор года, квартала и нового директора; результаты показывают историю замен.
- Core API поддерживает несколько последовательных замен; первая версия UI позволяет задать одну замену за эксперимент.

### Правила и ограничения

- Используются семь уже существующих архетипов и их стандартные характеристики.
- Смена не изменяет историю, бренд, лояльность, продукт, деньги и накопленные показатели компании.
- Новый директор влияет на все управленческие формулы начиная с назначенного квартала.
- AI-директора не меняются через назначения игрока.
- Зарплаты, контракты и расходы на увольнение/найм не добавляются, пока в модели нет соответствующей системы.
- Это планируемая смена в Simulation Lab, а не ещё интерактивная кнопка смены директора внутри паузы/активной игровой сессии.

### Проверки

Добавлены тесты на две последовательные смены, применение с точной границы квартала, сохранение предыдущего директора в истории, детерминированное повторение, а также отклонение дат за пределами симуляции, дублирующихся и несортированных периодов.

CI должен подтвердить `:simulation-core:test`, `:simulation-runner:test`, пакетные матрицы и Android debug APK. Результат CI пока не получен; не считать реализацию проверенной до завершения workflow.


## Управленческие планы в simulation-core — feature/management-plan-core

**Ветка:** `feature/management-plan-core`, основана на `feature/director-succession` (Draft PR #8).  
**Тип задачи:** доменные контракты годового/квартального планирования, review предложений, валидатор и общий механизм подготовки исполнимых решений.

### Добавлено

- `ManagementMode`: `MANUAL` и `DIRECTOR_ASSISTED`.
- `PlanningPeriod`: игровой год и квартал.
- `AnnualManagementPlan`: стратегический сегмент, уровень исследования рынка, годовые лимиты расходов и минимальный денежный резерв.
- `QuarterlyOperatingPlan`: множитель цены, план выпуска, целевой складской остаток и расходы квартала.
- `ManagementPlanContext`: деньги, доступная мощность и фактические расходы с начала года.
- В расходах выделен отдельный recurring market-research subscription; его квартальная сумма должна совпадать с выбранным `MarketResearchLevel` и учитывается в годовом лимите и проверке текущих денег.
- `ManagementMode.allowsDirectorProposals` исключает генерацию предложений директора в ручном режиме.
- `DecisionProposal`: предложение директора с архетипом, обоснованием и уровнем уверенности.
- `DecisionProposalWorkflow`: принятие без изменений, редактирование с последующим принятием или отклонение. Отклонённое предложение не создаёт исполнимый план.
- `ApprovedManagementPlan` / `ManagementPlanApproval`: одинаковый план с источником утверждения — ручное решение игрока, одобренное предложение директора или политика AI.
- `ManagementPlanValidator`: проверки периода, цены, мощности, бюджетов, денежных средств и резервов. Ошибки отклоняют план; риск нарушения минимального резерва отображается предупреждением; значения не исправляются молча.
- `ManagementPlanExecutor.prepareExecution`: общий путь превращения утверждённого плана в `ExecutableManagementOrders`; способ утверждения влияет только на audit metadata.

### Границы текущего среза

Новые контракты пока не подключены к `SimulationEngine.run`; текущие автоматические формулы цены, выпуска и маркетинга не меняются. Результаты существующих матриц должны остаться прежними. Следующий шаг — научить движок принимать утверждённые квартальные orders и постепенно заменять автоматические решения игрока без отдельного пути для AI.

### Тесты

Новый `ManagementPlansTest` покрывает валидный план, одинаковые правила исполнения для ручного/директорского/AI источника, принятие/редактирование/отклонение предложения, годовые лимиты с учётом расходов с начала года и recurring research cost, недоступную мощность, диапазон цены, нехватку денег, предупреждение о резерве, несовпадение периода, отрицательные расходы и некорректные approval metadata.

CI должен подтвердить JVM-тесты, runner tests, сценарные матрицы и Android debug APK; до завершения workflow результат не считать прошедшим.


## Player management plan execution — first engine integration

Branch: `feature/management-plan-engine`, based on Draft PR #9 (`feature/management-plan-core`).

The simulation config can now accept chronologically ordered `playerApprovedManagementPlans`. At the beginning of each matching quarter, the engine calls `ManagementPlanExecutor.prepareExecution` with the player's current cash, currently available capacity, current product segment and year-to-date management spending. Invalid plans stop the run with explicit validation codes; they are never silently replaced by automatic decisions.

The first executable slice connects:
- the submitted price multiplier to the player's transaction price without stacking the old automatic price adjustment on top;
- submitted production units to planned production, still subject to surprise supply disruptions during the quarter;
- the plan's marketing allocation and selected market-research tier to actual quarterly expenses;
- the market-research tier to subsequent forecast accuracy and recurring subscription costs;
- actual quarterly marketing/research expenses to the year-to-date ledger used by later plan validation.

Every player quarter that used an approved plan retains an immutable `ManagementPlanQuarterSnapshot` with period, approval source/proposal metadata, planned price, planned production, target inventory and budget allocation. `CompanyQuarterResult.price` and the ordinary actual production/sales/cash fields support plan-versus-actual review. Empty plan schedules keep the legacy automated path.

Prototype boundaries are explicit. The current one-product simulation cannot execute a strategic segment pivot, product R&D spending or capital investment into plants/capacity. Such commands are validation errors rather than no-op expenses. A target inventory is recorded as a KPI while planned production remains the executable quantity. AI competitors still use their current seeded policies; migration of AI decision formation into generated `AI_POLICY` plans is a follow-up slice. Director proposal generation and the player-facing approval/edit/reject UI are also not connected yet.

Tests cover plan-driven price/production/expenses/reporting, year-to-date annual-budget enforcement including earlier automatic quarters, unsupported spending rejection, and invalid plan schedules. CI status for this branch must be checked against its exact head commit before considering the integration validated.

Next:
1. Add deterministic director proposal generation from the seven existing archetypes and use the same approved-plan contracts.
2. Route AI competitor operating decisions through the same validator/executor without changing their policy outcomes accidentally.
3. Add Simulation Lab controls and plan-versus-actual presentation.
4. Introduce product strategy pivots, engineering-project budgets and capacity investment only alongside their real economic subsystems.
