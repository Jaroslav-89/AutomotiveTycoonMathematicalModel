package com.jaroapps.automotivetycoon.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BatchSimulationRunnerTest {

    @Test
    fun `batch runner covers every requested strategy research volatility and seed`() {
        val config = BatchExperimentConfig(
            years = 3,
            startingCompanies = 5,
            firstSeed = 40L,
            seedsPerScenario = 2,
            volatilityLevels = listOf(0.05, 0.40),
            researchLevels = listOf(MarketResearchLevel.NONE, MarketResearchLevel.PREMIUM),
            strategies = listOf(StrategyProfile.MASS_MARKET, StrategyProfile.PREMIUM),
            directors = listOf(
                DirectorArchetype.BALANCED,
                DirectorArchetype.RECKLESS_PROMOTER
            )
        )

        val result = BatchSimulationRunner().run(config)

        assertEquals(16, result.scenarios.size)
        assertEquals(32, result.totalRuns)
        assertEquals(
            setOf(DirectorArchetype.BALANCED, DirectorArchetype.RECKLESS_PROMOTER),
            result.scenarios.map { it.directorArchetype }.toSet()
        )
        assertTrue(result.scenarios.all { it.runs == 2 })
        assertTrue(result.scenarios.all { it.playerBankruptcyRate in 0.0..1.0 })
        assertTrue(result.scenarios.all {
            it.medianPlayerCash.isFinite() &&
                it.medianIndustryCash.isFinite() &&
                it.averageActiveCompanies.isFinite() &&
                it.averagePlayerForecastErrorRate.isFinite() &&
                it.averagePlayerBrandAwareness in 0.0..1.0 &&
                it.averagePlayerBrandReputation in 0.0..1.0 &&
                it.averagePlayerBrandSatisfaction in 0.0..1.0 &&
                it.averagePlayerBrandLoyalty in 0.0..1.0 &&
                it.averagePlayerPeakToTroughCashDrawdown >= 0.0 &&
                it.averagePlayerWorstQuarterlyOperatingProfit.isFinite()
        })
    }

    @Test
    fun `sustained oversupply and weak demand can bankrupt companies`() {
        val result = SimulationEngine().run(
            SimulationConfig(
                years = 100,
                startingCompanies = 15,
                maxCompanies = 15,
                baseQuarterlyDemand = 10_000,
                demandVolatility = 0.45,
                annualEntryProbability = 0.0,
                blackSwanProbabilityPerYear = 0.35,
                playerResearchLevel = MarketResearchLevel.NONE,
                randomSeed = 8172L
            )
        )

        assertTrue(
            result.totalBankruptcies > 0,
            "The stressed market should be capable of producing insolvencies."
        )
    }
}
