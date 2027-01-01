package com.jaroapps.automotivetycoon.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MarketEconomyTest {

    @Test
    fun `higher prices reduce buyers and premium is less elastic`() {
        val budget = 50_000.0
        val averagePrice = MarketEconomy.affordabilityMultiplier(
            MarketSegment.ECONOMY, 50_000.0, budget
        )
        val discountedPrice = MarketEconomy.affordabilityMultiplier(
            MarketSegment.ECONOMY, 45_000.0, budget
        )
        val expensiveEconomy = MarketEconomy.affordabilityMultiplier(
            MarketSegment.ECONOMY, 75_000.0, budget
        )
        val expensivePremium = MarketEconomy.affordabilityMultiplier(
            MarketSegment.PREMIUM, 75_000.0, budget
        )

        assertEquals(0.5, averagePrice)
        assertTrue(discountedPrice > averagePrice)
        assertTrue(expensiveEconomy < averagePrice)
        assertTrue(expensivePremium > expensiveEconomy)
        assertTrue(expensivePremium < 1.0)
    }


    @Test
    fun `income shifts preference from value segments to discretionary segments`() {
        val lowIncomeEconomy = MarketEconomy.incomePreferenceMultiplier(
            MarketSegment.ECONOMY, 0.80
        )
        val highIncomeEconomy = MarketEconomy.incomePreferenceMultiplier(
            MarketSegment.ECONOMY, 1.20
        )
        val lowIncomePremium = MarketEconomy.incomePreferenceMultiplier(
            MarketSegment.PREMIUM, 0.80
        )
        val highIncomePremium = MarketEconomy.incomePreferenceMultiplier(
            MarketSegment.PREMIUM, 1.20
        )

        assertEquals(1.0, MarketEconomy.incomePreferenceMultiplier(MarketSegment.SUV, 1.0))
        assertTrue(lowIncomeEconomy > highIncomeEconomy)
        assertTrue(lowIncomePremium < highIncomePremium)
        assertTrue(lowIncomeEconomy > lowIncomePremium)
        assertTrue(highIncomePremium > highIncomeEconomy)
    }

    @Test
    fun `empty offer list does not erase potential demand`() {
        assertEquals(
            1.0,
            MarketEconomy.affordabilityMultiplier(MarketSegment.SUV, 0.0, 40_000.0)
        )
    }

    @Test
    fun `design ages while specialist experience provides bounded learning`() {
        val fresh = MarketEconomy.modelAgeAppealMultiplier(MarketSegment.PREMIUM, 0)
        val old = MarketEconomy.modelAgeAppealMultiplier(MarketSegment.PREMIUM, 40)
        val floor = MarketEconomy.modelAgeAppealMultiplier(MarketSegment.PREMIUM, 200)
        val earlyExperience = MarketEconomy.specializationMaturity(5.0)
        val veteranExperience = MarketEconomy.specializationMaturity(25.0)

        assertEquals(1.0, fresh)
        assertTrue(old < fresh)
        assertEquals(0.48, floor)
        assertTrue(MarketSegment.PREMIUM.buyerBudgetMultiplier >
            MarketSegment.ECONOMY.buyerBudgetMultiplier)
        assertTrue(MarketSegment.PREMIUM.productDevelopmentCostMultiplier >
            MarketSegment.ECONOMY.productDevelopmentCostMultiplier)
        assertTrue(veteranExperience > earlyExperience)
        assertTrue(veteranExperience <= 0.92)
        assertTrue(
            MarketEconomy.effectiveProductionCostRatio(0.90, 25.0) < 0.90
        )
    }
}
