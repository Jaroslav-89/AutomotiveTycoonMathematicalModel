package com.jaroapps.automotivetycoon.runner

import com.jaroapps.automotivetycoon.sim.BatchExperimentConfig
import com.jaroapps.automotivetycoon.sim.BatchSimulationRunner
import com.jaroapps.automotivetycoon.sim.DirectorArchetype
import com.jaroapps.automotivetycoon.sim.MarketResearchLevel
import com.jaroapps.automotivetycoon.sim.SimulationConfig
import com.jaroapps.automotivetycoon.sim.SimulationEngine
import com.jaroapps.automotivetycoon.sim.StrategyProfile
import java.io.File
import java.util.Locale

fun main(args: Array<String>) {
    if (args.firstOrNull() == "batch") {
        runBatch(args.drop(1))
    } else {
        runSingle(args.toList())
    }
}

private fun runSingle(args: List<String>) {
    val years = args.getOrNull(0)?.toIntOrNull() ?: 50
    val companies = args.getOrNull(1)?.toIntOrNull() ?: 10
    val volatility = args.getOrNull(2)?.toDoubleOrNull() ?: 0.25
    val seed = args.getOrNull(3)?.toLongOrNull() ?: 42L
    val research = args.getOrNull(4)?.let { value ->
        MarketResearchLevel.values().firstOrNull { it.name.equals(value, ignoreCase = true) }
    } ?: MarketResearchLevel.ADVANCED

    val config = SimulationConfig(
        years = years,
        startingCompanies = companies,
        demandVolatility = volatility,
        randomSeed = seed,
        playerStrategy = StrategyProfile.MASS_MARKET,
        playerResearchLevel = research
    )
    val result = SimulationEngine().run(config)
    val player = result.playerFinal
    val finalSnapshot = result.history.last()

    println("Automotive Tycoon simulation")
    println("Years: ${config.years}; quarters: ${result.history.size}")
    println("Seed: ${config.randomSeed}; research: ${config.playerResearchLevel.title}")
    println("Active companies: ${finalSnapshot.activeCompanyCount}")
    println("Entrants: ${result.totalEntrants}; bankruptcies: ${result.totalBankruptcies}")
    println("Market events: ${result.totalMarketEvents}")
    println("Final purchasing power: ${formatNumber(finalSnapshot.purchasingPowerIndex)}")
    println("Player cash: ${formatMoney(player?.cash ?: 0.0)}")
    println("Active industry cash: ${formatMoney(finalSnapshot.industryCash)}")
    println("Player cumulative revenue: ${formatMoney(player?.cumulativeRevenue ?: 0.0)}")
    println(
        "Player brand: awareness=${formatNumber(player?.brandAwareness ?: 0.0)}, " +
            "reputation=${formatNumber(player?.brandReputation ?: 0.0)}, " +
            "satisfaction=${formatNumber(player?.brandSatisfaction ?: 0.0)}, " +
            "loyalty=${formatNumber(player?.brandLoyalty ?: 0.0)}"
    )

    val csv = File("simulation-report.csv")
    csv.writeText(buildString {
        appendLine("year,quarter,total_demand,purchasing_power,active_companies,entrants,bankruptcies,player_cash,industry_cash,industry_inventory,player_revenue,player_units_sold,brand_awareness,brand_reputation,brand_satisfaction,brand_loyalty,event")
        for (quarter in result.history) {
            val playerQuarter = quarter.companies.firstOrNull { it.isPlayer }
            appendLine(
                listOf(
                    quarter.year,
                    quarter.quarter,
                    quarter.totalDemand,
                    quarter.purchasingPowerIndex,
                    quarter.activeCompanyCount,
                    quarter.totalEntrants,
                    quarter.totalBankruptcies,
                    quarter.playerCash,
                    quarter.industryCash,
                    quarter.industryInventory,
                    playerQuarter?.revenue ?: 0.0,
                    playerQuarter?.unitsSold ?: 0,
                    playerQuarter?.brandAwareness ?: 0.0,
                    playerQuarter?.brandReputation ?: 0.0,
                    playerQuarter?.brandSatisfaction ?: 0.0,
                    playerQuarter?.brandLoyalty ?: 0.0,
                    quarter.marketEvent?.type?.name ?: ""
                ).joinToString(",")
            )
        }
    })
    println("CSV written to: ${csv.absolutePath}")

    println()
    println("Final companies:")
    result.finalCompanies.take(15).forEach { company ->
        val status = if (company.isActive) "active" else "bankrupt"
        val share = String.format(Locale.US, "%.2f", company.latestMarketShare * 100)
        println(
            "- ${company.name}: $status, cash=${formatMoney(company.cash)}, " +
                "revenue=${formatMoney(company.cumulativeRevenue)}, " +
                "inventory=${company.remainingInventory}, share=${share}%"
        )
    }
}

private fun runBatch(args: List<String>) {
    val years = args.getOrNull(0)?.toIntOrNull() ?: 40
    val companies = args.getOrNull(1)?.toIntOrNull() ?: 10
    val firstSeed = args.getOrNull(2)?.toLongOrNull() ?: 1L
    val seedCount = args.getOrNull(3)?.toIntOrNull() ?: 5
    val volatilityLevels = args.getOrNull(4)
        ?.split(',')
        ?.mapNotNull { it.toDoubleOrNull() }
        ?.takeIf { it.isNotEmpty() }
        ?: listOf(0.05, 0.25, 0.45)
    val blackSwanProbability = args.getOrNull(5)?.toDoubleOrNull() ?: 0.30
    val outputFileName = args.getOrNull(6) ?: "batch-summary.csv"
    val epochOutputFileName = args.getOrNull(9) ?: run {
        val extensionIndex = outputFileName.lastIndexOf('.')
        val stem = if (extensionIndex > 0) outputFileName.substring(0, extensionIndex)
        else outputFileName
        "$stem-epochs.csv"
    }
    val directors = args.getOrNull(7)?.split(',')?.mapNotNull { name ->
        DirectorArchetype.values().firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
    }?.takeIf { it.isNotEmpty() } ?: listOf(DirectorArchetype.BALANCED)
    val researchLevels = args.getOrNull(8)?.split(',')?.mapNotNull { name ->
        MarketResearchLevel.values().firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
    }?.takeIf { it.isNotEmpty() } ?: MarketResearchLevel.values().toList()

    val config = BatchExperimentConfig(
        years = years,
        startingCompanies = companies,
        firstSeed = firstSeed,
        seedsPerScenario = seedCount,
        volatilityLevels = volatilityLevels,
        researchLevels = researchLevels,
        strategies = StrategyProfile.values().toList(),
        blackSwanProbabilityPerYear = blackSwanProbability,
        directors = directors
    )

    println("Automotive Tycoon batch experiments")
    println("Years per run: ${config.years}")
    println("Strategies: ${config.strategies.size}; directors: ${config.directors.size}; research levels: ${config.researchLevels.size}")
    println("Volatility levels: ${config.volatilityLevels.joinToString()}")
    println("Seeds per combination: ${config.seedsPerScenario}")
    println("Total simulations: ${config.totalRuns}")
    println("Running deterministic scenario matrix...")

    val result = BatchSimulationRunner().run(config)
    val csv = File(outputFileName)
    csv.writeText(buildString {
        appendLine(
            "strategy,director,research_level,demand_volatility,runs,player_bankruptcies," +
                "player_bankruptcy_rate,median_player_cash,median_industry_cash," +
                "average_active_companies,average_entrants,average_bankruptcies," +
                "average_market_events,average_unsold_inventory,average_player_forecast_error_rate," +
                "average_potential_buyers,average_market_purchase_budget," +
                "average_player_model_age_quarters,average_player_model_refresh_count," +
                "average_player_specialization_experience_years,average_player_brand_awareness," +
                "average_player_brand_reputation,average_player_brand_satisfaction," +
                "average_player_brand_loyalty,average_player_peak_to_trough_cash_drawdown," +
                "average_player_worst_quarterly_operating_profit"
        )
        result.scenarios.forEach { row ->
            appendLine(
                listOf(
                    row.strategy.name,
                    row.directorArchetype.name,
                    row.researchLevel.name,
                    row.demandVolatility,
                    row.runs,
                    row.playerBankruptcies,
                    row.playerBankruptcyRate,
                    row.medianPlayerCash,
                    row.medianIndustryCash,
                    row.averageActiveCompanies,
                    row.averageEntrants,
                    row.averageBankruptcies,
                    row.averageMarketEvents,
                    row.averageUnsoldInventory,
                    row.averagePlayerForecastErrorRate,
                    row.averagePotentialBuyers,
                    row.averageMarketPurchaseBudget,
                    row.averagePlayerModelAgeQuarters,
                    row.averagePlayerModelRefreshCount,
                    row.averagePlayerSpecializationExperienceYears,
                    row.averagePlayerBrandAwareness,
                    row.averagePlayerBrandReputation,
                    row.averagePlayerBrandSatisfaction,
                    row.averagePlayerBrandLoyalty,
                    row.averagePlayerPeakToTroughCashDrawdown,
                    row.averagePlayerWorstQuarterlyOperatingProfit
                ).joinToString(",")
            )
        }
    })

    val epochCsv = File(epochOutputFileName)
    epochCsv.writeText(buildString {
        appendLine(
            "epoch_start_year,epoch_end_year,segment,ai_active_company_quarters,ai_revenue," +
                "ai_operating_profit,average_ai_operating_profit_per_company_quarter," +
                "ai_operating_margin,profitable_ai_company_quarter_rate," +
                "average_market_preference_weight,ai_pivots_into_segment," +
                "ai_pivots_out_of_segment,ai_bankruptcies"
        )
        result.epochSegments.forEach { row ->
            appendLine(
                listOf(
                    row.epochStartYear,
                    row.epochEndYear,
                    row.segment.name,
                    row.aiActiveCompanyQuarters,
                    row.aiRevenue,
                    row.aiOperatingProfit,
                    row.averageAiOperatingProfitPerCompanyQuarter,
                    row.aiOperatingMargin,
                    row.profitableAiCompanyQuarterRate,
                    row.averageMarketPreferenceWeight,
                    row.aiPivotsIntoSegment,
                    row.aiPivotsOutOfSegment,
                    row.aiBankruptcies
                ).joinToString(",")
            )
        }
    })

    val totalPlayerRuns = result.scenarios.sumOf { it.runs }
    val totalPlayerBankruptcies = result.scenarios.sumOf { it.playerBankruptcies }
    val allRuns = result.scenarios
    println("Completed: ${result.totalRuns} / ${config.totalRuns}")
    println(
        "Player bankruptcies: $totalPlayerBankruptcies / $totalPlayerRuns " +
            "(${formatNumber(totalPlayerBankruptcies.toDouble() / totalPlayerRuns)})"
    )
    println(
        "Average bankruptcies per run: " +
            formatNumber(allRuns.map { it.averageBankruptcies }.average())
    )
    println(
        "Average market events per run: " +
            formatNumber(allRuns.map { it.averageMarketEvents }.average())
    )
    println("CSV written to: ${csv.absolutePath}")
    println("Epoch diagnostics written to: ${epochCsv.absolutePath}")
    println()
    println("Scenario summary (median player cash / bankruptcy rate):")
    allRuns.forEach { row ->
        println(
            "${row.strategy.name.padEnd(14)} ${row.directorArchetype.name.padEnd(24)} ${row.researchLevel.name.padEnd(9)} " +
                "vol=${formatNumber(row.demandVolatility)} " +
                "cash=${formatMoney(row.medianPlayerCash)} " +
                "bankrupt=${formatNumber(row.playerBankruptcyRate * 100)}% " +
                "forecastMAPE=${formatNumber(row.averagePlayerForecastErrorRate * 100)}% " +
                "refreshes=${formatNumber(row.averagePlayerModelRefreshCount)} " +
                "segmentExperience=${formatNumber(row.averagePlayerSpecializationExperienceYears)}y " +
                "brandAwareness=${formatNumber(row.averagePlayerBrandAwareness)} " +
                "brandLoyalty=${formatNumber(row.averagePlayerBrandLoyalty)} " +
                "cashDrawdown=${formatNumber(row.averagePlayerPeakToTroughCashDrawdown * 100)}% " +
                "worstQuarter=${formatMoney(row.averagePlayerWorstQuarterlyOperatingProfit)}"
        )
    }
}

private fun formatMoney(value: Double): String =
    "$" + String.format(Locale.US, "%,.0f", value)

private fun formatNumber(value: Double): String =
    String.format(Locale.US, "%.2f", value)
