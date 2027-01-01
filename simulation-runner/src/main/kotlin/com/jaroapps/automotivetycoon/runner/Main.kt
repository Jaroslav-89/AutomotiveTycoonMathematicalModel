package com.jaroapps.automotivetycoon.runner

import com.jaroapps.automotivetycoon.sim.SimulationConfig
import com.jaroapps.automotivetycoon.sim.SimulationEngine
import com.jaroapps.automotivetycoon.sim.StrategyProfile
import java.io.File
import java.util.Locale

fun main(args: Array<String>) {
    val years = args.getOrNull(0)?.toIntOrNull() ?: 50
    val companies = args.getOrNull(1)?.toIntOrNull() ?: 8
    val volatility = args.getOrNull(2)?.toDoubleOrNull() ?: 0.15
    val seed = args.getOrNull(3)?.toLongOrNull() ?: 42L

    val config = SimulationConfig(
        years = years,
        startingCompanies = companies,
        demandVolatility = volatility,
        randomSeed = seed,
        playerStrategy = StrategyProfile.MASS_MARKET
    )
    val result = SimulationEngine().run(config)
    val player = result.playerFinal

    println("Automotive Tycoon simulation")
    println("Years: ${config.years}; quarters: ${result.history.size}")
    println("Seed: ${config.randomSeed}")
    println("Active companies: ${result.history.last().activeCompanyCount}")
    println("Entrants: ${result.totalEntrants}; bankruptcies: ${result.totalBankruptcies}")
    println("Player cash: ${formatMoney(player?.cash ?: 0.0)}")
    println("Player cumulative revenue: ${formatMoney(player?.cumulativeRevenue ?: 0.0)}")

    val csv = File("simulation-report.csv")
    csv.writeText(buildString {
        appendLine("year,quarter,total_demand,active_companies,entrants,bankruptcies,player_cash,player_revenue,player_units_sold")
        for (quarter in result.history) {
            val playerQuarter = quarter.companies.firstOrNull { it.isPlayer }
            appendLine(
                listOf(
                    quarter.year,
                    quarter.quarter,
                    quarter.totalDemand,
                    quarter.activeCompanyCount,
                    quarter.totalEntrants,
                    quarter.totalBankruptcies,
                    playerQuarter?.cash ?: 0.0,
                    playerQuarter?.revenue ?: 0.0,
                    playerQuarter?.unitsSold ?: 0
                ).joinToString(",")
            )
        }
    })
    println("CSV written to: ${csv.absolutePath}")

    println()
    println("Final companies:")
    result.finalCompanies.take(12).forEach { company ->
        val status = if (company.isActive) "active" else "exited"
        val share = String.format(Locale.US, "%.2f", company.latestMarketShare * 100)
        println(
            "- ${company.name}: $status, cash=${formatMoney(company.cash)}, " +
                "revenue=${formatMoney(company.cumulativeRevenue)}, share=${share}%"
        )
    }
}

private fun formatMoney(value: Double): String =
    "$" + String.format(Locale.US, "%,.0f", value)
