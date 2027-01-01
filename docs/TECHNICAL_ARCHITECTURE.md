# Technical Architecture

## Goals

- Экономические правила независимы от Android и UI.
- Симуляция детерминирована при заданных параметрах и seed.
- Один engine запускается из Android, JVM CLI и тестов.
- Параметры отделены от формул.
- Результаты содержат достаточно данных для объяснения поведения рынка.

## Gradle modules

### simulation-core
Pure Kotlin/JVM. Модели предметной области, сегменты, состояние рынка, компании и предложения, квартальный ход, производство, продажи, запасы, денежные потоки, вход новых участников и банкротства.

Запрещены Android/Compose-зависимости, UI-состояние, глобальная изменяемая память и неявная случайность.

### simulation-runner
JVM CLI для одиночных и пакетных экспериментов, фиксированных seed, CSV-отчётов и агрегирования результатов.

### app
Android Jetpack Compose. На первом этапе — исследовательская панель: параметры, запуск симуляции, KPI, графики, рейтинг компаний. Большие пакетные расчёты не должны блокировать UI.

## Data flow

Scenario config → SimulationEngine → immutable SimulationResult → Android UI / CLI report.
BatchSimulationRunner aggregates scenario outcomes and AI-only decade/segment diagnostics from the same quarter snapshots. The epoch report pairs actual operating profitability with preference weights, AI focus changes and segment-attributed bankruptcies.

Каждый вызов создаёт новое изолированное состояние и собственный seeded random generator. Одинаковые config + seed + версия engine должны давать одинаковые результаты.

## Prototype data

Пять сегментов: budget, family, SUV, sport, premium.

Prototype market state includes a macro purchasing-power index, persistent segment preference weights, and an optional time-limited market event. Event families include recession, fuel-price shock, supply-chain crisis, export boom, consumer boom, and sports trend. Forecast accuracy depends on `MarketResearchLevel`; the production plan is based on a noisy estimate rather than the realized demand.

Компания содержит ID, имя, флаг игрока, фокус-сегмент, деньги, бренд, цену, качество, себестоимость, мощность, склад, статус и историю финансов. CompanyQuarterResult отдельно отмечает факт реальной торговли в квартале и operatingSegment, который принёс P&L; focus при этом может уже отражать стратегию после решения о pivot в конце квартала.

Квартальный снимок содержит год/квартал, спрос и неудовлетворённый спрос по сегментам, индекс покупательской способности, событие рынка, число активных компаний, новые фирмы/банкротства, денежные остатки игрока и действующей отрасли, складские запасы и показатели каждой компании.

`BatchSimulationRunner` агрегирует по сценариям долю банкротств игрока, медианные денежные остатки, среднее число активных компаний/входов/банкротств/событий и средний объём запасов. Дополнительно он группирует AI-only operating profit, маржу, долю прибыльных company-quarters, preference weight, pivots и банкротства по десятилетиям и сегментам.

Это временный набор сущностей. Позже отдельно вводятся долг, активы, акции, несколько моделей, бренды и R&D-проекты.

## Determinism and observability

Использовать явный seed. Не использовать глобальную случайность. Сохранять конфигурацию эксперимента. Для последовательности random-вызовов использовать стабильный порядок сегментов/списков. В будущем логировать спрос, привлекательность, planned production, actual sales, inventory, расходы, денежный поток, причины входа/банкротства.

## Tests

- формулы и границы параметров;
- одинаковый config/seed → одинаковый результат;
- years × 4 квартальных снимка;
- отсутствие NaN/Infinity;
- запасы и количество компаний неотрицательные;
- доли рынка в пределах 0..1;
- сценарии низкой/высокой волатильности и входа новых фирм;
- batch сравнение стратегий на фиксированном наборе seed.

## Android research UI

Начальные настройки: длина симуляции, стартовое число компаний, стратегия компании игрока, волатильность спроса, вероятность входа компаний, seed.

Начальные результаты: активные компании, новые фирмы и банкротства, деньги и продажи игрока, график числа компаний, рейтинг компаний. Позже — спрос по сегментам, доли рынка, сравнение конфигураций, статистика медиан/перцентилей, сохранение сценариев и экспорт CSV.

## Pinned toolchain

Initial baseline:
- Kotlin 2.5.0;
- Android Gradle Plugin 9.4.1;
- Gradle 9.6.0;
- JDK 17;
- Compose BOM 2026.09.00 (currently requires compileSdk 37);
- Activity Compose 1.13.0.

AGP 9 has built-in Kotlin; do not apply `org.jetbrains.kotlin.android` to Android app module. Apply matching Kotlin Compose Compiler plugin. Revisit pinned versions only with compatibility check and successful CI.


## Forecast timing and strategy persistence experiments

Quarter processing separates the production decision from realized current-quarter demand. Forecasts use lagged segment-demand observations and recent trend; the engine then updates macro conditions and may introduce a new event before actual buyer allocation. `CompanyQuarterResult` contains both `forecastDemand` and `actualDemand`.

`MarketResearchLevel` changes the forecast error band and imposes a recurring quarterly expense. Batch summaries now include average relative forecast error for active player quarters with positive realized demand (MAPE-style rate).

CLI batch mode accepts an optional final output filename. CI maintains two separate artifacts:
- `batch-summary-25y.csv`: 25-year matrix across all six strategies, four research levels, three volatility values and five seeds (360 runs).
- `batch-summary-100y.csv`: 100-year persistence matrix across all six strategies, four research levels, one medium volatility level and three seeds (72 runs).

Both use ten starting companies and market-event probability 0.30 per year. The matrices are research tools; their numeric outputs should not be treated as final balance targets.


## Buyer economy, affordability and product lifecycle — prototype 0.6

The quarterly market now keeps separate state for:
- marketSizeIndex: a smooth, noisy multi-year cycle of potential buyer volume, independent from purchasing power;
- segment preference weights: a normalized changing split of the potential buyer pool;
- one buyer-budget index per segment, multiplied by the common household purchasing-power index;
- segment average buyer budget and aggregate purchase budget of potential buyers;
- segment affordability multiplier and effective demand at current market offer prices. The affordability multiplier uses a logistic distribution approximation: the average buyer budget is the centre of a heterogeneous buyer-budget distribution, not a universal hard cutoff.

The engine allocates potential buyers first. It then estimates each segment's capacity-weighted average offer price and applies MarketEconomy's affordability multiplier. Effective demand is the number of potential buyers still willing/able to purchase at the current price level. If a segment has no active offer, its potential buyer pool and unmet opportunity are preserved.

QuarterSnapshot exposes the market-size index, total potential buyers and aggregate purchase budget. SegmentQuarterResult exposes potential buyers, average buyer budget, aggregate budget and affordability. The Simulation Lab displays these metrics by segment.

MarketEconomy contains deterministic, testable formulas for:
- segment affordability using exponential price elasticity;
- age-based model attractiveness, with a lower bound;
- specialist maturity with diminishing and bounded returns;
- effective product quality and production-cost ratio from segment experience.

CompanyState tracks model age, refresh count and segment experience. Experience accrues from actual sales relative to a capacity benchmark. The engine can fund an intermediate facelift and a more expensive full generation refresh only when liquidity permits. Refresh cost is included in quarterly operating profit. Product age and specialist maturity influence the offer score. Quarter and final snapshots expose product lifecycle metrics.

Batch summaries now include average potential buyers, market purchase budget, player model age, refresh count and specialist experience. These are observability metrics for comparing strategies, not independent balance goals.


Segment economics also include an initial buyer-budget multiplier, fixed-overhead multiplier and product-development cost multiplier. Average segment budget is reference price × segment budget multiplier × common purchasing-power index × segment-specific budget index. Fixed operating costs and facelift/full-generation costs are scaled by segment complexity. Strategy production-cost ratios now reflect economies of scale in mass production and the higher relative manufacturing complexity of sport/premium products.


Segment preference weights also include a bounded household-income sensitivity multiplier. Value segments gain relative weight when the common purchasing-power index is below 1.0; sport/premium gain weight when it rises above 1.0. This changes the split of the potential buyer pool, not the independent buyer-volume cycle.


## Целевая доменная модель — долгосрочное направление (не реализовано)

Текущий прототип намеренно использует компактное состояние компании с одним фокусным сегментом и упрощённым профилем продукта. Этого достаточно для экспериментов с рынком, но недостаточно для полноценной игры. Перед добавлением корпоративных и портфельных механик нужно разделить следующие понятия.

### Основные сущности

- **Company / LegalEntity** — юридическая и финансовая граница: деньги, долг, обязательства, контракты, активы, статус и отчётность.
- **Brand** — имя и идентичность, известность, репутация, удовлетворённость и лояльность по сегментам/регионам.
- **VehicleModel / ProductProgram** — поколение модели, целевые сегменты, характеристики, цена, этап разработки, жизненный цикл и продажи.
- **Factory / ProductionAsset** — мощность, технологические возможности, загрузка, постоянные расходы, обслуживание, расположение и форма владения.
- **EngineeringProject** — объём работ, инженерные ресурсы, этапы, график, бюджет, прототипы, инженерный результат и риск запуска.
- **TechnologyAsset / IPAsset** — платформа, силовая установка, батарея, ПО, патенты, права владения, лицензии, роялти и срок действия.
- **RacingTeam** — серия, владение, инфраструктура, персонал, бюджет, результаты, спонсорские/технические контракты и связь с брендами.
- **Shareholder / EquityStake** — доля владения, право голоса, дивидендные права и история передачи долей.
- **Loan / FinancingContract** — сумма, ставка, срок, график погашения, обеспечение, ковенанты и кредитор.
- **ManagementPolicy / Executive** — вектор стратегической политики, делегированные полномочия и ручные переопределения.
- **CommercialContract** — контрактное производство, лицензирование, спонсорство, поставки, сервис и внутригрупповые соглашения.

### Границы и инварианты

1. Деньги компании не являются деньгами акционера. Владение, голосование, дивиденды и денежные переводы разделены.
2. Лояльность относится к бренду и рыночному контексту, а не автоматически к юридическому владельцу.
3. Разработка продукта отделена от производства; владение IP — от лицензии на использование.
4. Завод — актив с мощностью и затратами, а не синоним компании.
5. Компания может иметь несколько брендов, моделей, заводов и проектов; несколько компаний могут участвовать в одной продуктовой или производственной цепочке через контракты.
6. AI использует только информацию, доступную на его уровне исследований/разведки, и не читает скрытое будущее.
7. Гоночные результаты влияют на бренд/инженерное состояние через задержанные и ограниченные причинные эффекты, а не произвольный бонус продаж.
8. Финансирование представлено контрактными денежными потоками и обязательствами, а не одноразовой корректировкой cash.

### Миграция от прототипа

Не заменять текущий движок спекулятивной полной корпоративной архитектурой за одну задачу. Вводить концепции небольшими срезами:

1. Выделить состояние бренда из текущего профиля компании, сохранив адаптер для текущей схемы «одна компания — один бренд/продукт».
2. Ввести портфель продуктов и предложения по сегментам, не меняя в той же задаче контракт распределения спроса.
3. Добавить явные денежные потоки и долговые контракты до внедрения акционерного капитала и групп компаний.
4. Добавить заводы и распределение производства после того, как спрос на продукты и финансовый учёт компании независимо наблюдаемы.
5. Добавлять собственность, дочерние компании и M&A после появления устойчивых идентификаторов юридических лиц, активов, контрактов и денежных потоков.
6. Добавлять автоспорт отдельной подсистемой с явными связями через спонсорство, IP и влияние на бренд.

Ядро симуляции остаётся детерминированным Kotlin/JVM и независимым от Android. Доменные сервисы должны быть чистыми/тестируемыми, где это возможно; переходы состояния — явными и квартальными. Публичные снимки должны раскрывать достаточно данных для UI и batch-анализа, не отдавая изменяемое внутреннее состояние.

### Первые кандидаты для реализации

Первыми игровыми механиками следует выбирать те, которые переиспользуют текущее состояние рынка и дают игроку осмысленные решения. Предварительный порядок: (a) известность/репутация/лояльность бренда, (b) доступные игроку исследования рынка и разведка конкурентов, (c) ручное управление ценой/производством/обновлением моделей, (d) policy-driven AI, затем (e) кредиты и параллельная разработка. Порядок предварительный и пересматривается после экспериментов.


## Brand subsystem — prototype 0.7.0 foundation

BrandState is an internal domain value owned by a company in the current one-company/one-brand prototype. It contains awareness, reputation, satisfaction and loyalty by MarketSegment.

BrandEconomy contains pure deterministic initialization, quarterly transition and segment appeal formulas. The engine advances brand state after sales/cash calculations, so the resulting state affects offer attractiveness from the next quarter. CompanyQuarterResult and CompanyFinalState expose the separate values; the legacy brandStrength field is retained as a derived compatibility aggregate.

The first transition uses only signals currently represented in the model: marketing spend, units sold, actual demand, product quality, model freshness and price relative to the segment reference price. It does not invent reliability, warranty, reviews or service-network data. Add those later as explicit product/after-sales systems and then connect them to BrandEconomy.

Brand loyalty is stored by segment now, even though a company currently operates one focus segment. This permits strategic pivots to retain historical loyalty in the former segment while building a new relationship in the target segment. It is not yet a multi-brand or multi-product implementation.



### Awareness saturation and validation

The current awareness transition applies diminishing returns as awareness approaches its upper bound, plus a small sales-visibility contribution and baseline decay. The signal remains bounded and does not grow linearly without limit. This is a prototype-level recognition model, not regional survey sampling or a detailed advertising-reach simulation.

Validated branch commit `68d7e089df977eedbb7fce2c0670d48e23940096` passed JVM tests, both batch matrices (360 × 25-year and 216 × 100-year runs), Android debug APK build and artifact upload in CI run #53151539307. Batch outputs include all four brand metrics. The experiment exposed increased long-horizon PREMIUM insolvency risk, particularly under high volatility; see `docs/MARKET_MODEL_EXPERIMENTS.md`. This remains an open calibration issue, not a reason to add arbitrary outcome modifiers.



## Director management and external market regimes — prototype 0.8.0

### Director state and decision boundaries

`DirectorTraits` is an immutable normalized vector with market insight, operational discipline, financial discipline, adaptability, product vision, risk tolerance and commercial skill. `DirectorArchetype` defines player-selectable presets; AI companies receive a seeded archetype and small seeded trait variation.

`DirectorEconomy` is a pure formula layer. It does not award arbitrary cash or manipulate bankruptcy checks. It changes:
- forecast error band through market insight;
- target inventory buffer through risk tolerance and discipline;
- variable production cost through operational discipline;
- fixed overhead through financial discipline;
- price response and AI pivot thresholds/probability through adaptability;
- refresh liquidity reserve, cost and quality improvement through finance/risk/product vision;
- brand marketing effectiveness through commercial skill.

The engine stores archetype and trait vector on each company and exposes them in quarterly/final snapshots. AI pivot decisions remain gated by observed losses, liquidity and segment opportunity. Player director is selected through SimulationConfig/Simulation Lab; automatic CEO succession and evolving traits are not implemented yet.

### Slow market regimes

`MarketRegime` provides deterministic targets for:
- economic purchasing power;
- input costs;
- segment preference trends.

Each cycle has a seeded random phase and period. The engine moves current market state gradually toward these targets and applies bounded noise/events. Segment preference targets are shifted additively and normalized later with the other preference multipliers, allowing every segment to lead during some phase without hard-coding a permanent winner. Input cost affects production and inventory carrying costs. Quarter snapshots expose the current economic, input-cost and structural-trend indices.

### Validation diagnostics

Batch summaries are keyed by strategy, director archetype, research level and volatility. In addition to bankruptcy and median cash, they report peak-to-trough player cash drawdown and worst quarterly operating profit. These metrics help identify companies that survive but undergo severe downturns. Coefficients and outcome distribution must be reviewed through fixed-seed matrix experiments before being considered balanced.



## Prototype 0.8.0 validation — directors and slow market regimes

CI run #53154596613 passed all jobs at code commit `9415c78dd47973e59fea0f179dd859e42c505c4d`: JVM tests, baseline 25-year matrix (360 runs), baseline 100-year matrix (216 runs), director sensitivity matrix (504 runs), Android debug APK and artifact upload.

The director matrix has 252 summary cells (6 strategy profiles × 7 archetypes × 2 research levels × 3 volatility levels), two seeds per cell. Public quarter/final snapshots expose director archetype and trait vector; quarter snapshots expose the economic, input-cost and segment-trend indices. Batch output records cash peak-to-trough drawdown and worst quarterly operating profit.

Initial results show bankruptcies in every strategic profile when aggregated across director archetypes, while several profiles survive under disciplined/turnaround management. Some director profiles are very extreme in this sample (RECKLESS_PROMOTER 72/72 bankrupt; FINANCIAL_STEWARD and TURNAROUND_SPECIALIST 0/72). The sample is too small to treat these rates as calibrated probabilities. Long-run preference rotation test (70 years, seed 90817) confirms that each of the five segments becomes the top preference at least once.

The model is not yet a full management game: player director is selected at simulation start, CEO succession is not present, and player strategic pivots/manual operating decisions remain future work. The current director vector is a deterministic management policy affecting observable decisions, not direct cash grants or bankruptcy odds.

## Player management plans and director proposals

### Modes and planning horizons

The player's company has one explicit management mode:

- `MANUAL`: no director is assigned. The player authors and submits annual and quarterly plans directly. The engine does not create director recommendations or silently choose values. The UI may prefill a draft from the previous period, but the player must submit it.
- `DIRECTOR_ASSISTED`: a player-appointed director proposes a plan at the start of each game year and every quarter. The player may accept it unchanged, edit it and approve the edited version, or reject it and submit a manual plan. The director does not execute a player-company plan without player approval in the initial design.

Use two typed planning horizons rather than one unstructured bag of settings:

- `AnnualManagementPlan`: strategy, segment priorities, product/R&D priorities, annual spending envelopes, capacity/investment priorities, liquidity reserve and financing guardrails.
- `QuarterlyOperatingPlan`: executable near-term decisions such as prices, production volumes, target inventory, quarterly marketing allocation and eligible project/investment actions.

The annual plan constrains quarterly plans. A quarterly proposal that exceeds an approved annual envelope must carry an explicit variance and require confirmation to revise the annual plan. The first prototype can map these fields onto its existing single-product company model; later systems can extend the same contracts to multiple products, factories and loans.

### Domain components

Introduce the following pure domain concepts incrementally:

- `ManagementMode` and `PlanningHorizon` — selected mode and annual/quarterly scope.
- `AnnualManagementPlan` and `QuarterlyOperatingPlan` — typed proposed/approved values.
- `DecisionContext` — immutable view of company, market, previous plan, approved annual limits and information available at the selected research level.
- `DecisionProposal<TPlan>` — proposal ID, company ID, period, director profile, based-on state/version, plan values, rationale, forecast ranges, confidence and validation warnings.
- `ProposalStatus` — `PROPOSED`, `ACCEPTED`, `MODIFIED_AND_ACCEPTED` or `REJECTED`.
- `ApprovedManagementPlan` — immutable plan snapshot passed to the simulation step, with source (director proposal or manual input) and approval history.
- `PlanValidationResult` — feasibility status plus field-specific errors/warnings; validation must not silently clamp or rewrite player choices.

### Services and data flow

Keep the proposal process outside Android and separate it from economic execution:

1. `DecisionContextFactory` builds an immutable context from the current simulation state and permitted information.
2. `DirectorDecisionPolicy` creates an annual or quarterly proposal using the director's traits/archetype, the current plan and available context. Given the same context, director profile and seed, proposal generation must be reproducible.
3. `ManagementPlanValidator` verifies budgets, liquidity, production capacity, project prerequisites and contractual obligations.
4. The player-facing layer displays the proposal and collects acceptance, edits or rejection. This layer belongs in the app, not in `simulation-core`.
5. The accepted values become an immutable `ApprovedManagementPlan`.
6. `ManagementPlanExecutor` maps the approved plan into the inputs consumed by the ordinary quarterly simulation. Manual and director-assisted plans use this same executor and the same economic formulas.
7. The quarter result records the approved plan alongside actual outcomes so reports can compare plan with fact.

AI companies use the same policy/validation/execution contracts but automatically approve their generated plan according to their own policy. There must not be a second, economically different AI-only execution path.

### Director trait migration

The current prototype's `DirectorEconomy` already applies traits to forecast accuracy, inventory, costs, refresh decisions, marketing and AI pivots. Do not remove these mechanisms in a single change. Before adding player-facing proposal generation, classify each existing trait effect as either:

- **decision formation** — changes the values selected in the proposed plan (for example target inventory, price reaction or investment reserve); or
- **execution capability** — changes a measurable operational outcome that is not already represented by a plan choice.

A trait must not influence the same outcome twice through both proposal values and a direct execution modifier. Keep a compatibility adapter while migrating, and use focused tests to prove that manual plans are not secretly modified by an unassigned director.

### State transitions and persistence

A proposal is not an executable order. The only valid transition into execution is through an approved plan. Store the proposal revision, player edits, final approved values, source and period. Rejected proposals remain in history but never reach the engine. A saved game must preserve approved plans and decision history so continuing a game is deterministic and auditable.

### Required tests

- identical context, director profile and seed produce identical proposals;
- `MANUAL` mode creates no director proposal and requires a valid player-authored plan;
- accepting a proposal unchanged produces the same approved values;
- editing one field changes only the intended plan field;
- rejecting a proposal cannot affect company state;
- invalid budgets/capacity/prerequisites are reported and are not silently corrected;
- manual and director-assisted approved plans pass through the same executor;
- AI approval does not bypass validation;
- proposals use only information visible at the configured research level and never read future market outcomes.



## Director succession and appointment history

`SimulationConfig.playerDirectorAppointments` is a chronological list of one-based `DirectorAppointment(year, quarter, archetype)` entries. The engine validates that appointments fall within the simulation horizon, are sorted chronologically and do not contain two appointments in the same quarter.

At the beginning of each configured quarter, before product refresh, pricing, forecasting and production planning, the active player company adopts the selected `DirectorArchetype` and its standard `DirectorTraits`. All management formulas for that quarter use the replacement profile. AI directors remain unchanged by player appointments. An appointment scheduled after player insolvency is ignored.

`QuarterSnapshot.playerDirectorChange` records the old and new archetypes for the quarter in which the appointment occurs. The regular company snapshot continues to expose the director active in each quarter, and `CompanyFinalState` exposes the latest director. Because past snapshots are immutable, changing a manager cannot rewrite historical quarter outcomes, brand state or financial records.

The Simulation Lab supports scheduling a replacement during a run and displays the effective quarter plus the transition history. The core config supports multiple appointments for repeatable experiments; the initial UI exposes one appointment per run as a focused first step. A future interactive game session should use the same quarter-boundary transition when the player confirms a new appointment for the next eligible quarter.

The first version switches between existing archetype presets only. No executive hiring/termination fees are modeled until employment contracts and executive compensation exist. This feature changes future management behavior; it does not retroactively grant or remove cash, brand value, product quality or other company state.

Tests cover exact activation boundaries, sequential changes, historical retention, deterministic replay, and invalid/out-of-order/duplicate appointments.


## Management plan contracts — first core slice

The first management-plan implementation adds explicit immutable contracts without replacing the existing simulation's automatic decisions yet.

- `ManagementMode` records whether the player's decisions are manual or director-assisted.
- `PlanningPeriod` uses one-based in-game year/quarter values.
- `AnnualManagementPlan` contains strategic focus, market-research level, annual spending ceilings and a minimum cash reserve.
- `QuarterlyOperatingPlan` contains a price multiplier, planned production, target inventory and quarterly spending allocation.
- `ManagementPlanContext` supplies the current quarter, cash, available production capacity and year-to-date spending.
- `DecisionProposal` captures the director archetype, proposed annual/quarterly values, rationale and confidence.
- `DecisionProposalWorkflow` supports accepting unchanged, editing and accepting, or rejecting. A rejected proposal never creates an approved plan.
- `ApprovedManagementPlan` carries the same plan values with an audit source: player manual, player-approved director proposal or AI policy.
- `ManagementPlanValidator` reports errors and warnings without silently changing submitted values.
- `ManagementPlanExecutor.prepareExecution` converts any valid approved plan into `ExecutableManagementOrders`. It does not branch on approval source; source is retained only as audit metadata.

Annual budget validation includes year-to-date plus current-quarter allocations. Production cannot exceed current capacity. The validator rejects negative/non-finite costs, infeasible price multipliers, invalid periods and spending beyond current cash. Falling below the desired cash reserve is a warning rather than an automatic rejection, allowing a player to knowingly accept liquidity risk.

This first slice is deliberately not yet wired into `SimulationEngine.run`: the existing prototype still calculates prices, production and marketing automatically. The new orders establish the shared boundary to be connected in a separate task, after the contract and edge cases are validated. This keeps current benchmark results unchanged.


Market-research subscription is a distinct spending category from product R&D. The quarterly plan must allocate exactly the selected `MarketResearchLevel.quarterlyCost`; that amount is included in year-to-date annual-budget checks and current-cash feasibility. This prevents a plan from choosing a paid research tier while omitting its recurring cost.


## Management plan execution bridge

`SimulationConfig.playerApprovedManagementPlans` is an optional chronological schedule keyed by `PlanningPeriod`. Configuration validation rejects duplicate/out-of-horizon quarters, mismatched annual/quarterly years, and inconsistent copies of the annual plan within the same year.

At a scheduled quarter boundary, `SimulationEngine` builds a `ManagementPlanContext` from the active player's cash, known event-adjusted capacity, current focus and year-to-date marketing/research expenses. `ManagementPlanExecutor` is the only conversion from `ApprovedManagementPlan` to `ExecutableManagementOrders`. If validation fails, the simulation stops with issue codes. If it succeeds, the engine applies the typed orders to price, planned production, marketing expense and research level/expense. Production can still be reduced by a genuinely unexpected current-quarter supply event. The selected research tier is persisted on company state and determines subsequent forecast accuracy and recurring cost.

`ManagementPlanQuarterSnapshot` is the immutable audit projection attached to `CompanyQuarterResult`; actual price and operating metrics remain separate result fields. This keeps plan values distinct from realized outcomes.

This first adapter only executes currently modeled actions for the player company. It rejects a focus change and positive R&D/capital-investment allocations because the prototype has no product-pivot, engineering-project or factory-investment executor. Empty schedules do not enter the new execution path and preserve the existing simulation behavior. AI plans and director-generated proposals remain unconnected until their deterministic policy generators and common execution adapter are implemented.
