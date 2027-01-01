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

data class BatchEpochSegmentSummary(
    val epochStartYear: Int,
    val epochEndYear: Int,
    val segment: MarketSegment,
    val aiActiveCompanyQuarters: Int,
    val aiRevenue: Double,
    val aiOperatingProfit: Double,
    val averageAiOperatingProfitPerCompanyQuarter: Double,
    val aiOperatingMargin: Double,
    val profitableAiCompanyQuarterRate: Double,
    val averageMarketPreferenceWeight: Double,
    val aiPivotsIntoSegment: Int,
    val aiPivotsOutOfSegment: Int,
    val aiBankruptcies: Int
)

data class BatchExperimentResult(
    val config: BatchExperimentConfig,
    val scenarios: List<BatchScenarioSummary>,
    val epochSegments: List<BatchEpochSegmentSummary> = emptyList()
) {
    val totalRuns: Int
        get() = scenarios.sumOf { it.runs }
}

class BatchSimulationRunner(
    private val engine: SimulationEngine = SimulationEngine()
) {
    private data class EpochSegmentKey(
        val epochStartYear: Int,
        val segment: MarketSegment
    )

    private data class PreviousAiCompanyState(
        val focus: MarketSegment,
        val isActive: Boolean
    )

    private class EpochSegmentAccumulator {
        var aiActiveCompanyQuarters: Int = 0
        var aiRevenue: Double = 0.0
        var aiOperatingProfit: Double = 0.0
        var profitableAiCompanyQuarters: Int = 0
        var preferenceWeightSum: Double = 0.0
        var preferenceObservations: Int = 0
        var aiPivotsIntoSegment: Int = 0
        var aiPivotsOutOfSegment: Int = 0
        var aiBankruptcies: Int = 0
    }

    fun run(config: BatchExperimentConfig): BatchExperimentResult {
        val summaries = mutableListOf<BatchScenarioSummary>()
        val epochAccumulators = mutableMapOf<EpochSegmentKey, EpochSegmentAccumulator>()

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

                    results.forEach { result ->
                        accumulateEpochSegments(result, epochAccumulators)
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

        val epochSegments = epochAccumulators.entries
            .sortedWith(
                compareBy<Map.Entry<EpochSegmentKey, EpochSegmentAccumulator>> { it.key.epochStartYear }
                    .thenBy { it.key.segment.ordinal }
            )
            .map { (key, value) ->
                BatchEpochSegmentSummary(
                    epochStartYear = key.epochStartYear,
                    epochEndYear = minOf(key.epochStartYear + 9, config.years),
                    segment = key.segment,
                    aiActiveCompanyQuarters = value.aiActiveCompanyQuarters,
                    aiRevenue = value.aiRevenue,
                    aiOperatingProfit = value.aiOperatingProfit,
                    averageAiOperatingProfitPerCompanyQuarter =
                        if (value.aiActiveCompanyQuarters == 0) 0.0
                        else value.aiOperatingProfit / value.aiActiveCompanyQuarters,
                    aiOperatingMargin = if (value.aiRevenue <= 0.0) 0.0
                        else value.aiOperatingProfit / value.aiRevenue,
                    profitableAiCompanyQuarterRate =
                        if (value.aiActiveCompanyQuarters == 0) 0.0
                        else value.profitableAiCompanyQuarters.toDouble() /
                            value.aiActiveCompanyQuarters,
                    averageMarketPreferenceWeight =
                        if (value.preferenceObservations == 0) 0.0
                        else value.preferenceWeightSum / value.preferenceObservations,
                    aiPivotsIntoSegment = value.aiPivotsIntoSegment,
                    aiPivotsOutOfSegment = value.aiPivotsOutOfSegment,
                    aiBankruptcies = value.aiBankruptcies
                )
            }

        return BatchExperimentResult(config, summaries, epochSegments)
    }

    /**
     * Aggregates AI-only operating results by decade and actual operating segment.
     * Each company-quarter contributes once; player results are excluded so the
     * player's selected strategy does not distort the industry diagnostics.
     */
    private fun accumulateEpochSegments(
        result: SimulationResult,
        accumulators: MutableMap<EpochSegmentKey, EpochSegmentAccumulator>
    ) {
        val previousCompanies = mutableMapOf<String, PreviousAiCompanyState>()

        for (quarter in result.history) {
            val epochStartYear = ((quarter.year - 1) / 10) * 10 + 1

            for (segmentResult in quarter.segments) {
                val accumulator = accumulators.getOrPut(
                    EpochSegmentKey(epochStartYear, segmentResult.segment)
                ) { EpochSegmentAccumulator() }
                accumulator.preferenceWeightSum += segmentResult.preferenceWeight
                accumulator.preferenceObservations++
            }

            for (company in quarter.companies) {
                if (company.isPlayer) continue

                val previous = previousCompanies[company.companyId]
                if (previous != null && previous.focus != company.focus) {
                    accumulators.getOrPut(
                        EpochSegmentKey(epochStartYear, previous.focus)
                    ) { EpochSegmentAccumulator() }.aiPivotsOutOfSegment++
                    accumulators.getOrPut(
                        EpochSegmentKey(epochStartYear, company.focus)
                    ) { EpochSegmentAccumulator() }.aiPivotsIntoSegment++
                }

                if (previous?.isActive == true && !company.isActive) {
                    accumulators.getOrPut(
                        EpochSegmentKey(epochStartYear, previous.focus)
                    ) { EpochSegmentAccumulator() }.aiBankruptcies++
                }

                if (company.operatedThisQuarter) {
                    val accumulator = accumulators.getOrPut(
                        EpochSegmentKey(epochStartYear, company.operatingSegment)
                    ) { EpochSegmentAccumulator() }
                    accumulator.aiActiveCompanyQuarters++
                    accumulator.aiRevenue += company.revenue
                    accumulator.aiOperatingProfit += company.operatingProfit
                    if (company.operatingProfit > 0.0) {
                        accumulator.profitableAiCompanyQuarters++
                    }
                }

                previousCompanies[company.companyId] = PreviousAiCompanyState(
                    focus = company.focus,
                    isActive = company.isActive
                )
            }
        }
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
