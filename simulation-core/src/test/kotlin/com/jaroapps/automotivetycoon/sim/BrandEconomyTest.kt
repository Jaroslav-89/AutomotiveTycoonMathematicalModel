package com.jaroapps.automotivetycoon.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BrandEconomyTest {
    @Test
    fun `brand starts with separate bounded signals and segment loyalty`() {
        val brand = BrandEconomy.initial(0.52, 0.76, MarketSegment.FAMILY)
        assertEquals(0.52, brand.awareness)
        assertTrue(brand.reputation in 0.0..1.0)
        assertTrue(brand.satisfaction in 0.0..1.0)
        assertEquals(MarketSegment.values().toSet(), brand.loyaltyBySegment.keys)
        assertTrue(brand.loyalty(MarketSegment.FAMILY) > brand.loyalty(MarketSegment.PREMIUM))
        assertTrue(brand.overallStrength in 0.0..1.0)
    }

    @Test
    fun `marketing investment increases awareness relative to no campaign`() {
        val brand = BrandEconomy.initial(0.50, 0.70, MarketSegment.SUV)
        val noCampaign = BrandEconomy.advance(
            brand, MarketSegment.SUV, 0.70, 1.0, 38_000.0, 38_000.0,
            unitsSold = 0, actualDemand = 0, marketingSpend = 0.0
        )
        val campaign = BrandEconomy.advance(
            brand, MarketSegment.SUV, 0.70, 1.0, 38_000.0, 38_000.0,
            unitsSold = 0, actualDemand = 0, marketingSpend = 2_500_000.0
        )
        assertTrue(campaign.awareness > noCampaign.awareness)
        assertTrue(noCampaign.awareness < brand.awareness)

        val saturated = brand.copy(awareness = 0.97)
        val saturatedAfterQuarter = BrandEconomy.advance(
            saturated, MarketSegment.SUV, 0.70, 1.0, 38_000.0, 38_000.0,
            unitsSold = 7_000, actualDemand = 7_000, marketingSpend = 1_500_000.0
        )
        assertTrue(saturatedAfterQuarter.awareness < saturated.awareness)
    }

    @Test
    fun `quality value fit and fulfilment improve customer satisfaction and reputation`() {
        val brand = BrandEconomy.initial(0.50, 0.50, MarketSegment.FAMILY)
        val good = BrandEconomy.advance(
            brand, MarketSegment.FAMILY, 0.95, 1.0, 31_000.0, 31_000.0,
            unitsSold = 1_000, actualDemand = 1_000, marketingSpend = 1_500_000.0
        )
        val poor = BrandEconomy.advance(
            brand, MarketSegment.FAMILY, 0.30, 0.55, 52_000.0, 31_000.0,
            unitsSold = 100, actualDemand = 1_000, marketingSpend = 1_500_000.0
        )
        assertTrue(good.satisfaction > poor.satisfaction)
        assertTrue(good.reputation > poor.reputation)
    }

    @Test
    fun `loyalty builds in the active segment and remains weaker elsewhere`() {
        var brand = BrandEconomy.initial(0.45, 0.80, MarketSegment.SPORT)
        val initialFocusLoyalty = brand.loyalty(MarketSegment.SPORT)
        repeat(80) {
            brand = BrandEconomy.advance(
                brand = brand, focus = MarketSegment.SPORT, productQuality = 0.90,
                modelAppeal = 0.95, price = 56_000.0, referencePrice = 56_000.0,
                unitsSold = 5_000, actualDemand = 5_000, marketingSpend = 1_600_000.0
            )
        }
        assertTrue(brand.loyalty(MarketSegment.SPORT) > initialFocusLoyalty)
        assertTrue(brand.loyalty(MarketSegment.SPORT) > brand.loyalty(MarketSegment.ECONOMY))
        assertTrue(brand.loyaltyBySegment.values.all { it in 0.0..1.0 })
    }

    @Test
    fun `brand appeal includes segment-specific customer loyalty`() {
        val loyal = BrandState(
            awareness = 0.60, reputation = 0.70, satisfaction = 0.75,
            loyaltyBySegment = MarketSegment.values().associateWith {
                if (it == MarketSegment.PREMIUM) 0.80 else 0.10
            }
        )
        val weak = loyal.copy(
            awareness = 0.20, reputation = 0.35, satisfaction = 0.40,
            loyaltyBySegment = MarketSegment.values().associateWith { 0.05 }
        )
        assertTrue(
            BrandEconomy.appealMultiplier(loyal, MarketSegment.PREMIUM) >
                BrandEconomy.appealMultiplier(weak, MarketSegment.PREMIUM)
        )
        assertTrue(
            BrandEconomy.appealMultiplier(loyal, MarketSegment.PREMIUM) >
                BrandEconomy.appealMultiplier(loyal, MarketSegment.ECONOMY)
        )
    }
}
