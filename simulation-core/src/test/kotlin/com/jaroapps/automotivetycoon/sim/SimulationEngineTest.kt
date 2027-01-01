package com.jaroapps.automotivetycoon.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SimulationEngineTest {

    @Test
    fun `same seed produces identical results`() {
        val config = SimulationConfig(
            years = 12,
            startingCompanies = 7,
            randomSeed = 123456L
        )

        val first = SimulationEngine().run(config)
        val second = SimulationEngine().run(config)

        assertEquals(first, second)
    }

    @Test
    fun `each year contains exactly four quarterly snapshots`() {
        val years = 9
        val result = SimulationEngine().run(SimulationConfig(years = years))

        assertEquals(years * 4, result.history.size)
        assertEquals((1..4).toList(), result.history.take(4).map { it.quarter })
        assertEquals(2, result.history[4].year)
    }

    @Test
    fun `result contains player company and finite financial values`() {
        val result = SimulationEngine().run(
            SimulationConfig(years = 15, startingCompanies = 8, randomSeed = 77L)
        )

        assertNotNull(result.playerFinal)
        assertTrue(result.history.all { it.totalDemand >= 0 })
        assertTrue(result.finalCompanies.all { it.cash.isFinite() && it.cumulativeRevenue.isFinite() })
        assertTrue(result.history.all { snapshot ->
            snapshot.companies.all { company ->
                company.cash.isFinite() &&
                    company.revenue.isFinite() &&
                    company.operatingProfit.isFinite() &&
                    company.marketShare in 0.0..1.0 &&
                    company.unitsProduced >= 0 &&
                    company.unitsSold >= 0
            }
        })
    }

    @Test
    fun `invalid configuration is rejected`() {
        val error = runCatching { SimulationConfig(years = 0) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }
}
