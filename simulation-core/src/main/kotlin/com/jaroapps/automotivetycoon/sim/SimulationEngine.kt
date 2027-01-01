package com.jaroapps.automotivetycoon.sim

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Deterministic quarterly market prototype.
 *
 * The current rules are intentionally simple and exist to make the first
 * end-to-end experiment possible. They are not final game-balance formulas.
 */
class SimulationEngine {

    private data class CompanyState(
        val id: String,
        val name: String,
        val isPlayer: Boolean,
        var focus: MarketSegment,
        val quality: Double,
        val productionCostRatio: Double,
        var price: Double,
        var capacity: Int,
        var cash: Double,
        var brandStrength: Double,
        var inventory: Int = 0,
        var lossStreak: Int = 0,
        var active: Boolean = true,
        var cumulativeRevenue: Double = 0.0,
        var cumulativeUnitsSold: Long = 0,
        var latestMarketShare: Double = 0.0
    )

    private val competitorNames = listOf(
        "Aozora Motors", "Rheinwerk", "Scuderia Vellari", "Nordmark Automotive",
        "Voltara", "Atlas Mobility", "Crown Automotive", "Eastline Motors",
        "Vantage Works", "Orion Mobility", "Pioneer Auto", "Silverpeak Motors"
    )

    fun run(config: SimulationConfig): SimulationResult {
        val random = Random(config.randomSeed)
        var nextCompanyNumber = 0
        var marketScale = 1.0
        var totalEntrants = 0
        var totalBankruptcies = 0

        val demandWeights = MarketSegment.values()
            .associateWith { it.initialDemandWeight }
            .toMutableMap()

        fun createCompany(
            name: String,
            isPlayer: Boolean,
            strategy: StrategyProfile,
            initialCash: Double,
            capacityScale: Double,
            brandStrength: Double
        ): CompanyState {
            val id = "company-${nextCompanyNumber++}"
            return CompanyState(
                id = id,
                name = name,
                isPlayer = isPlayer,
                focus = strategy.focus,
                quality = strategy.quality,
                productionCostRatio = strategy.productionCostRatio,
                price = strategy.focus.referencePrice * strategy.priceMultiplier,
                capacity = (7_000 * strategy.capacityMultiplier * capacityScale).toInt().coerceAtLeast(1_000),
                cash = initialCash,
                brandStrength = brandStrength
            )
        }

        val companies = mutableListOf<CompanyState>()
        companies += createCompany(
            name = "Your Motor Company",
            isPlayer = true,
            strategy = config.playerStrategy,
            initialCash = 420_000_000.0,
            capacityScale = 1.0,
            brandStrength = 0.52
        )

        val profiles = StrategyProfile.values().filter { it != StrategyProfile.NICHE }
        for (index in 1 until config.startingCompanies) {
            val strategy = profiles[(index - 1) % profiles.size]
            val name = competitorNames.getOrElse(index - 1) { "Independent Motors ${index}" }
            companies += createCompany(
                name = name,
                isPlayer = false,
                strategy = strategy,
                initialCash = 260_000_000.0 + random.nextDouble(0.0, 100_000_000.0),
                capacityScale = random.nextDouble(0.82, 1.18),
                brandStrength = random.nextDouble(0.35, 0.72)
            )
        }

        val history = mutableListOf<QuarterSnapshot>()

        repeat(config.years * 4) { turnIndex ->
            val year = turnIndex / 4 + 1
            val quarter = turnIndex % 4 + 1

            marketScale = (marketScale + random.nextDouble(-0.008, 0.010) *
                (0.35 + config.demandVolatility)).coerceIn(0.65, 1.65)

            for (segment in MarketSegment.values()) {
                val shock = random.nextDouble(-1.0, 1.0) * config.demandVolatility * 0.012
                demandWeights[segment] = max(0.04, demandWeights.getValue(segment) + shock)
            }
            val weightTotal = demandWeights.values.sum().coerceAtLeast(0.0001)
            val demandBySegment = MarketSegment.values().associateWith { segment ->
                (config.baseQuarterlyDemand * marketScale *
                    (demandWeights.getValue(segment) / weightTotal)).toInt().coerceAtLeast(0)
            }

            val activeAtStart = companies.filter { it.active }
            for (company in activeAtStart) {
                val target = company.focus.referencePrice * strategyPriceMultiplier(company)
                val inventoryPressure = (company.inventory.toDouble() / company.capacity.coerceAtLeast(1))
                    .coerceIn(0.0, 2.0)
                val adjustment = if (inventoryPressure > 0.45) -0.012 else 0.003
                company.price = (company.price * (1.0 + adjustment + random.nextDouble(-0.003, 0.003)))
                    .coerceIn(target * 0.72, target * 1.55)
            }

            val expectedDemand = mutableMapOf<String, Double>()
            for (segment in MarketSegment.values()) {
                val suppliers = activeAtStart.filter { it.focus == segment }
                if (suppliers.isEmpty()) continue

                val scores = suppliers.associateWith { company ->
                    val priceFit = (segment.referencePrice / company.price).coerceIn(0.55, 1.55)
                    val qualityFit = 0.72 + company.quality * 0.52
                    val brandFit = 0.82 + company.brandStrength * 0.34
                    (priceFit * qualityFit * brandFit).coerceAtLeast(0.02)
                }
                val scoreTotal = scores.values.sum().coerceAtLeast(0.0001)
                val segmentDemand = demandBySegment.getValue(segment).toDouble()
                for (company in suppliers) {
                    expectedDemand[company.id] = segmentDemand * scores.getValue(company) / scoreTotal
                }
            }

            val quarterMetrics = mutableListOf<CompanyQuarterResult>()
            for (company in activeAtStart) {
                val expected = expectedDemand[company.id] ?: 0.0
                val desiredInventory = (expected * 0.08).toInt()
                val plannedProduction = ((expected * 1.04).toInt() + desiredInventory - company.inventory)
                    .coerceIn(0, company.capacity)
                company.inventory += plannedProduction

                val unitsSold = min(company.inventory, expected.toInt().coerceAtLeast(0))
                company.inventory -= unitsSold

                val revenue = unitsSold * company.price
                val productionCost = plannedProduction * company.price * company.productionCostRatio
                val fixedCosts = 2_400_000.0 + company.capacity * 65.0
                val holdingCosts = company.inventory * company.price * 0.0015
                val marketingCosts = 180_000.0 + (1.0 - company.brandStrength) * 260_000.0
                val operatingProfit = revenue - productionCost - fixedCosts - holdingCosts - marketingCosts

                company.cash += operatingProfit
                company.cumulativeRevenue += revenue
                company.cumulativeUnitsSold += unitsSold.toLong()
                if (operatingProfit < 0.0) company.lossStreak++ else company.lossStreak = 0

                val sellThrough = if (plannedProduction == 0) 0.0 else unitsSold.toDouble() / plannedProduction
                company.brandStrength = (company.brandStrength +
                    if (sellThrough >= 0.82) 0.003 else -0.002).coerceIn(0.10, 0.95)

                quarterMetrics += CompanyQuarterResult(
                    companyId = company.id,
                    companyName = company.name,
                    isPlayer = company.isPlayer,
                    focus = company.focus,
                    cash = company.cash,
                    revenue = revenue,
                    operatingProfit = operatingProfit,
                    unitsProduced = plannedProduction,
                    unitsSold = unitsSold,
                    marketShare = 0.0,
                    brandStrength = company.brandStrength,
                    isActive = true
                )
            }

            val newlyBankrupt = activeAtStart.filter { company ->
                company.cash < -35_000_000.0 || (company.lossStreak >= 8 && company.cash < 40_000_000.0)
            }
            newlyBankrupt.forEach { company ->
                company.active = false
                totalBankruptcies++
            }

            val quarterSales = quarterMetrics.sumOf { it.unitsSold }
            val metricsByCompany = quarterMetrics.associateBy { it.companyId }
            val snapshotCompanies = companies.map { company ->
                val current = metricsByCompany[company.id]
                if (current != null) {
                    val marketShare = if (quarterSales == 0) 0.0 else current.unitsSold.toDouble() / quarterSales
                    company.latestMarketShare = marketShare
                    current.copy(marketShare = marketShare, isActive = company.active)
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
                        marketShare = company.latestMarketShare,
                        brandStrength = company.brandStrength,
                        isActive = company.active
                    )
                }
            }

            val soldBySegment = MarketSegment.values().associateWith { 0 }.toMutableMap()
            quarterMetrics.forEach { metric ->
                soldBySegment[metric.focus] = soldBySegment.getValue(metric.focus) + metric.unitsSold
            }

            val entrantThisQuarter = if (
                companies.count { it.active } < config.maxCompanies &&
                random.nextDouble() < config.annualEntryProbability / 4.0
            ) {
                val entrySegment = MarketSegment.values().maxBy { segment ->
                    val demand = demandBySegment.getValue(segment).toDouble()
                    val capacity = activeAtStart.filter { it.focus == segment }.sumOf { it.capacity.toDouble() }
                    demand / (capacity + 1_000.0)
                }
                val profile = StrategyProfile.values().firstOrNull { it.focus == entrySegment }
                    ?: StrategyProfile.NICHE
                companies += createCompany(
                    name = "New Horizon Motors ${year}-${quarter}",
                    isPlayer = false,
                    strategy = profile,
                    initialCash = 95_000_000.0,
                    capacityScale = 0.48,
                    brandStrength = 0.28
                )
                totalEntrants++
                1
            } else {
                0
            }

            val segmentResults = MarketSegment.values().map { segment ->
                val demand = demandBySegment.getValue(segment)
                val sold = soldBySegment.getValue(segment)
                SegmentQuarterResult(
                    segment = segment,
                    demand = demand,
                    unitsSold = sold,
                    unmetDemand = (demand - sold).coerceAtLeast(0)
                )
            }

            // New entrants appear in the report from the quarter in which they enter.
            val reportCompanies = (snapshotCompanies + companies
                .filter { it.id !in snapshotCompanies.map(CompanyQuarterResult::companyId) }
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
                        marketShare = 0.0,
                        brandStrength = company.brandStrength,
                        isActive = company.active
                    )
                })

            history += QuarterSnapshot(
                year = year,
                quarter = quarter,
                totalDemand = demandBySegment.values.sum(),
                segments = segmentResults,
                companies = reportCompanies,
                activeCompanyCount = companies.count { it.active },
                totalEntrants = totalEntrants,
                totalBankruptcies = totalBankruptcies
            )

            check(entrantThisQuarter in 0..1)
            check(reportCompanies.all { it.unitsProduced >= 0 && it.unitsSold >= 0 })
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
                latestMarketShare = company.latestMarketShare,
                brandStrength = company.brandStrength,
                isActive = company.active
            )
        }.sortedWith(compareByDescending<CompanyFinalState> { it.isActive }.thenByDescending { it.cumulativeRevenue })

        return SimulationResult(
            config = config,
            history = history,
            finalCompanies = finalCompanies,
            totalEntrants = totalEntrants,
            totalBankruptcies = totalBankruptcies
        )
    }

    private fun strategyPriceMultiplier(company: CompanyState): Double = when (company.focus) {
        MarketSegment.ECONOMY -> 0.88
        MarketSegment.FAMILY -> 0.98
        MarketSegment.SUV -> 1.02
        MarketSegment.SPORT -> 1.22
        MarketSegment.PREMIUM -> 1.28
    }
}
