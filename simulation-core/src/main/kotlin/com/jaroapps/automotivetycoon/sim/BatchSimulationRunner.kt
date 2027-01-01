package com.jaroapps.automotivetycoon.sim

import kotlin.math.max

data class BatchExperimentConfig(
    val years: Int = 40,
    val startingCompanies: Int = 10,
    val firstSeed: Long = 1L,
    val seedsPerScenario: Int = 5,
    val volatilityLevels: List<Double> = listOf(0.05, 0.25, 0.45),
    val researchLevels: List<MarketResearchLevel> = MarketResearchLevel.values().toList(),
    val strategies: List<StrategyProfile> = StrategyProfile.values().toList(),
    val annualEntryProbability: Double = 0.30,
    val blackSwanProbabilityPerYear: Double = 0.30,
    val maxCompanies: Int = 50,
    val directors: List<DirectorArchetype> = listOf(DirectorArchetype.BALANCED)
) {
    init {
        require(years in 1..200)
        require(startingCompanies in 2..20)
        require(seedsPerScenario in 1..500)
        require(volatilityLevels.isNotEmpty())
        require(volatilityLevels.all { it in 0.0..0.5 })
        require(researchLevels.isNotEmpty())
        require(strategies.isNotEmpty())
        require(annualEntryProbability in 0.0..1.0)
        require(blackSwanProbabilityPerYear in 0.0..1.0)
        require(maxCompanies >= startingCompanies)
        require(directors.isNotEmpty())
    }

    val scenarioCount: Int
        get() = volatilityLevels.size * researchLevels.size * strategies.size * directors.size

    val totalRuns: Int
        get() = scenarioCount * seedsPerScenario
}

data class BatchScenarioSummary(
    val strategy: StrategyProfile,
    val directorArchetype: DirectorArchetype,
    val researchLevel: MarketResearchLevel,
    val demandVolatility: Double,
    val runs: Int,
    val playerBankruptcies: Int,
    val playerBankruptcyRate: Double,
    val medianPlayerCash: Double,
    val medianIndustryCash: Double,
    val averageActiveCompanies: Double,
    val averageEntrants: Double,
    val averageBankruptcies: Double,
    val averageMarketEvents: Double,
    val averageUnsoldInventory: Double,
    val averagePlayerForecastErrorRate: Double,
    val averagePotentialBuyers: Double,
    val averageMarketPurchaseBudget: Double,
    val averagePlayerModelAgeQuarters: Double,
    val averagePlayerModelRefreshCount: Double,
    val averagePlayerSpecializationExperienceYears: Double,
    val averagePlayerBrandAwareness: Double,
    val averagePlayerBrandReputation: Double,
    val averagePlayerBrandSatisfaction: Double,
    val averagePlayerBrandLoyalty: Double,
    val averagePlayerPeakToTroughCashDrawdown: Double,
    val averagePlayerWorstQuarterlyOperatingProfit: Double
)

data class BatchExperimentResult(
    val config: BatchExperimentConfig,
    val scenarios: List<BatchScenarioSummary>
) {
    val totalRuns: Int
        get() = scenarios.sumOf { it.runs }
}

class BatchSimulationRunner(
    private val engine: SimulationEngine = SimulationEngine()
) {
    fun run(config: BatchExperimentConfig): BatchExperimentResult {
        val summaries = mutableListOf<BatchScenarioSummary>()

        for (strategy in config.strategies) {
            for (director in config.directors) {
                for (researchLevel in config.researchLevels) {
                    for (volatility in config.volatilityLevels) {
                    val results = (0 until config.seedsPerScenario).map { seedOffset ->
                        engine.run(
                            SimulationConfig(
                                years = config.years,
                                startingCompanies = config.startingCompanies,
                                demandVolatility = volatility,
                                annualEntryProbability = config.annualEntryProbability,
                                randomSeed = config.firstSeed + seedOffset,
                                playerStrategy = strategy,
                                playerDirector = director,
                                playerResearchLevel = researchLevel,
                                maxCompanies = config.maxCompanies,
                                blackSwanProbabilityPerYear = config.blackSwanProbabilityPerYear
                            )
                        )
                    }

                    val finalSnapshots = results.map { it.history.last() }
                    val playerBankruptcies = results.count { it.playerBankrupt }
                    summaries += BatchScenarioSummary(
                        strategy = strategy,
                        directorArchetype = director,
                        researchLevel = researchLevel,
                        demandVolatility = volatility,
                        runs = results.size,
                        playerBankruptcies = playerBankruptcies,
                        playerBankruptcyRate = playerBankruptcies.toDouble() / results.size,
                        medianPlayerCash = median(results.map { it.playerFinal?.cash ?: 0.0 }),
                        medianIndustryCash = median(finalSnapshots.map { it.industryCash }),
                        averageActiveCompanies = finalSnapshots.map { it.activeCompanyCount.toDouble() }.average(),
                        averageEntrants = results.map { it.totalEntrants.toDouble() }.average(),
                        averageBankruptcies = results.map { it.totalBankruptcies.toDouble() }.average(),
                        averageMarketEvents = results.map { it.totalMarketEvents.toDouble() }.average(),
                        averageUnsoldInventory = finalSnapshots.map { it.industryInventory.toDouble() }.average(),
                        averagePlayerForecastErrorRate = results.map { result ->
                            val errors = result.history.flatMap { it.companies }
                                .filter { it.isPlayer && it.isActive && it.actualDemand > 0 }
                                .map { company ->
                                    kotlin.math.abs(company.forecastDemand - company.actualDemand).toDouble() /
                                        company.actualDemand
                                }
                            errors.average().takeIf { it.isFinite() } ?: 1.0
                        }.average(),
                        averagePotentialBuyers = finalSnapshots
                            .map { it.totalPotentialBuyers.toDouble() }.average(),
                        averageMarketPurchaseBudget = finalSnapshots
                            .map { it.totalPurchaseBudget }.average(),
                        averagePlayerModelAgeQuarters = results
                            .map { it.playerFinal?.modelAgeQuarters?.toDouble() ?: 0.0 }.average(),
                        averagePlayerModelRefreshCount = results
                            .map { it.playerFinal?.modelRefreshCount?.toDouble() ?: 0.0 }.average(),
                        averagePlayerSpecializationExperienceYears = results
                            .map { it.playerFinal?.specializationExperienceYears ?: 0.0 }.average(),
                        averagePlayerBrandAwareness = results.map { it.playerFinal?.brandAwareness ?: 0.0 }.average(),
                        averagePlayerBrandReputation = results.map { it.playerFinal?.brandReputation ?: 0.0 }.average(),
                        averagePlayerBrandSatisfaction = results.map { it.playerFinal?.brandSatisfaction ?: 0.0 }.average(),
                        averagePlayerBrandLoyalty = results.map { it.playerFinal?.brandLoyalty ?: 0.0 }.average(),
                        averagePlayerPeakToTroughCashDrawdown = results.map { result ->
                            var peak = 0.0
                            var worstDrawdown = 0.0
                            result.history.forEach { quarter ->
                                peak = max(peak, quarter.playerCash)
                                if (peak > 0.0) {
                                    worstDrawdown = max(worstDrawdown, (peak - quarter.playerCash) / peak)
                                }
                            }
                            worstDrawdown
                        }.average(),
                        averagePlayerWorstQuarterlyOperatingProfit = results.map { result ->
                            result.history.mapNotNull { quarter ->
                                quarter.companies.firstOrNull { it.isPlayer }?.operatingProfit
                            }.minOrNull() ?: 0.0
                        }.average()
                    )
                    }
                }
            }
        }

        return BatchExperimentResult(config, summaries)
    }

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 0) {
            (sorted[middle - 1] + sorted[middle]) / 2.0
        } else {
            sorted[middle]
        }
    }
}
