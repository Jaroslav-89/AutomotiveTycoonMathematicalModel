package com.jaroapps.automotivetycoon.sim

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Quarterly automotive market simulation.
 *
 * The order of operations is deliberate:
 * 1. Companies observe the previous market state and plan production.
 * 2. Macro conditions and unexpected events update the real market.
 * 3. Buyers are allocated among competing offers.
 * 4. Inventory, sales, costs, cash and solvency are calculated.
 *
 * Paid research narrows the forecasting error band. It cannot remove the
 * surprise caused by a new event or a sudden macroeconomic change.
 */
class SimulationEngine {

    private data class CompanyState(
        val id: String,
        val name: String,
        val isPlayer: Boolean,
        var focus: MarketSegment,
        var quality: Double,
        var priceMultiplier: Double,
        var productionCostRatio: Double,
        var price: Double,
        var capacity: Int,
        var cash: Double,
        var brand: BrandState,
        var directorArchetype: DirectorArchetype,
        var directorTraits: DirectorTraits,
        var forecastAccuracy: Double,
        var marketResearchLevel: MarketResearchLevel = MarketResearchLevel.ADVANCED,
        var inventory: Int = 0,
        var modelAgeQuarters: Int = 0,
        var modelRefreshCount: Int = 0,
        val specializationExperienceYears: MutableMap<MarketSegment, Double> =
            MarketSegment.values().associateWith { 0.0 }.toMutableMap(),
        var lossStreak: Int = 0,
        var active: Boolean = true,
        var cumulativeRevenue: Double = 0.0,
        var cumulativeUnitsSold: Long = 0,
        var latestMarketShare: Double = 0.0
    )

    private data class ActiveEvent(
        val type: MarketEventType,
        val severity: Double,
        var remainingQuarters: Int
    )

    private data class CompanyForecast(
        val company: CompanyState,
        val expectedDemand: Double,
        val forecastDemand: Double,
        val plannedProduction: Int,
        val modelRefreshExpense: Double
    )

    private val competitorNames = listOf(
        "Aozora Motors", "Rheinwerk", "Scuderia Vellari", "Nordmark Automotive",
        "Voltara", "Atlas Mobility", "Crown Automotive", "Eastline Motors",
        "Vantage Works", "Orion Mobility", "Pioneer Auto", "Silverpeak Motors",
        "Meridian Automotive", "Kestrel Motors", "Northstar Vehicles",
        "Westbridge Auto", "Cobalt Motors", "Summit Automotive", "Redwood Mobility"
    )

    fun run(config: SimulationConfig): SimulationResult {
        val random = Random(config.randomSeed)
        var nextCompanyNumber = 0
        // Buyer volume and spendable money are independent state variables.
        var purchasingPower = 1.0
        var marketSizeIndex = 1.0
        var marketCyclePhase = random.nextDouble(0.0, 2.0 * PI)
        val marketCyclePeriodQuarters = random.nextInt(24, 41).toDouble()
        var economicCyclePhase = random.nextDouble(0.0, 2.0 * PI)
        val economicCyclePeriodQuarters = random.nextInt(44, 73).toDouble()
        var inputCostPhase = random.nextDouble(0.0, 2.0 * PI)
        val inputCostPeriodQuarters = random.nextInt(40, 77).toDouble()
        var structuralPreferencePhase = random.nextDouble(0.0, 2.0 * PI)
        val structuralPreferencePeriodQuarters = random.nextInt(72, 121).toDouble()
        var inputCostIndex = 1.0
        var totalEntrants = 0
        var totalBankruptcies = 0
        var totalMarketEvents = 0
        var activeEvent: ActiveEvent? = null

        val preferenceWeights = MarketSegment.values()
            .associateWith { it.initialDemandWeight }
            .toMutableMap()
        val segmentBudgetIndices = MarketSegment.values()
            .associateWith { 1.0 }
            .toMutableMap()

        // Forecasts use observed demand from prior quarters, never the current
        // quarter's realized demand. Initial demand is the only prior information
        // available during the first turn.
        var olderSegmentDemand: Map<MarketSegment, Int> = MarketSegment.values().associateWith { segment ->
            (config.baseQuarterlyDemand * segment.initialDemandWeight).toInt()
        }
        var previousSegmentDemand: Map<MarketSegment, Int> = olderSegmentDemand

        fun createCompany(
            name: String,
            isPlayer: Boolean,
            strategy: StrategyProfile,
            initialCash: Double,
            capacityScale: Double,
            initialBrandAwareness: Double,
            directorArchetype: DirectorArchetype,
            directorTraits: DirectorTraits,
            researchAccuracy: Double
        ): CompanyState {
            val id = "company-${nextCompanyNumber++}"
            val capacity = (6_500 * strategy.capacityMultiplier * capacityScale)
                .toInt().coerceAtLeast(900)
            return CompanyState(
                id = id,
                name = name,
                isPlayer = isPlayer,
                focus = strategy.focus,
                quality = strategy.quality,
                priceMultiplier = strategy.priceMultiplier,
                productionCostRatio = strategy.productionCostRatio,
                price = strategy.focus.referencePrice * strategy.priceMultiplier,
                capacity = capacity,
                cash = initialCash,
                brand = BrandEconomy.initial(initialBrandAwareness, strategy.quality, strategy.focus),
                directorArchetype = directorArchetype,
                directorTraits = directorTraits,
                forecastAccuracy = researchAccuracy
            )
        }

        val companies = mutableListOf<CompanyState>()
        companies += createCompany(
            name = "Your Motor Company",
            isPlayer = true,
            strategy = config.playerStrategy,
            initialCash = config.startingPlayerCash,
            capacityScale = 1.0,
            initialBrandAwareness = 0.52,
            directorArchetype = config.playerDirector,
            directorTraits = config.playerDirector.traits,
            researchAccuracy = config.playerResearchLevel.forecastAccuracy
        )
        companies.first().marketResearchLevel = config.playerResearchLevel

        // Rotate the competitor sequence around the player's chosen segment.
        // With ten starting companies this creates at least two suppliers in
        // every segment, so most segments do not begin as permanent monopolies.
        val profiles = StrategyProfile.values().filter { it != StrategyProfile.NICHE }
        val playerProfileIndex = profiles.indexOfFirst { it.focus == config.playerStrategy.focus }
            .coerceAtLeast(0)
        val competitorOrder = profiles.indices.map { offset ->
            profiles[(playerProfileIndex + offset + 1) % profiles.size]
        }

        for (index in 1 until config.startingCompanies) {
            val strategy = competitorOrder[(index - 1) % competitorOrder.size]
            val name = competitorNames.getOrElse(index - 1) {
                "Independent Motors ${index}"
            }
            val initialCash = 145_000_000.0 + random.nextDouble(0.0, 95_000_000.0)
            val aiResearch = random.nextDouble(0.32, 0.72)
            val aiDirector = DirectorEconomy.randomArchetype(random)
            val aiTraits = DirectorEconomy.randomizedTraits(aiDirector, random)
            companies += createCompany(
                name = name,
                isPlayer = false,
                strategy = strategy,
                initialCash = initialCash,
                capacityScale = random.nextDouble(0.86, 1.14),
                initialBrandAwareness = random.nextDouble(0.34, 0.70),
                directorArchetype = aiDirector,
                directorTraits = aiTraits,
                researchAccuracy = aiResearch
            )
        }

        val history = mutableListOf<QuarterSnapshot>()
        val yearToDateManagementSpending = mutableMapOf<Int, ManagementSpending>()

        repeat(config.years * 4) { turnIndex ->
            val year = turnIndex / 4 + 1
            val quarter = turnIndex % 4 + 1

            // A replacement takes effect before any decisions or costs for this quarter.
            // Appointments are ignored after the player company has become inactive.
            val playerDirectorChange = config.playerDirectorAppointments
                .firstOrNull { it.year == year && it.quarter == quarter }
                ?.let { appointment ->
                    val playerCompany = companies.firstOrNull { it.isPlayer && it.active }
                    if (playerCompany == null || playerCompany.directorArchetype == appointment.archetype) {
                        null
                    } else {
                        val previousArchetype = playerCompany.directorArchetype
                        playerCompany.directorArchetype = appointment.archetype
                        playerCompany.directorTraits = appointment.archetype.traits
                        DirectorChangeSnapshot(
                            previousArchetype = previousArchetype,
                            newArchetype = appointment.archetype
                        )
                    }
                }

            val activeAtStart = companies.filter { it.active }
            val playerManagementOrdersByCompany = mutableMapOf<String, ExecutableManagementOrders>()
            val activePlayer = activeAtStart.firstOrNull { it.isPlayer }
            val approvedPlan = config.playerApprovedManagementPlans.firstOrNull {
                it.quarterlyPlan.period == PlanningPeriod(year, quarter)
            }
            if (activePlayer != null && approvedPlan != null) {
                val knownCapacity = (
                    activePlayer.capacity * eventSupplyMultiplier(activeEvent)
                ).toInt().coerceAtLeast(0)
                val context = ManagementPlanContext(
                    period = PlanningPeriod(year, quarter),
                    currentCash = activePlayer.cash,
                    availableProductionCapacity = knownCapacity,
                    yearToDateSpending = yearToDateManagementSpending[year] ?: ManagementSpending(),
                    currentFocus = activePlayer.focus
                )
                val execution = ManagementPlanExecutor.prepareExecution(approvedPlan, context)
                require(execution.isExecutable) {
                    "Player management plan for year $year quarter $quarter is invalid: " +
                        execution.validation.errors.joinToString { it.code.name }
                }
                val orders = requireNotNull(execution.orders)
                playerManagementOrdersByCompany[activePlayer.id] = orders
                activePlayer.priceMultiplier = orders.priceMultiplier
                activePlayer.marketResearchLevel = orders.marketResearchLevel
                activePlayer.forecastAccuracy = orders.marketResearchLevel.forecastAccuracy
            }

            // Product age advances before this quarter's offer attractiveness is
            // calculated. A refresh is funded only when the firm can protect a
            // reasonable cash reserve.
            val modelRefreshExpenses = activeAtStart.associate { company ->
                company.id to updateProductLifecycle(company)
            }

            // 1) Observe the previous inventory and update prices.
            // High stock forces more aggressive discounts; low stock permits
            // modest price recovery, but prices remain bounded around positioning.
            for (company in activeAtStart) {
                val approvedOrders = playerManagementOrdersByCompany[company.id]
                if (approvedOrders != null) {
                    // An explicit player price is used as submitted; no director/automatic
                    // inventory correction is layered on top of the approved decision.
                    company.price = company.focus.referencePrice * approvedOrders.priceMultiplier
                } else {
                    val targetPrice = company.focus.referencePrice * company.priceMultiplier
                    val inventoryPressure = company.inventory.toDouble() /
                        company.capacity.coerceAtLeast(1)
                    val basePriceAdjustment = when {
                        inventoryPressure > 0.85 -> -0.045
                        inventoryPressure > 0.55 -> -0.028
                        inventoryPressure > 0.25 -> -0.012
                        else -> 0.004
                    }
                    val priceAdjustment = basePriceAdjustment *
                        DirectorEconomy.priceResponseMultiplier(company.directorTraits)
                    company.price = (
                        company.price * (1.0 + priceAdjustment + random.nextDouble(-0.005, 0.005))
                    ).coerceIn(targetPrice * 0.55, targetPrice * 1.65)
                }
            }

            // 2) Estimate how current offers would divide the previous quarter's
            // segment demand. The same scores are later used for actual allocation,
            // but actual segment sizes may change after the production plan is made.
            val forecastShares = calculateSegmentShares(activeAtStart)

            // Project segment demand using only the two previous observations.
            // A small part of the recent trend is carried forward, but the model
            // cannot know a new recession, export boom or fashion shock in advance.
            val projectedSegmentDemand = MarketSegment.values().associateWith { segment ->
                val latest = previousSegmentDemand.getValue(segment).toDouble()
                val older = olderSegmentDemand.getValue(segment).toDouble()
                val recentTrend = if (older > 0.0) {
                    (latest / older - 1.0).coerceIn(-0.22, 0.22)
                } else {
                    0.0
                }
                (latest * (1.0 + recentTrend * 0.30)).coerceAtLeast(0.0)
            }

            // 3) Plan production before the real market for this quarter is known.
            val companyForecasts = activeAtStart.map { company ->
                val segmentBase = projectedSegmentDemand.getValue(company.focus)
                val share = forecastShares[company.focus]?.get(company.id) ?: 0.0
                val expectedDemand = segmentBase * share

                // Forecast uncertainty increases with poor research and volatile
                // markets. Premium research reduces error, but cannot eliminate it.
                val baseErrorBand = (
                    0.05 +
                        (1.0 - company.forecastAccuracy) * 0.85 +
                        config.demandVolatility * 0.22
                    ).coerceIn(0.10, 0.82)
                val errorBand = (
                    baseErrorBand * DirectorEconomy.forecastErrorMultiplier(company.directorTraits)
                    ).coerceIn(0.08, 0.90)
                val forecastNoise = random.nextDouble(-errorBand, errorBand)
                val forecastDemand = (
                    expectedDemand * (1.0 + forecastNoise)
                ).coerceAtLeast(0.0)

                // Existing events are visible in the previous quarter's report.
                // A new supply disruption may still begin after this production
                // plan and reduce actual output for the current turn.
                val knownCapacity = (
                    company.capacity * eventSupplyMultiplier(activeEvent)
                ).toInt().coerceAtLeast(0)
                val targetInventory = (
                    forecastDemand * DirectorEconomy.targetInventoryRatio(company.directorTraits)
                ).toInt()
                val desiredProduction = (
                    forecastDemand + targetInventory - company.inventory
                ).toInt().coerceAtLeast(0)
                val approvedOrders = playerManagementOrdersByCompany[company.id]
                val plannedProduction = approvedOrders?.plannedProductionUnits
                    ?: desiredProduction.coerceAtMost(knownCapacity)

                CompanyForecast(
                    company = company,
                    expectedDemand = expectedDemand,
                    forecastDemand = forecastDemand,
                    plannedProduction = plannedProduction,
                    modelRefreshExpense = modelRefreshExpenses[company.id] ?: 0.0
                )
            }

            // 4) The market now changes. These movements are not known when
            // production is planned, so a forecast can become wrong this quarter.
            economicCyclePhase = (
                economicCyclePhase + 2.0 * PI / economicCyclePeriodQuarters
            ) % (2.0 * PI)
            inputCostPhase = (inputCostPhase + 2.0 * PI / inputCostPeriodQuarters) % (2.0 * PI)
            structuralPreferencePhase = (
                structuralPreferencePhase + 2.0 * PI / structuralPreferencePeriodQuarters
            ) % (2.0 * PI)
            val economicRegimeTarget = MarketRegime.economicTarget(economicCyclePhase)
            val inputCostTarget = MarketRegime.inputCostTarget(inputCostPhase)

            val macroNoise = random.nextDouble(-1.0, 1.0) *
                (0.004 + config.demandVolatility * 0.035)
            purchasingPower = (
                purchasingPower + (economicRegimeTarget - purchasingPower) * 0.035 + macroNoise
            ).coerceIn(0.58, 1.45)

            // The potential buyer pool moves in multi-year waves. Mean reversion
            // and noise prevent a perfectly predictable sine wave.
            marketCyclePhase = (marketCyclePhase + 2.0 * PI / marketCyclePeriodQuarters) %
                (2.0 * PI)
            val buyerCycleTarget = 1.0 + sin(marketCyclePhase) * 0.12
            val buyerPoolNoise = random.nextDouble(-1.0, 1.0) *
                (0.002 + config.demandVolatility * 0.018)
            marketSizeIndex = (
                marketSizeIndex + (buyerCycleTarget - marketSizeIndex) * 0.18 + buyerPoolNoise
            ).coerceIn(0.68, 1.32)

            // A new event starts after production planning: it is a genuine
            // surprise for this quarter. Existing events continue to affect the
            // current quarter and were visible in the last report.
            if (activeEvent == null &&
                random.nextDouble() < config.blackSwanProbabilityPerYear / 4.0
            ) {
                activeEvent = createEvent(random)
                totalMarketEvents++
            }

            val event = activeEvent
            val inputCostEventChange = when (event?.type) {
                MarketEventType.SUPPLY_CHAIN_CRISIS -> 0.010 * event.severity
                MarketEventType.FUEL_PRICE_SHOCK -> 0.004 * event.severity
                else -> 0.0
            }
            val inputCostNoise = random.nextDouble(-1.0, 1.0) *
                (0.0015 + config.demandVolatility * 0.008)
            inputCostIndex = (
                inputCostIndex + (inputCostTarget - inputCostIndex) * 0.045 +
                    inputCostNoise + inputCostEventChange
            ).coerceIn(0.82, 1.22)
            val segmentBudgetCycleTarget = 1.0 + (economicRegimeTarget - 1.0) * 0.72

            // Disposable budgets evolve separately by segment. Macro purchasing
            // power affects every budget; local movement and events affect segments
            // differently, so the richest segment is not the only source of cash.
            for (segment in MarketSegment.values()) {
                val eventBudgetChange = when (event?.type) {
                    MarketEventType.RECESSION -> -0.006 * event.severity
                    MarketEventType.CONSUMER_BOOM -> 0.005 * event.severity
                    MarketEventType.EXPORT_BOOM -> 0.0015 * event.severity
                    MarketEventType.FUEL_PRICE_SHOCK -> when (segment) {
                        MarketSegment.ECONOMY -> 0.001
                        MarketSegment.SUV, MarketSegment.SPORT -> -0.004 * event.severity
                        else -> -0.001 * event.severity
                    }
                    else -> 0.0
                }
                val budgetNoise = random.nextDouble(-1.0, 1.0) *
                    (0.002 + config.demandVolatility * 0.012)
                val previousIndex = segmentBudgetIndices.getValue(segment)
                segmentBudgetIndices[segment] = (
                    previousIndex + (segmentBudgetCycleTarget - previousIndex) * 0.035 +
                        budgetNoise + eventBudgetChange
                ).coerceIn(0.70, 1.40)
            }

            // Segment preferences are persistent but not fixed. Mean reversion
            // prevents random noise from permanently driving a segment to zero.
            for (segment in MarketSegment.values()) {
                val trendTarget = MarketRegime.segmentPreferenceTarget(
                    segment,
                    structuralPreferencePhase
                )
                val drift = (trendTarget - preferenceWeights.getValue(segment)) * 0.045
                val noise = random.nextDouble(-1.0, 1.0) *
                    config.demandVolatility * 0.015
                preferenceWeights[segment] = (
                    preferenceWeights.getValue(segment) + drift + noise
                ).coerceAtLeast(0.018)
            }

            val eventPreferenceMultipliers = eventPreferenceMultipliers(event)
            val adjustedWeights = MarketSegment.values().associateWith { segment ->
                preferenceWeights.getValue(segment) *
                    eventPreferenceMultipliers.getValue(segment) *
                    MarketEconomy.incomePreferenceMultiplier(segment, purchasingPower)
            }
            val adjustedWeightTotal = adjustedWeights.values.sum().coerceAtLeast(0.0001)

            // Allocate potential buyers by segment preference before considering
            // whether current products fit their budgets.
            val potentialBuyerPool = (
                config.baseQuarterlyDemand * marketSizeIndex * eventDemandMultiplier(event)
            ).toInt().coerceAtLeast(0)
            val potentialBuyersBySegment = MarketSegment.values().associateWith { segment ->
                (
                    potentialBuyerPool * adjustedWeights.getValue(segment) / adjustedWeightTotal
                ).toInt().coerceAtLeast(0)
            }
            val averageBuyerBudgetBySegment = MarketSegment.values().associateWith { segment ->
                segment.referencePrice * segment.buyerBudgetMultiplier *
                    purchasingPower * segmentBudgetIndices.getValue(segment)
            }
            val affordabilityBySegment = MarketSegment.values().associateWith { segment ->
                val suppliers = activeAtStart.filter { it.focus == segment }
                val totalCapacity = suppliers.sumOf { it.capacity.toDouble() }
                val averageOfferPrice = if (totalCapacity <= 0.0) 0.0 else {
                    suppliers.sumOf { it.price * it.capacity } / totalCapacity
                }
                MarketEconomy.affordabilityMultiplier(
                    segment = segment,
                    averageOfferPrice = averageOfferPrice,
                    averageBuyerBudget = averageBuyerBudgetBySegment.getValue(segment)
                )
            }
            // Only buyers who can afford the current segment price level enter
            // realized demand. Potential buyer counts and budgets remain visible
            // when offers are overpriced or no manufacturer is present.
            val demandBySegment = MarketSegment.values().associateWith { segment ->
                (
                    potentialBuyersBySegment.getValue(segment) *
                        affordabilityBySegment.getValue(segment)
                ).toInt().coerceAtLeast(0)
            }
            val totalDemand = demandBySegment.values.sum()
            val totalPotentialBuyers = potentialBuyersBySegment.values.sum()
            val totalPurchaseBudget = MarketSegment.values().sumOf { segment ->
                potentialBuyersBySegment.getValue(segment).toDouble() *
                    averageBuyerBudgetBySegment.getValue(segment)
            }

            // Recompute buyer allocation using the actual segment demand for this
            // quarter. Shares can change if firms discounted prices to clear stock.
            val actualShares = calculateSegmentShares(activeAtStart)
            val actualDemandByCompany = mutableMapOf<String, Int>()
            for (segment in MarketSegment.values()) {
                val segmentDemand = demandBySegment.getValue(segment)
                val shares = actualShares[segment].orEmpty()
                for ((companyId, share) in shares) {
                    actualDemandByCompany[companyId] = (
                        segmentDemand * share
                    ).toInt().coerceAtLeast(0)
                }
            }

            // 5) Realize production after surprise supply disruptions, then sell
            // only what customers actually want and the company can deliver.
            val quarterMetrics = mutableListOf<CompanyQuarterResult>()
            for (forecast in companyForecasts) {
                val company = forecast.company
                val eventCapacity = (
                    company.capacity * eventSupplyMultiplier(event)
                ).toInt().coerceAtLeast(0)
                val actualProduction = forecast.plannedProduction.coerceAtMost(eventCapacity)
                company.inventory += actualProduction

                val actualDemand = actualDemandByCompany[company.id] ?: 0
                val unitsSold = min(company.inventory, actualDemand)
                company.inventory -= unitsSold

                val revenue = unitsSold * company.price
                val experienceYears = company.specializationExperienceYears
                    .getValue(company.focus)
                val effectiveCostRatio = MarketEconomy.effectiveProductionCostRatio(
                    company.productionCostRatio,
                    experienceYears
                ) * DirectorEconomy.productionCostMultiplier(company.directorTraits)
                val modelAttractiveness = MarketEconomy.modelAgeAppealMultiplier(
                    company.focus,
                    company.modelAgeQuarters
                )
                val productionCashCost =
                    actualProduction * company.price * effectiveCostRatio * inputCostIndex
                val fixedCosts = (5_800_000.0 + company.capacity * 165.0) *
                    company.focus.fixedOverheadMultiplier *
                    DirectorEconomy.fixedCostMultiplier(company.directorTraits)
                val approvedOrders = playerManagementOrdersByCompany[company.id]
                val marketingCosts = approvedOrders?.spending?.marketing
                    ?: (750_000.0 + company.brand.awareness * 850_000.0)
                val researchExpense = if (company.isPlayer) {
                    approvedOrders?.spending?.marketResearch
                        ?: company.marketResearchLevel.quarterlyCost
                } else {
                    250_000.0 + company.forecastAccuracy * 950_000.0
                }
                if (company.isPlayer) {
                    val yearSpend = yearToDateManagementSpending[year] ?: ManagementSpending()
                    yearToDateManagementSpending[year] = yearSpend.copy(
                        marketing = yearSpend.marketing + marketingCosts,
                        marketResearch = yearSpend.marketResearch + researchExpense
                    )
                }
                val storageCosts = company.inventory * company.price *
                    effectiveCostRatio * inputCostIndex * 0.008
                val obsolescenceCosts = company.inventory * company.price *
                    effectiveCostRatio * inputCostIndex * 0.004
                val eventDisruptionCosts = if (
                    event?.type == MarketEventType.SUPPLY_CHAIN_CRISIS
                ) {
                    company.capacity * 85.0 * event.severity
                } else {
                    0.0
                }

                val operatingProfit = revenue - productionCashCost -
                    fixedCosts - marketingCosts - researchExpense -
                    storageCosts - obsolescenceCosts - eventDisruptionCosts -
                    forecast.modelRefreshExpense

                company.cash += operatingProfit
                company.cumulativeRevenue += revenue
                company.cumulativeUnitsSold += unitsSold.toLong()
                if (operatingProfit < 0.0) company.lossStreak++ else company.lossStreak = 0

                val experienceGain = 0.25 *
                    (unitsSold.toDouble() / (company.capacity * 0.65).coerceAtLeast(1.0))
                        .coerceIn(0.0, 1.0)
                company.specializationExperienceYears[company.focus] =
                    (experienceYears + experienceGain).coerceAtMost(40.0)

                company.brand = BrandEconomy.advance(
                    brand = company.brand,
                    focus = company.focus,
                    productQuality = MarketEconomy.effectiveQuality(company.quality, experienceYears),
                    modelAppeal = modelAttractiveness,
                    price = company.price,
                    referencePrice = company.focus.referencePrice,
                    unitsSold = unitsSold,
                    actualDemand = actualDemand,
                    marketingSpend = marketingCosts,
                    marketingEffectiveness = DirectorEconomy.marketingEffectiveness(
                        company.directorTraits
                    )
                )

                quarterMetrics += CompanyQuarterResult(
                    companyId = company.id,
                    companyName = company.name,
                    isPlayer = company.isPlayer,
                    focus = company.focus,
                    operatingSegment = company.focus,
                    cash = company.cash,
                    revenue = revenue,
                    operatingProfit = operatingProfit,
                    unitsProduced = actualProduction,
                    unitsSold = unitsSold,
                    inventory = company.inventory,
                    forecastDemand = forecast.forecastDemand.toInt(),
                    actualDemand = actualDemand,
                    researchExpense = researchExpense,
                    marketShare = 0.0,
                    brandStrength = company.brand.overallStrength,
                    isActive = true,
                    operatedThisQuarter = true,
                    modelAgeQuarters = company.modelAgeQuarters,
                    modelRefreshExpense = forecast.modelRefreshExpense,
                    modelRefreshCount = company.modelRefreshCount,
                    specializationExperienceYears = company.specializationExperienceYears
                        .getValue(company.focus),
                    modelAttractiveness = modelAttractiveness,
                    brandAwareness = company.brand.awareness,
                    brandReputation = company.brand.reputation,
                    brandSatisfaction = company.brand.satisfaction,
                    brandLoyalty = company.brand.loyalty(company.focus),
                    brandLoyaltyBySegment = company.brand.loyaltyBySegment,
                    directorArchetype = company.directorArchetype,
                    directorTraits = company.directorTraits,
                    price = company.price,
                    managementPlan = playerManagementOrdersByCompany[company.id]?.toQuarterSnapshot()
                )
            }

            val soldBySegment = MarketSegment.values().associateWith { 0 }.toMutableMap()
            quarterMetrics.forEach { metric ->
                soldBySegment[metric.focus] =
                    soldBySegment.getValue(metric.focus) + metric.unitsSold
            }

            // A long spell of poor results can push an under-capitalized company
            // into insolvency. A large balance sheet provides time to recover, but
            // it does not make the company immune to losses.
            val bankruptcies = mutableListOf<CompanyState>()
            for (company in activeAtStart) {
                if (company.cash < 0.0 ||
                    (company.lossStreak >= 8 && company.cash < 45_000_000.0)
                ) {
                    company.active = false
                    company.cash += company.inventory * company.price *
                        company.productionCostRatio * 0.12
                    company.inventory = 0
                    bankruptcies += company
                    totalBankruptcies++
                }
            }

            // AI companies can pivot only after repeated losses and only when
            // another segment offers materially better demand per supplier.
            val supplierCountBySegment = MarketSegment.values().associateWith { segment ->
                activeAtStart.count { it.active && it.focus == segment }
            }
            if (quarter == 4) {
                for (company in activeAtStart.filter {
                    !it.isPlayer && it.active &&
                        it.lossStreak >= DirectorEconomy.minimumLossQuartersBeforePivot(it.directorTraits) &&
                        it.cash > 20_000_000.0 && it.inventory < it.capacity * 0.35
                }) {
                    tryPivot(
                        company = company,
                        demandBySegment = demandBySegment,
                        supplierCountBySegment = supplierCountBySegment,
                        random = random
                    )
                }
            }

            val quarterSales = quarterMetrics.sumOf { it.unitsSold }
            val metricsByCompany = quarterMetrics.associateBy { it.companyId }
            val snapshotCompanies = companies.map { company ->
                val current = metricsByCompany[company.id]
                if (current != null) {
                    val marketShare = if (quarterSales == 0) 0.0
                        else current.unitsSold.toDouble() / quarterSales
                    company.latestMarketShare = marketShare
                    current.copy(
                        marketShare = marketShare,
                        inventory = company.inventory,
                        isActive = company.active,
                        focus = company.focus,
                        cash = company.cash,
                        price = company.price
                    )
                } else {
                    CompanyQuarterResult(
                        companyId = company.id,
                        companyName = company.name,
                        isPlayer = company.isPlayer,
                        focus = company.focus,
                        cash = company.cash,
                        revenue = 0.0,
                        operatingProfit = 0.0,
                        unitsProduced = 0,
                        unitsSold = 0,
                        inventory = company.inventory,
                        forecastDemand = 0,
                        actualDemand = 0,
                        researchExpense = 0.0,
                        marketShare = company.latestMarketShare,
                        brandStrength = company.brand.overallStrength,
                        isActive = company.active,
                        modelAgeQuarters = company.modelAgeQuarters,
                        modelRefreshCount = company.modelRefreshCount,
                        specializationExperienceYears = company.specializationExperienceYears
                            .getValue(company.focus),
                        modelAttractiveness = MarketEconomy.modelAgeAppealMultiplier(
                            company.focus,
                            company.modelAgeQuarters
                        ),
                        brandAwareness = company.brand.awareness,
                        brandReputation = company.brand.reputation,
                        brandSatisfaction = company.brand.satisfaction,
                        brandLoyalty = company.brand.loyalty(company.focus),
                        brandLoyaltyBySegment = company.brand.loyaltyBySegment,
                        directorArchetype = company.directorArchetype,
                        directorTraits = company.directorTraits
                    )
                }
            }

            val segmentResults = MarketSegment.values().map { segment ->
                val demand = demandBySegment.getValue(segment)
                val sold = soldBySegment.getValue(segment)
                SegmentQuarterResult(
                    segment = segment,
                    demand = demand,
                    unitsSold = sold,
                    unmetDemand = (demand - sold).coerceAtLeast(0),
                    preferenceWeight = adjustedWeights.getValue(segment) / adjustedWeightTotal,
                    potentialBuyers = potentialBuyersBySegment.getValue(segment),
                    averageBuyerBudget = averageBuyerBudgetBySegment.getValue(segment),
                    totalPurchaseBudget = potentialBuyersBySegment.getValue(segment).toDouble() *
                        averageBuyerBudgetBySegment.getValue(segment),
                    affordabilityIndex = affordabilityBySegment.getValue(segment)
                )
            }

            // Save actual segment demand for the next turn's forecasts.
            olderSegmentDemand = previousSegmentDemand
            previousSegmentDemand = demandBySegment

            val unmetDemand = segmentResults.sumOf { it.unmetDemand }
            val unmetDemandRate = if (totalDemand == 0) 0.0
                else unmetDemand.toDouble() / totalDemand
            val activeCountBeforeEntry = companies.count { it.active }

            // Entry is driven by actual unmet demand and falls as the market becomes
            // crowded. The maximum is a safety ceiling, not the normal growth rule.
            val entryOpportunity = (0.25 + unmetDemandRate * 1.85)
                .coerceIn(0.20, 1.45)
            val crowding = (
                1.0 - (activeCountBeforeEntry.toDouble() / config.maxCompanies).let { it * it } * 0.68
                ).coerceIn(0.10, 1.0)
            val entryProbability = config.annualEntryProbability / 4.0 *
                entryOpportunity * crowding

            if (activeCountBeforeEntry < config.maxCompanies &&
                random.nextDouble() < entryProbability
            ) {
                val entrySegment = MarketSegment.values().maxBy { segment ->
                    val demand = demandBySegment.getValue(segment).toDouble()
                    val capacity = companies.filter { it.active && it.focus == segment }
                        .sumOf { it.capacity.toDouble() }
                    demand / (capacity + 1_000.0)
                }
                val strategy = StrategyProfile.values()
                    .firstOrNull { it.focus == entrySegment }
                    ?: StrategyProfile.NICHE
                val newName = competitorNames.getOrElse(nextCompanyNumber - 1) {
                    "Independent Motors ${nextCompanyNumber}"
                }
                val entrantDirector = DirectorEconomy.randomArchetype(random)
                val entrantTraits = DirectorEconomy.randomizedTraits(entrantDirector, random)
                companies += createCompany(
                    name = newName,
                    isPlayer = false,
                    strategy = strategy,
                    initialCash = 75_000_000.0 + random.nextDouble(0.0, 35_000_000.0),
                    capacityScale = 0.45,
                    initialBrandAwareness = 0.24,
                    directorArchetype = entrantDirector,
                    directorTraits = entrantTraits,
                    researchAccuracy = random.nextDouble(0.30, 0.58)
                )
                totalEntrants++
            }

            // Include entrants in this quarter's report; they start trading next quarter.
            val existingSnapshotIds = snapshotCompanies.mapTo(mutableSetOf()) { it.companyId }
            val reportCompanies = snapshotCompanies + companies
                .filter { it.id !in existingSnapshotIds }
                .map { company ->
                    CompanyQuarterResult(
                        companyId = company.id,
                        companyName = company.name,
                        isPlayer = false,
                        focus = company.focus,
                        cash = company.cash,
                        revenue = 0.0,
                        operatingProfit = 0.0,
                        unitsProduced = 0,
                        unitsSold = 0,
                        inventory = company.inventory,
                        forecastDemand = 0,
                        actualDemand = 0,
                        researchExpense = 0.0,
                        marketShare = 0.0,
                        brandStrength = company.brand.overallStrength,
                        isActive = company.active,
                        brandAwareness = company.brand.awareness,
                        brandReputation = company.brand.reputation,
                        brandSatisfaction = company.brand.satisfaction,
                        brandLoyalty = company.brand.loyalty(company.focus),
                        brandLoyaltyBySegment = company.brand.loyaltyBySegment,
                        directorArchetype = company.directorArchetype,
                        directorTraits = company.directorTraits
                    )
                }

            val activeCompanies = companies.filter { it.active }
            val playerCash = companies.firstOrNull { it.isPlayer }?.cash ?: 0.0
            val industryCash = activeCompanies.sumOf { it.cash }
            val industryInventory = activeCompanies.sumOf { it.inventory.toLong() }
            val eventSnapshot = event?.let {
                MarketEventSnapshot(
                    type = it.type,
                    severity = it.severity,
                    remainingQuarters = it.remainingQuarters,
                    demandMultiplier = eventDemandMultiplier(it),
                    supplyMultiplier = eventSupplyMultiplier(it)
                )
            }

            history += QuarterSnapshot(
                year = year,
                quarter = quarter,
                totalDemand = totalDemand,
                segments = segmentResults,
                companies = reportCompanies,
                activeCompanyCount = activeCompanies.size,
                totalEntrants = totalEntrants,
                totalBankruptcies = totalBankruptcies,
                purchasingPowerIndex = purchasingPower,
                playerCash = playerCash,
                industryCash = industryCash,
                industryInventory = industryInventory,
                marketEvent = eventSnapshot,
                marketSizeIndex = marketSizeIndex,
                totalPotentialBuyers = totalPotentialBuyers,
                totalPurchaseBudget = totalPurchaseBudget,
                economicCycleIndex = purchasingPower,
                inputCostIndex = inputCostIndex,
                segmentTrendCycleIndex = MarketRegime.cycleIndex(structuralPreferencePhase),
                playerDirectorChange = playerDirectorChange
            )

            if (activeEvent != null) {
                activeEvent!!.remainingQuarters--
                if (activeEvent!!.remainingQuarters <= 0) activeEvent = null
            }

            check(reportCompanies.all {
                it.unitsProduced >= 0 && it.unitsSold >= 0 && it.inventory >= 0
            })
            check(playerCash.isFinite() && industryCash.isFinite())
        }

        val finalCompanies = companies.map { company ->
            CompanyFinalState(
                companyId = company.id,
                name = company.name,
                isPlayer = company.isPlayer,
                focus = company.focus,
                cash = company.cash,
                cumulativeRevenue = company.cumulativeRevenue,
                cumulativeUnitsSold = company.cumulativeUnitsSold,
                remainingInventory = company.inventory,
                latestMarketShare = company.latestMarketShare,
                brandStrength = company.brand.overallStrength,
                isActive = company.active,
                modelAgeQuarters = company.modelAgeQuarters,
                modelRefreshCount = company.modelRefreshCount,
                specializationExperienceYears = company.specializationExperienceYears
                    .getValue(company.focus),
                brandAwareness = company.brand.awareness,
                brandReputation = company.brand.reputation,
                brandSatisfaction = company.brand.satisfaction,
                brandLoyalty = company.brand.loyalty(company.focus),
                brandLoyaltyBySegment = company.brand.loyaltyBySegment,
                directorArchetype = company.directorArchetype,
                directorTraits = company.directorTraits
            )
        }.sortedWith(
            compareByDescending<CompanyFinalState> { it.isActive }
                .thenByDescending { it.cumulativeRevenue }
        )

        return SimulationResult(
            config = config,
            history = history,
            finalCompanies = finalCompanies,
            totalEntrants = totalEntrants,
            totalBankruptcies = totalBankruptcies,
            totalMarketEvents = totalMarketEvents
        )
    }

    /**
     * Advances product age and funds a refresh only when the firm can preserve a
     * reasonable liquidity reserve. A new generation is expensive but restores
     * freshness fully; a facelift is the cheaper fallback.
     */
    private fun updateProductLifecycle(company: CompanyState): Double {
        company.modelAgeQuarters = (company.modelAgeQuarters + 1).coerceAtMost(240)
        val traits = company.directorTraits
        val developmentCostMultiplier = company.focus.productDevelopmentCostMultiplier *
            DirectorEconomy.refreshCostMultiplier(traits)
        val reserveMultiplier = DirectorEconomy.refreshReserveMultiplier(traits)
        val fullGenerationCost =
            (8_000_000.0 + company.capacity * 1_650.0) * developmentCostMultiplier
        val faceliftCost =
            (2_500_000.0 + company.capacity * 425.0) * developmentCostMultiplier

        return when {
            company.modelAgeQuarters >= 24 &&
                company.cash >= fullGenerationCost * reserveMultiplier -> {
                company.modelAgeQuarters = 0
                company.modelRefreshCount++
                company.quality = (
                    company.quality + DirectorEconomy.generationQualityGain(traits)
                ).coerceAtMost(0.99)
                fullGenerationCost
            }
            (company.modelAgeQuarters == 16 || company.modelAgeQuarters >= 32) &&
                company.cash >= faceliftCost * reserveMultiplier -> {
                // Cash discipline protects liquidity; higher risk tolerance accepts
                // a smaller reserve to keep the product competitive.
                company.modelAgeQuarters =
                    if (company.modelAgeQuarters == 16) 20 else 24
                company.modelRefreshCount++
                company.quality = (
                    company.quality + DirectorEconomy.faceliftQualityGain(traits)
                ).coerceAtMost(0.99)
                faceliftCost
            }
            else -> 0.0
        }
    }

    private fun calculateSegmentShares(
        companies: List<CompanyState>
    ): Map<MarketSegment, Map<String, Double>> {
        return MarketSegment.values().associateWith { segment ->
            val suppliers = companies.filter { it.active && it.focus == segment }
            if (suppliers.isEmpty()) {
                emptyMap()
            } else {
                val scores = suppliers.associateWith { company ->
                    val experienceYears = company.specializationExperienceYears.getValue(segment)
                    val maturity = MarketEconomy.specializationMaturity(experienceYears)
                    val priceFit = (segment.referencePrice / company.price).coerceIn(0.42, 1.75)
                    val qualityFit = 0.68 +
                        MarketEconomy.effectiveQuality(company.quality, experienceYears) * 0.58
                    val brandFit = BrandEconomy.appealMultiplier(company.brand, segment)
                    val ageFit = MarketEconomy.modelAgeAppealMultiplier(
                        segment,
                        company.modelAgeQuarters
                    )
                    val specialistFit = 1.0 + maturity * 0.12
                    (priceFit * qualityFit * brandFit * ageFit * specialistFit)
                        .coerceAtLeast(0.015)
                }
                val total = scores.values.sum().coerceAtLeast(0.0001)
                scores.mapKeys { it.key.id }.mapValues { it.value / total }
            }
        }
    }

    private fun createEvent(random: Random): ActiveEvent {
        val weights = listOf(
            MarketEventType.RECESSION to 0.24,
            MarketEventType.FUEL_PRICE_SHOCK to 0.18,
            MarketEventType.SUPPLY_CHAIN_CRISIS to 0.18,
            MarketEventType.EXPORT_BOOM to 0.13,
            MarketEventType.CONSUMER_BOOM to 0.13,
            MarketEventType.SPORTS_TREND to 0.14
        )
        val pick = random.nextDouble()
        var cumulative = 0.0
        val type = weights.first { (candidate, weight) ->
            cumulative += weight
            pick <= cumulative || candidate == weights.last().first
        }.first
        return ActiveEvent(
            type = type,
            severity = random.nextDouble(0.70, 1.45),
            remainingQuarters = random.nextInt(2, 7)
        )
    }

    private fun eventDemandMultiplier(event: ActiveEvent?): Double {
        if (event == null) return 1.0
        val shock = event.severity
        return when (event.type) {
            MarketEventType.RECESSION -> 1.0 - 0.28 * shock
            MarketEventType.FUEL_PRICE_SHOCK -> 1.0 - 0.025 * shock
            MarketEventType.SUPPLY_CHAIN_CRISIS -> 1.0
            MarketEventType.EXPORT_BOOM -> 1.0 + 0.22 * shock
            MarketEventType.CONSUMER_BOOM -> 1.0 + 0.18 * shock
            MarketEventType.SPORTS_TREND -> 1.0 + 0.025 * shock
        }
    }

    private fun eventSupplyMultiplier(event: ActiveEvent?): Double {
        if (event?.type != MarketEventType.SUPPLY_CHAIN_CRISIS) return 1.0
        return (1.0 - 0.32 * event.severity).coerceIn(0.50, 0.88)
    }

    private fun eventPreferenceMultipliers(
        event: ActiveEvent?
    ): Map<MarketSegment, Double> {
        val result = MarketSegment.values().associateWith { 1.0 }.toMutableMap()
        if (event == null) return result

        val strength = event.severity
        when (event.type) {
            MarketEventType.RECESSION -> {
                result[MarketSegment.ECONOMY] = 1.0 + 0.30 * strength
                result[MarketSegment.FAMILY] = 1.0 + 0.10 * strength
                result[MarketSegment.SPORT] = 1.0 - 0.24 * strength
                result[MarketSegment.PREMIUM] = 1.0 - 0.32 * strength
            }
            MarketEventType.FUEL_PRICE_SHOCK -> {
                result[MarketSegment.ECONOMY] = 1.0 + 0.32 * strength
                result[MarketSegment.FAMILY] = 1.0 + 0.12 * strength
                result[MarketSegment.SUV] = 1.0 - 0.28 * strength
                result[MarketSegment.SPORT] = 1.0 - 0.18 * strength
            }
            MarketEventType.SPORTS_TREND -> {
                result[MarketSegment.SPORT] = 1.0 + 0.85 * strength
                result[MarketSegment.PREMIUM] = 1.0 + 0.14 * strength
            }
            else -> Unit
        }
        return result
    }

    private fun tryPivot(
        company: CompanyState,
        demandBySegment: Map<MarketSegment, Int>,
        supplierCountBySegment: Map<MarketSegment, Int>,
        random: Random
    ) {
        val currentOpportunity = demandBySegment.getValue(company.focus).toDouble() /
            supplierCountBySegment.getValue(company.focus).coerceAtLeast(1)
        val target = MarketSegment.values().maxBy { segment ->
            demandBySegment.getValue(segment).toDouble() /
                supplierCountBySegment.getValue(segment).coerceAtLeast(1)
        }
        val targetOpportunity = demandBySegment.getValue(target).toDouble() /
            supplierCountBySegment.getValue(target).coerceAtLeast(1)

        val traits = company.directorTraits
        val opportunityThreshold = DirectorEconomy.pivotOpportunityThreshold(traits)
        val pivotProbability = DirectorEconomy.pivotProbability(traits)
        if (target != company.focus &&
            targetOpportunity > currentOpportunity * opportunityThreshold &&
            random.nextDouble() < pivotProbability
        ) {
            val newStrategy = StrategyProfile.values().firstOrNull { it.focus == target }
                ?: StrategyProfile.NICHE
            company.cash -= 7_500_000.0
            company.focus = newStrategy.focus
            company.modelAgeQuarters = 0
            company.modelRefreshCount++
            company.quality = newStrategy.quality
            company.priceMultiplier = newStrategy.priceMultiplier
            company.productionCostRatio = newStrategy.productionCostRatio
            company.price = target.referencePrice * newStrategy.priceMultiplier
            company.capacity = (company.capacity * 0.82).toInt().coerceAtLeast(900)
            company.lossStreak = 0
        }
    }
}
