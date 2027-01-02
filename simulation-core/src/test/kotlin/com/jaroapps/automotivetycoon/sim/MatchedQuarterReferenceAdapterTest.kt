package com.jaroapps.automotivetycoon.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MatchedQuarterReferenceAdapterTest {

    @Test
    fun `controlled mass market economy quarter uses pinned pure stages`() {
        val segment = MarketSegment.ECONOMY
        val capacity = 8_775
        val openingCash = listOf(250_000_000.0, 180_000_000.0)
        val companies = listOf(
            MatchedQuarterCompanyInput(
                id = "player",
                price = 17_600.0,
                quality = 0.62,
                productionCostRatio = 0.89,
                capacityUnits = capacity,
                requestedProductionUnits = 1_800,
                brand = BrandEconomy.initial(0.52, 0.62, segment),
                openingCash = openingCash[0]
            ),
            MatchedQuarterCompanyInput(
                id = "competitor",
                price = 17_600.0,
                quality = 0.62,
                productionCostRatio = 0.89,
                capacityUnits = capacity,
                requestedProductionUnits = 1_800,
                brand = BrandEconomy.initial(0.52, 0.62, segment),
                openingCash = openingCash[1]
            )
        )

        val results = MatchedQuarterReferenceAdapter.resolve(
            segment = segment,
            potentialBuyers = 3_000,
            averageBuyerBudget = 20_000.0,
            inputCostIndex = 1.0,
            demandMultiplier = 1.0,
            companies = companies
        )

        assertEquals(2, results.size)
        assertEquals(1.1591179069781818, results.first().offerScore, 1e-12)
        assertEquals(results.first().offerScore, results.last().offerScore, 1e-12)
        val affordability = MarketEconomy.affordabilityMultiplier(segment, 17_600.0, 20_000.0)
        assertEquals(0.6984652160025387, affordability, 1e-12)
        assertEquals(2_095, results.sumOf { it.allocatedDemandUnits } + 1)
        results.forEachIndexed { index, result ->
            assertEquals(1_047, result.allocatedDemandUnits)
            assertEquals(1_800, result.requestedProductionUnits)
            assertEquals(1_800, result.producedUnits)
            assertEquals(1_047, result.unitsSold)
            assertEquals(753, result.closingInventoryUnits)
            assertEquals(15_664.0, result.effectiveUnitProductionCost, 1e-9)
            assertEquals(28_195_200.0, result.productionCashCost, 1e-6)
            assertEquals(6_523_087.5, result.fixedOperatingCosts, 1e-6)
            assertEquals(18_427_200.0, result.revenue, 1e-6)
            assertEquals(94_359.936, result.storageCosts, 1e-6)
            assertEquals(47_179.968, result.obsolescenceCosts, 1e-6)
            assertEquals(-16_432_627.404, result.operatingProfit, 1e-6)
            assertEquals(result.operatingProfit, result.cashChange, 0.0)
            assertEquals(openingCash[index] + result.cashChange, result.closingCash, 1e-6)
            assertTrue(result.closingCash > 0.0)
        }
        println(
            "REFERENCE_MATCHED_Q1|source=MarketEconomy+BrandEconomy+DirectorEconomy" +
                "|buyers=3000|budget=20000|affordability=" + affordability +
                "|demand=2095|allocation=1047,1047|unallocated=1" +
                "|prototypeOperatingResult=" + results.first().operatingProfit
        )
        results.forEach { result ->
            println(
                "REFERENCE_MATCHED_Q1_COMPANY|id=" + result.id +
                    "|offerScore=" + result.offerScore +
                    "|allocatedDemand=" + result.allocatedDemandUnits +
                    "|produced=" + result.producedUnits +
                    "|sold=" + result.unitsSold +
                    "|inventory=" + result.closingInventoryUnits +
                    "|revenue=" + result.revenue +
                    "|productionCashCost=" + result.productionCashCost +
                    "|fixedCosts=" + result.fixedOperatingCosts +
                    "|storage=" + result.storageCosts +
                    "|obsolescence=" + result.obsolescenceCosts +
                    "|operatingProfit=" + result.operatingProfit +
                    "|cashChange=" + result.cashChange
            )
        }
    }
}
