package com.jaroapps.automotivetycoon.sim

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Quarterly industry simulation.
 *
 * This is still a balance prototype, but unlike the first version it models:
 * - a changing macro purchasing-power index;
 * - persistent but mean-reverting shifts in segment preferences;
 * - temporary positive and negative market shocks;
 * - noisy demand forecasts with paid research improving forecast precision;
 * - production decisions made before actual sales are known;
 * - inventory carrying costs and sustained-loss bankruptcy;
 * - demand-driven market entry and limited AI strategy pivots.
 *
 * All random decisions are isolated to the seeded Random instance.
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
        var brandStrength: Double,
        var forecastAccuracy: Double,
        var inventory: Int = 0,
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

    private val competitorNames = listOf(
        "Aozora Motors", "Rheinwerk", "Scuderia Vellari", "Nordmark Automotive",
        "Voltara", "Atlas Mobility", "Crown Automotive", "Eastline Motors",
        "Vantage Works", "Orion Mobility", "Pioneer Auto", "Silverpeak Motors",
        "Meridian Automotive", "Kestrel Motors", "Northstar Vehicles"
    )

    fun run(config: SimulationConfig): SimulationResult {
        val random = Random(config.randomSeed)
        var nextCompanyNumber = 0
        var purchasingPower = 1.0
        var totalEntrants = 0
        var totalBankruptcies = 0
        var totalMarketEvents = 0
        var activeEvent: ActiveEvent? = null
        var previousUnmetDemandRate = 0.25

        val preferenceWeights = MarketSegment.values()
            .associateWith { it.initialDemandWeight }
            .toMutableMap()

        fun createCompany(
            name: String,
            isPlayer: Boolean,
            strategy: StrategyProfile,
            initialCash: Double,
            capacityScale: Double,
            brandStrength: Double,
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
                brandStrength = brandStrength,
                forecastAccuracy = researchAccuracy
            )
        }

        val companies = mutableListOf<CompanyState>()
        companies += createCompany(
            name = "Your Motor Company",
            isPlayer = true,
            strategy = config.playerStrategy,
            initialCash = 250_000_000.0,
            capacityScale = 1.0,
            brandStrength = 0.52,
            researchAccuracy = config.playerResearchLevel.forecastAccuracy
        )

        val profiles = StrategyProfile.values().filter { it != StrategyProfile.NICHE }
        for (index in 1 until config.startingCompanies) {
            val strategy = profiles[(index - 1) % profiles.size]
            val name = competitorNames.getOrElse(index - 1) { "Independent Motors ${index}" }
            val initialCash = 150_000_000.0 + random.nextDouble(0.0, 100_000_000.0)
            val aiResearch = (0.34 + random.nextDouble(0.0, 0.34)).coerceIn(0.25, 0.78)
            companies += createCompany(
                name = name,
                isPlayer = false,
                strategy = strategy,
                initialCash = initialCash,
                capacityScale = random.nextDouble(0.82, 1.18),
                brandStrength = random.nextDouble(0.35, 0.72),
                researchAccuracy = aiResearch
            )
        }

        val history = mutableListOf<QuarterSnapshot>()

        repeat(config.years * 4) { turnIndex ->
            val year = turnIndex / 4 + 1
            val quarter = turnIndex % 4 + 1

            // The macro index returns slowly toward normal, but shocks and volatility
            // can keep purchasing power below or above trend for multiple quarters.
            val macroNoise = random.nextDouble(-1.0, 1.0) *
                (0.004 + config.demandVolatility * 0.035)
            purchasingPower = (
                purchasingPower + (1.0 - purchasingPower) * 0.035 + macroNoise
            ).coerceIn(0.58, 1.42)

            if (activeEvent == null &&
                random.nextDouble() < config.blackSwanProbabilityPerYear / 4.0
            ) {
                activeEvent = createEvent(random)
                totalMarketEvents++
            }

            val event = activeEvent
            val eventDemandMultiplier = eventDemandMultiplier(event)
            val eventSupplyMultiplier = eventSupplyMultiplier(event)
            val eventPreferenceMultipliers = eventPreferenceMultipliers(event)

            // Preferences drift gradually and have a mild pull toward their long-run
            // baseline, preventing random walks from permanently pinning a segment.
            for (segment in MarketSegment.values()) {
                val baseline = segment.initialDemandWeight
                val drift = (baseline - preferenceWeights.getValue(segment)) * 0.018
                val noise = random.nextDouble(-1.0, 1.0) *
                    config.demandVolatility * 0.012
                preferenceWeights[segment] = (
                    preferenceWeights.getValue(segment) + drift + noise
                ).coerceAtLeast(0.025)
            }

            val adjustedWeights = MarketSegment.values().associateWith { segment ->
                preferenceWeights.getValue(segment) *
                    eventPreferenceMultipliers.getValue(segment)
            }
            val adjustedWeightTotal = adjustedWeights.values.sum().coerceAtLeast(0.0001)
            val totalDemand = (
                config.baseQuarterlyDemand * purchasingPower * eventDemandMultiplier
            ).toInt().coerceAtLeast(0)

            val demandBySegment = MarketSegment.values().associateWith { segment ->
                (totalDemand * adjustedWeights.getValue(segment) / adjustedWeightTotal)
                    .toInt().coerceAtLeast(0)
            }

            val activeAtStart = companies.filter { it.active }
            for (company in activeAtStart) {
                val targetPrice = company.focus.referencePrice * company.priceMultiplier
                val inventoryPressure = company.inventory.toDouble() /
                    company.capacity.coerceAtLeast(1)
                val priceAdjustment = when {
                    inventoryPressure > 0.65 -> -0.025
                    inventoryPressure > 0.35 -> -0.012
                    else -> 0.004
                }
                company.price = (
                    company.price * (1.0 + priceAdjustment + random.nextDouble(-0.004, 0.004))
                ).coerceIn(targetPrice * 0.68, targetPrice * 1.65)
            }

            // Estimate the addressable demand each active manufacturer can attract.
            val expectedDemand = mutableMapOf<String, Double>()
            val supplierCountBySegment = MarketSegment.values().associateWith { segment ->
                activeAtStart.count { it.focus == segment }
            }

            for (segment in MarketSegment.values()) {
                val suppliers = activeAtStart.filter { it.focus == segment }
                if (suppliers.isEmpty()) continue

                val scores = suppliers.associateWith { company ->
                    val priceFit = (segment.referencePrice / company.price).coerceIn(0.48, 1.60)
                    val qualityFit = 0.70 + company.quality * 0.55
                    val brandFit = 0.82 + company.brandStrength * 0.34
                    (priceFit * qualityFit * brandFit).coerceAtLeast(0.02)
                }
                val scoreTotal = scores.values.sum().coerceAtLeast(0.0001)
                val segmentDemand = demandBySegment.getValue(segment).toDouble()
                for (company in suppliers) {
                    expectedDemand[company.id] =
                        segmentDemand * scores.getValue(company) / scoreTotal
                }
            }

            val quarterMetrics = mutableListOf<CompanyQuarterResult>()
            for (company in activeAtStart) {
                val expected = expectedDemand[company.id] ?: 0.0

                // Forecast error is centred on zero. Better research narrows the
                // error band, but even premium research cannot remove uncertainty.
                val forecastNoise = random.nextDouble(-1.0, 1.0) *
                    (1.0 - company.forecastAccuracy) *
                    (0.24 + config.demandVolatility * 0.55)
                val forecastDemand = (expected * (1.0 + forecastNoise))
                    .coerceAtLeast(0.0)
                val targetInventory = (forecastDemand * 0.10).toInt()
                // Replenish the forecasted sales volume and only top up to the
                // target safety stock. Do not add a permanent production surplus.
                val desiredProduction = (
                    forecastDemand + targetInventory - company.inventory
                ).toInt().coerceAtLeast(0)
                val effectiveCapacity = (
                    company.capacity * eventSupplyMultiplier
                ).toInt().coerceAtLeast(0)
                val unitsProduced = desiredProduction.coerceAtMost(effectiveCapacity)
                company.inventory += unitsProduced

                // Buyers allocated to a firm who cannot find a unit are recorded as
                // unmet demand; they are not silently converted into sales.
                val unitsSold = min(company.inventory, expected.toInt().coerceAtLeast(0))
                company.inventory -= unitsSold

                val revenue = unitsSold * company.price
                val productionCashCost =
                    unitsProduced * company.price * company.productionCostRatio
                val fixedCosts = 4_800_000.0 + company.capacity * 105.0
                val marketingCosts = 650_000.0 + company.brandStrength * 700_000.0
                val researchExpense = if (company.isPlayer) {
                    config.playerResearchLevel.quarterlyCost
                } else {
                    350_000.0 + company.forecastAccuracy * 1_300_000.0
                }
                val storageCosts = company.inventory * company.price *
                    company.productionCostRatio * 0.004
                val eventDisruptionCosts = if (
                    event?.type == MarketEventType.SUPPLY_CHAIN_CRISIS
                ) {
                    company.capacity * 55.0 * event.severity
                } else {
                    0.0
                }

                val operatingProfit = revenue - productionCashCost -
                    fixedCosts - marketingCosts - researchExpense -
                    storageCosts - eventDisruptionCosts

                company.cash += operatingProfit
                company.cumulativeRevenue += revenue
                company.cumulativeUnitsSold += unitsSold.toLong()
                if (operatingProfit < 0.0) company.lossStreak++ else company.lossStreak = 0

                val sellThrough = if (unitsProduced == 0) 0.0
                    else unitsSold.toDouble() / unitsProduced
                val inventoryRatio = company.inventory.toDouble() /
                    company.capacity.coerceAtLeast(1)
                val brandChange = (if (sellThrough >= 0.90) 0.003 else -0.0015) -
                    (if (inventoryRatio > 0.60) 0.001 else 0.0)
                company.brandStrength = (company.brandStrength + brandChange)
                    .coerceIn(0.10, 0.95)

                quarterMetrics += CompanyQuarterResult(
                    companyId = company.id,
                    companyName = company.name,
                    isPlayer = company.isPlayer,
                    focus = company.focus,
                    cash = company.cash,
                    revenue = revenue,
                    operatingProfit = operatingProfit,
                    unitsProduced = unitsProduced,
                    unitsSold = unitsSold,
                    inventory = company.inventory,
                    forecastDemand = forecastDemand.toInt(),
                    researchExpense = researchExpense,
                    marketShare = 0.0,
                    brandStrength = company.brandStrength,
                    isActive = true
                )
            }

            // A company may pivot after repeated losses if another segment has a
            // materially better demand-to-capacity opportunity. The player remains
            // in control of their selected strategy in this prototype.
            if (quarter == 4) {
                for (company in activeAtStart.filter {
                    !it.isPlayer && it.lossStreak >= 3 && it.cash > 25_000_000.0 &&
                        it.inventory < it.capacity * 0.30
                }) {
                    tryPivot(
                        company = company,
                        demandBySegment = demandBySegment,
                        supplierCountBySegment = supplierCountBySegment,
                        random = random
                    )
                }
            }

            val newlyBankrupt = activeAtStart.filter { company ->
                company.cash < 0.0 ||
                    (company.lossStreak >= 8 && company.cash < 32_000_000.0)
            }
            newlyBankrupt.forEach { company ->
                company.active = false
                // Insolvency liquidates remaining stock at a steep discount.
                company.cash += company.inventory * company.price *
                    company.productionCostRatio * 0.18
                company.inventory = 0
                totalBankruptcies++
            }

            val quarterSales = quarterMetrics.sumOf { it.unitsSold }
            val metricsByCompany = quarterMetrics.associateBy { it.companyId }
            val soldBySegment = MarketSegment.values().associateWith { 0 }.toMutableMap()
            quarterMetrics.forEach { metric ->
                soldBySegment[metric.focus] =
                    soldBySegment.getValue(metric.focus) + metric.unitsSold
            }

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
                        cash = company.cash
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
                        researchExpense = 0.0,
                        marketShare = company.latestMarketShare,
                        brandStrength = company.brandStrength,
                        isActive = company.active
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
                    preferenceWeight = adjustedWeights.getValue(segment) / adjustedWeightTotal
                )
            }

            val unmetDemand = segmentResults.sumOf { it.unmetDemand }
            previousUnmetDemandRate = if (totalDemand == 0) 0.0
                else unmetDemand.toDouble() / totalDemand
            val activeCountBeforeEntry = companies.count { it.active }

            // Entry is driven by actual unmet demand and falls as the market becomes
            // crowded. maxCompanies is a safety ceiling, not the normal growth rule.
            val entryOpportunity = (0.30 + previousUnmetDemandRate * 1.70)
                .coerceIn(0.30, 1.35)
            val crowding = (
                1.0 - (activeCountBeforeEntry.toDouble() / config.maxCompanies).let { it * it } * 0.68
            ).coerceIn(0.12, 1.0)
            val entryProbability = config.annualEntryProbability / 4.0 *
                entryOpportunity * crowding

            if (activeCountBeforeEntry < config.maxCompanies &&
                random.nextDouble() < entryProbability
            ) {
                val entrySegment = MarketSegment.values().maxBy { segment ->
                    val demand = demandBySegment.getValue(segment).toDouble()
                    val capacity = activeAtStart
                        .filter { it.focus == segment }
                        .sumOf { it.capacity.toDouble() }
                    demand / (capacity + 1_000.0)
                }
                val strategy = StrategyProfile.values()
                    .firstOrNull { it.focus == entrySegment }
                    ?: StrategyProfile.NICHE
                val newName = competitorNames.getOrElse(nextCompanyNumber - 1) {
                    "Independent Motors ${nextCompanyNumber}"
                }
                companies += createCompany(
                    name = newName,
                    isPlayer = false,
                    strategy = strategy,
                    initialCash = 82_000_000.0 + random.nextDouble(0.0, 28_000_000.0),
                    capacityScale = 0.48,
                    brandStrength = 0.26,
                    researchAccuracy = 0.34 + random.nextDouble(0.0, 0.22)
                )
                totalEntrants++
            }

            // Include entrants in the same quarter snapshot, but they begin trading
            // in the following quarter.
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
                        researchExpense = 0.0,
                        marketShare = 0.0,
                        brandStrength = company.brandStrength,
                        isActive = company.active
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
                marketEvent = eventSnapshot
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
                brandStrength = company.brandStrength,
                isActive = company.active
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

    private fun createEvent(random: Random): ActiveEvent {
        val weights = listOf(
            MarketEventType.RECESSION to 0.25,
            MarketEventType.FUEL_PRICE_SHOCK to 0.18,
            MarketEventType.SUPPLY_CHAIN_CRISIS to 0.18,
            MarketEventType.EXPORT_BOOM to 0.13,
            MarketEventType.CONSUMER_BOOM to 0.13,
            MarketEventType.SPORTS_TREND to 0.13
        )
        val pick = random.nextDouble()
        var cumulative = 0.0
        val type = weights.first { (candidate, weight) ->
            cumulative += weight
            pick <= cumulative || candidate == weights.last().first
        }.first
        return ActiveEvent(
            type = type,
            severity = random.nextDouble(0.65, 1.35),
            remainingQuarters = random.nextInt(2, 7)
        )
    }

    private fun eventDemandMultiplier(event: ActiveEvent?): Double {
        if (event == null) return 1.0
        val shock = event.severity
        return when (event.type) {
            MarketEventType.RECESSION -> 1.0 - 0.22 * shock
            MarketEventType.FUEL_PRICE_SHOCK -> 1.0 - 0.035 * shock
            MarketEventType.SUPPLY_CHAIN_CRISIS -> 1.0
            MarketEventType.EXPORT_BOOM -> 1.0 + 0.20 * shock
            MarketEventType.CONSUMER_BOOM -> 1.0 + 0.16 * shock
            MarketEventType.SPORTS_TREND -> 1.0 + 0.025 * shock
        }
    }

    private fun eventSupplyMultiplier(event: ActiveEvent?): Double {
        if (event?.type != MarketEventType.SUPPLY_CHAIN_CRISIS) return 1.0
        return (1.0 - 0.28 * event.severity).coerceIn(0.55, 0.90)
    }

    private fun eventPreferenceMultipliers(
        event: ActiveEvent?
    ): Map<MarketSegment, Double> {
        val result = MarketSegment.values().associateWith { 1.0 }.toMutableMap()
        if (event == null) return result

        val strength = event.severity
        when (event.type) {
            MarketEventType.RECESSION -> {
                result[MarketSegment.ECONOMY] = 1.0 + 0.22 * strength
                result[MarketSegment.FAMILY] = 1.0 + 0.08 * strength
                result[MarketSegment.SPORT] = 1.0 - 0.16 * strength
                result[MarketSegment.PREMIUM] = 1.0 - 0.22 * strength
            }
            MarketEventType.FUEL_PRICE_SHOCK -> {
                result[MarketSegment.ECONOMY] = 1.0 + 0.24 * strength
                result[MarketSegment.FAMILY] = 1.0 + 0.10 * strength
                result[MarketSegment.SUV] = 1.0 - 0.22 * strength
                result[MarketSegment.SPORT] = 1.0 - 0.13 * strength
            }
            MarketEventType.SPORTS_TREND -> {
                result[MarketSegment.SPORT] = 1.0 + 0.75 * strength
                result[MarketSegment.PREMIUM] = 1.0 + 0.12 * strength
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

        if (target != company.focus && targetOpportunity > currentOpportunity * 1.35 &&
            random.nextDouble() < 0.65
        ) {
            val newStrategy = StrategyProfile.values().firstOrNull { it.focus == target }
                ?: StrategyProfile.NICHE
            company.cash -= 7_500_000.0
            company.focus = newStrategy.focus
            company.quality = newStrategy.quality
            company.priceMultiplier = newStrategy.priceMultiplier
            company.productionCostRatio = newStrategy.productionCostRatio
            company.price = target.referencePrice * newStrategy.priceMultiplier
            company.capacity = (company.capacity * 0.82).toInt().coerceAtLeast(900)
            company.brandStrength = (company.brandStrength - 0.07).coerceAtLeast(0.10)
            company.lossStreak = 0
        }
    }
}
