package com.jaroapps.automotivetycoon

import com.jaroapps.automotivetycoon.sim.SimulationConfig
import com.jaroapps.automotivetycoon.sim.SimulationEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun androidAppUsesSharedSimulationCore() {
        val result = SimulationEngine().run(SimulationConfig(years = 1, randomSeed = 5L))
        assertEquals(4, result.history.size)
    }
}
