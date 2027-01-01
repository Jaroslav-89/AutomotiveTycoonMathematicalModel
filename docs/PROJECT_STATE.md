# Project State

**Последнее обновление:** 2027-01-01  
**Репозиторий:** https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel  
**Интеграционная ветка:** `dev`  
**Статус:** первый технический прототип создаётся; формулы пока экспериментальные.

## Для нового чата

1. Прочитать `README.md`, `docs/GAME_DESIGN.md`, `docs/TECHNICAL_ARCHITECTURE.md`, `docs/DEVELOPMENT_WORKFLOW.md`.
2. Проверить последние коммиты, ветку `dev`, PR и CI.
3. Не повторять вопросы, уже описанные здесь.
4. После каждой задачи обновлять этот файл и соответствующую документацию.
5. Разделять реально протестированное и предполагаемое.

## Решения

- Kotlin/JVM для независимого экономического ядра.
- Jetpack Compose для Android исследовательского интерфейса.
- Четыре квартала на игровой год.
- Динамический рынок, AI-компании, новые участники и банкротства.
- Все эксперименты имеют random seed и должны воспроизводиться.
- `dev` — интеграционная ветка; feature-ветки создаются от неё и возвращаются PR в `dev`.

## Структура первого прототипа

- `simulation-core`: модели и квартальная симуляция;
- `simulation-runner`: CLI и CSV отчёты;
- `app`: Android Compose панель параметров и результатов;
- автоматические тесты и GitHub Actions CI.

Первая модель упрощена: одна модель на компанию, пять сегментов, цена/качество/бренд, производство и запасы, спрос, денежный поток, новые фирмы и проверки банкротства. Это не готовая и не сбалансированная игровая экономика.

## Проверка CI — 2027-01-01

Для исходного прототипа на коммите `0d2c6b374f26bc1b94a20cbc7782f6223ea616af` GitHub Actions workflow #7:
- Checkout, JDK 17, установка Android SDK и Gradle 9.6.0 — успешно.
- `:simulation-core:test` и `:simulation-runner:test` — шаг JVM-тестов завершился успешно.
- `:app:assembleDebug` — на момент последней проверки ещё выполнялся; успешная сборка APK пока не подтверждена.
- Workflow: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53131808344

Первоначальная ошибка CI была в установке устаревшего SDK-пакета `tools`; workflow изменён на явные `platform-tools`, `platforms;android-36` и `build-tools;36.0.0`.

## Результаты CI и исправления Android-сборки — 2027-01-01

- На версии ядра до последних UI-исправлений шаг `:simulation-core:test` проходил успешно.
- Android CI сначала выявил, что Compose BOM 2026.09.00 включает библиотеки, требующие compile SDK 37 (API 37.0), тогда как приложение было настроено на 36. Поэтому `compileSdk` изменён на 37. `targetSdk` оставлен 36, чтобы не включать runtime behavior changes API 37 автоматически.
- Исправлены ошибки Compose: убран недоступный импорт `weight`, параметры `demandVolatility` и `annualEntryProbability` конвертируются из Float в Double.
- Workflow устанавливает Android SDK Platform 37.0 и Build Tools 36.0.0. Успешная сборка APK ещё не подтверждена; последняя проверяемая CI попытка #14: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53132108122 (на момент фиксации документирования выполнялась).

## Следующая работа

1. Проверить CI на `dev`, исправить ошибки Gradle/Compose, если они возникнут.
2. Запустить сценарии на 25, 50 и 100 лет с разными seed.
3. Проверить воспроизводимость, finite-значения, календарь и запасы.
4. Изучить, не доминирует ли одна стратегия, не исчезают ли или не накапливаются ли компании без контроля.
5. Добавить пакетный runner с агрегированием нескольких seed.
6. Затем усложнять формулы спроса и стратегию AI.

## Не считать готовым

- Коэффициенты и баланс спроса/предложения не валидированы.
- Поведение AI упрощено.
- Android приложение — лаборатория разработчика, не финальный игровой UI.
- Кредиты, компоненты, IPO, акции, холдинг и поглощения описаны в GDD, но ещё не являются реализованными игровыми системами.
- Сборка не подтверждена до успешного CI run.

## Журнал

### 2027-01-01 — Инициализация
- Создан репозиторий и интеграционная ветка `dev`.
- Зафиксирован стек Kotlin/JVM + Jetpack Compose.
- Добавляются дизайн, архитектурная документация, минимальная симуляция, Android-панель, CLI и CI.
- Требуется проверить реальную сборку через CI.


## Обновление модели 0.3 — 2027-01-01

Новая работа ведётся в feature-ветке `feature/market-dynamics-and-batch-lab`, созданной от актуальной `dev`. Она ещё не слита в `dev`.

Добавлено/изменено в этой ветке:
- `MarketResearchLevel`: четыре уровня платного исследования, разная точность прогноза и квартальная стоимость.
- Макроиндекс покупательской способности с инерцией и возвратом к нормальному уровню.
- Постепенное изменение предпочтений сегментов.
- Шесть положительных/отрицательных временных событий.
- Производство на основании неточного прогноза, с учётом складов, дефицита мощностей и расходов на хранение.
- Более существенные постоянные расходы и финансовые условия банкротства.
- Вход новых производителей зависит от неудовлетворённого спроса и насыщенности; предельное число компаний повышено до 50 и является защитным ограничением.
- AI может сменить сегмент после длительных убытков при более привлекательной возможности.
- Снимки квартала содержат purchasing power, playerCash, industryCash, industryInventory и marketEvent.
- Android UI добавляет выбор уровня исследования и вероятность крупных событий, показывает события и отдельный график денежных остатков игрока и действующих компаний отрасли.
- Добавлен `BatchSimulationRunner`, который сравнивает стратегию × уровень исследования × волатильность × seed.
- CLI понимает команду `batch` и записывает `batch-summary.csv`.
- CI запускает пакетную матрицу и сохраняет CSV вместе с APK.

### Проверка этой feature-ветки
На момент последнего обновления код и документация добавлены, но CI новой версии ещё должен подтвердить компиляцию и поведение. Следить за PR/Actions:
- JVM unit tests;
- пакетная матрица;
- Android debug APK;
- CSV artifact.

### Следующие действия
1. Дождаться CI на feature-ветке и исправить ошибки компиляции/тестов.
2. Скачать/прочитать `batch-summary.csv` и оценить фактическую частоту банкротств, распределение денежных остатков, вход/выход компаний и влияние исследований.
3. Скорректировать коэффициенты по результатам матрицы, а не произвольными догадками.
4. Создать PR в `dev` после успешных проверок.
5. После интеграции запустить расширенную серию seed (не менее 20 на ключевую комбинацию) и сохранить baseline отчёт.

### Важные ограничения модели 0.3
- Это всё ещё прототип одной модели на компанию; игрок пока не управляет отдельными решениями по кварталам.
- Исследовательский уровень и стратегия игрока фиксируются на весь прогон, чтобы сравнивать сценарии.
- AI pivot упрощён и не является полноценным конструктором новой модели.
- Денежный баланс — денежные средства, а не net worth/valuation.
- Численные коэффициенты не считаются сбалансированными, пока не изучен CSV по нескольким seed.


## Model 0.4 — verified baseline and long-run experiment

### Confirmed successful baseline
Feature branch commit `b3f9920b5d3889746626ebc2658901f5ada7e596` passed:
- JVM unit tests;
- 360-simulation 25-year batch matrix;
- Android debug APK build;
- artifact upload.

Workflow #57: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53137884986

Actual 25-year batch results (five seeds per strategy/research/volatility cell):
- 360 runs completed.
- 2 player bankruptcies / 360 runs (0.56%).
- 3.39 total company bankruptcies per run on average.
- 6.92 major market events per run on average.
- Research materially lowered raw forecast MAE: median over scenario cells about 3,129 units with no research, 2,314 BASIC, 1,439 ADVANCED, 879 PREMIUM.
- Median player cash remained highly uneven by strategy: approximately $575m MASS_MARKET, $1.18bn FAMILY, $1.29bn SUV, $2.11bn SPORT, $3.33bn PREMIUM and $1.07bn NICHE.
- Premium remains the strongest strategy over the tested 25-year horizon. The model is not balanced yet.
- Player insolvency occurred in only two high-volatility mass-market combinations; the stress test also verifies that a low-capital player can fail in a persistently too-small market.

### Changes after that verified build
- Batch metric changed from raw MAE in units to relative forecast error rate (MAPE-style).
- Android lab exposes quarterly market size and starting player capital.
- CLI accepts optional batch CSV output filename.
- CI is being extended with a separate 100-year strategy-persistence matrix so long-run dominance can be measured.
- These later changes still require a successful CI run before they can be considered verified.

### Current feature branch
`feature/market-dynamics-and-batch-lab`, Draft PR #1 → `dev`.
Current latest commits should be checked directly in GitHub; do not assume the previous successful b3f992 build covers newer commits.

### Next tasks
1. Confirm CI on the current HEAD after adding 25-year and 100-year outputs.
2. Inspect both CSV artifacts.
3. Compare 25-year vs 100-year cash rankings and bankruptcy rates. If premium remains dominant, investigate product lifecycle, capital intensity, recession sensitivity, premium demand saturation, and entrant response.
4. Confirm MAPE falls monotonically with research tier across strategy/volatility cells, then assess whether research costs are appropriately valued.
5. Keep PR in Draft until both matrices and APK succeed and the result has been reviewed.


## Статус после добавления 100-летней матрицы — 2027-01-01

Текущий HEAD feature-ветки на момент записи: `1bac6f83c5c69853f094677d47fdf8c263ad0bda`.

CI для текущего HEAD:
- Push workflow #74: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53138521538
- PR workflow #75: https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53138523359
- На момент записи PR workflow прошёл checkout/JDK/Android SDK/Gradle и выполняет JVM-тесты. Пакетные матрицы и Android APK ещё не подтверждены на этом HEAD.

### Новая CI-матрица (после успешного baseline #57)

CI теперь должен формировать:
1. `batch-summary-25y.csv`: 25 лет, 10 компаний, 6 стратегий × 4 исследования × 3 уровня волатильности × 5 seed = 360 запусков.
2. `batch-summary-100y.csv`: 100 лет, 10 компаний, 6 стратегий × 4 исследования × один уровень волатильности (0.25) × 3 seed = 72 запуска.

Для каждой ячейки batch summary содержит медианные денежные остатки игрока/отрасли, частоту банкротств игрока, средние входы/банкротства/события/непроданные запасы и относительную ошибку прогноза игрока.

После CI обязательно открыть оба CSV. Главный вопрос 100-летнего теста: сохраняет ли премиальная стратегия чрезмерное преимущество, или многолетние циклы спроса, новые фирмы и ошибочные прогнозы меняют расстановку сил.

### Подтверждённый baseline модели 0.4
Успешная сборка и 360-run матрица на commit `b3f9920b5d3889746626ebc2658901f5ada7e596`:
https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53137884986

Результаты подробно записаны в `docs/MARKET_MODEL_EXPERIMENTS.md`. Эта сборка предшествует относительному MAPE и 100-летней матрице; её artifact не считать APK текущего HEAD.


## Финальные результаты модели 0.5 — 2027-01-01

**Текущий HEAD feature-ветки:** `fb28de2e6a14299712cfce1ca7fd7bc8476b2207`  
**Draft PR:** https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/pull/1  
**CI:** push workflow #76 и PR workflow #77 завершились успешно:
- https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53138618736
- https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53138627030

Проверки включали JVM unit-тесты, 25-летнюю матрицу на 360 запусков, 100-летнюю матрицу на 72 запуска, Android debug APK и загрузку артефактов.

### Фактические выводы
- 25 лет: 2 банкротства игрока из 360 запусков (0.56%); в среднем 3.39 банкротства всех компаний на прогон.
- 100 лет: 0 банкротств игрока из 72 прогонов; в среднем 20.11 банкротства компаний и 26.06 новых участников на прогон.
- Относительная ошибка прогноза игрока снижается с ~40% без исследования до ~12% при PREMIUM.
- PREMIUM остаётся чрезмерно прибыльной стратегией: медианный остаток игрока около $3.33bn после 25 лет и $15.02bn после 100 лет, тогда как MASS_MARKET показывает около $0.58bn и $2.68bn соответственно.
- Подробная таблица — `docs/MARKET_MODEL_EXPERIMENTS.md`.

### Текущие артефакты CI
Последний успешный debug artifact создан workflow #76:
https://github.com/Jaroslav-89/AutomotiveTycoonMathematicalModel/actions/runs/53138618736
Внутри:
- `app/build/outputs/apk/debug/app-debug.apk`;
- `batch-summary-25y.csv`;
- `batch-summary-100y.csv`.

### Что делать дальше
1. Не сливать PR автоматически: он остаётся Draft до следующего этапа балансировки и пользовательского теста APK.
2. Исправлять не «частоту банкротств как число», а причины устойчивой сверхдоходности PREMIUM: старение/обновление моделей, насыщение премиального спроса, более высокая сложность и стоимость премиальных проектов, реакция конкурентов и технологические сдвиги.
3. Добавить чувствительность цены/спроса и динамическое старение модельного ряда.
4. Проверить, чтобы исследования рынка влияли на производственные решения, но не были обязательным налогом на выживание.
5. После каждой следующей балансировочной итерации запускать идентичные seed-наборы и сравнивать 25-летний/100-летний CSV.


## Анализ причины PREMIUM-доминирования — следующий экономический этап

Проверка формулы `SimulationEngine` после успешных матриц показала: цена влияет на долю компании внутри сегмента, но не на общий объём спроса самого сегмента. Значит, премиальный рынок не теряет потенциальных покупателей при общем росте цен. Это вероятная структурная причина чрезмерного преимущества PREMIUM, подтверждённая текущим порядком расчёта.

Следующая задача после этой исследовательской итерации:
1. Добавить сегментную ценовую эластичность/доступность: высокая средняя цена уменьшает общий объём покупателей сегмента, хотя PREMIUM должен быть менее эластичным, но не абсолютно неэластичным.
2. Добавить старение модели и постепенное снижение её привлекательности, пока производитель не выпустит обновление/новое поколение.
3. Учесть регулярные расходы на обновление и поддержание премиального позиционирования.
4. Повторить идентичные 25- и 100-летние матрицы на прежних seed и сравнить изменение cash ranking, bankruptcy, MAPE и inventory.

Не пытаться достигнуть баланса простым искусственным увеличением вероятности банкротства.
