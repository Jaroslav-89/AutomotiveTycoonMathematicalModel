package com.jaroapps.automotivetycoon.sim

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ManagementEconomyTest {

    @Test
    fun `director archetypes create meaningful operating and financial tradeoffs`() {
        val cautious = DirectorArchetype.FINANCIAL_STEWARD.traits
        val reckless = DirectorArchetype.RECKLESS_PROMOTER.traits
        val adaptive = DirectorArchetype.MARKET_ADAPTER.traits

        assertTrue(
            DirectorEconomy.fixedCostMultiplier(cautious) <
                DirectorEconomy.fixedCostMultiplier(reckless)
        )
        assertTrue(
            DirectorEconomy.productionCostMultiplier(cautious) <
                DirectorEconomy.productionCostMultiplier(reckless)
        )
        assertTrue(
            DirectorEconomy.targetInventoryRatio(reckless) >
                DirectorEconomy.targetInventoryRatio(cautious)
        )
        assertTrue(
            DirectorEconomy.forecastErrorMultiplier(adaptive) <
                DirectorEconomy.forecastErrorMultiplier(reckless)
        )
        assertTrue(
            DirectorEconomy.pivotOpportunityThreshold(adaptive) <
                DirectorEconomy.pivotOpportunityThreshold(cautious)
        )
        assertTrue(
            DirectorEconomy.pivotProbability(adaptive) >
                DirectorEconomy.pivotProbability(cautious)
        )
    }

    @Test
    fun `product visionary invests more and can deliver larger quality improvements`() {
        val visionary = DirectorArchetype.PRODUCT_VISIONARY.traits
        val steward = DirectorArchetype.FINANCIAL_STEWARD.traits

        assertTrue(
            DirectorEconomy.refreshCostMultiplier(visionary) >
                DirectorEconomy.refreshCostMultiplier(steward)
        )
        assertTrue(
            DirectorEconomy.generationQualityGain(visionary) >
                DirectorEconomy.generationQualityGain(steward)
        )
    }

    @Test
    fun `randomized AI traits are deterministic and remain in bounds`() {
        val first = DirectorEconomy.randomizedTraits(
            DirectorArchetype.AGGRESSIVE_EXPANSIONIST,
            Random(812L)
        )
        val second = DirectorEconomy.randomizedTraits(
            DirectorArchetype.AGGRESSIVE_EXPANSIONIST,
            Random(812L)
        )

        assertEquals(first, second)
        assertTrue(
            listOf(
                first.marketInsight,
                first.operationalDiscipline,
                first.financialDiscipline,
                first.adaptability,
                first.productVision,
                first.riskTolerance,
                first.commercialSkill
            ).all { it in 0.0..1.0 }
        )
    }

    @Test
    fun `slow market cycles allow every segment to become the leading preference`() {
        val phases = (0 until 1_000).map { index ->
            index * 2.0 * Math.PI / 1_000.0
        }
        val leadingSegments = phases.map { phase ->
            MarketSegment.values().maxBy { segment ->
                MarketRegime.segmentPreferenceTarget(segment, phase)
            }
        }.toSet()

        assertEquals(MarketSegment.values().toSet(), leadingSegments)
    }

    @Test
    fun `economic and input cost regimes move in both directions`() {
        val phases = (0 until 200).map { index ->
            index * 2.0 * Math.PI / 200.0
        }
        val economic = phases.map(MarketRegime::economicTarget)
        val inputCosts = phases.map(MarketRegime::inputCostTarget)

        assertTrue(economic.max() > 1.05)
        assertTrue(economic.min() < 0.95)
        assertTrue(inputCosts.max() > 1.04)
        assertTrue(inputCosts.min() < 0.96)
    }

    @Test
    fun `director traits reject invalid values`() {
        val error = runCatching {
            DirectorTraits(
                marketInsight = 1.2,
                operationalDiscipline = 0.5,
                financialDiscipline = 0.5,
                adaptability = 0.5,
                productVision = 0.5,
                riskTolerance = 0.5,
                commercialSkill = 0.5
            )
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
    }
}
