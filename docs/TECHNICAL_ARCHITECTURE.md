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

Каждый вызов создаёт новое изолированное состояние и собственный seeded random generator. Одинаковые config + seed + версия engine должны давать одинаковые результаты.

## Prototype data

Пять сегментов: budget, family, SUV, sport, premium.

Prototype market state includes a macro purchasing-power index, persistent segment preference weights, and an optional time-limited market event. Event families include recession, fuel-price shock, supply-chain crisis, export boom, consumer boom, and sports trend. Forecast accuracy depends on `MarketResearchLevel`; the production plan is based on a noisy estimate rather than the realized demand.

Компания содержит ID, имя, флаг игрока, фокус-сегмент, деньги, бренд, цену, качество, себестоимость, мощность, склад, статус и историю финансов.

Квартальный снимок содержит год/квартал, спрос и неудовлетворённый спрос по сегментам, индекс покупательской способности, событие рынка, число активных компаний, новые фирмы/банкротства, денежные остатки игрока и действующей отрасли, складские запасы и показатели каждой компании.

`BatchSimulationRunner` агрегирует по сценариям долю банкротств игрока, медианные денежные остатки, среднее число активных компаний/входов/банкротств/событий и средний объём запасов.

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
