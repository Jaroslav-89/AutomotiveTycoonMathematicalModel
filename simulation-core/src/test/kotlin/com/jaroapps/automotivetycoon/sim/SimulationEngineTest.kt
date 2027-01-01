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
        assertTrue(result.history.all {
            it.purchasingPowerIndex.isFinite() &&
                it.playerCash.isFinite() &&
                it.industryCash.isFinite()
        })
        assertTrue(result.finalCompanies.all {
            it.cash.isFinite() && it.cumulativeRevenue.isFinite()
        })
        assertTrue(result.history.all { snapshot ->
            snapshot.companies.all { company ->
                company.cash.isFinite() &&
                    company.revenue.isFinite() &&
                    company.operatingProfit.isFinite() &&
                    company.marketShare in 0.0..1.0 &&
                    company.unitsProduced >= 0 &&
                    company.unitsSold >= 0 &&
                    company.inventory >= 0
            }
        })
    }

    @Test
    fun `quarterly purchasing power and segment preferences change over time`() {
        val result = SimulationEngine().run(
            SimulationConfig(
                years = 20,
                demandVolatility = 0.45,
                randomSeed = 981L,
                blackSwanProbabilityPerYear = 0.0
            )
        )

        assertTrue(result.history.map { it.purchasingPowerIndex }.distinct().size > 1)
        assertTrue(result.history.map { it.marketSizeIndex }.distinct().size > 1)
        assertTrue(result.history.map { it.totalPotentialBuyers }.distinct().size > 1)
        val economyWeights = result.history.map { quarter ->
            quarter.segments.first { it.segment == MarketSegment.ECONOMY }.preferenceWeight
        }
        assertTrue(economyWeights.distinct().size > 1)
    }

    @Test
    fun `black swan events are reproducible and affect the market`() {
        val config = SimulationConfig(
            years = 8,
            startingCompanies = 6,
            blackSwanProbabilityPerYear = 1.0,
            randomSeed = 2027L
        )
        val first = SimulationEngine().run(config)
        val second = SimulationEngine().run(config)

        assertEquals(first, second)
        assertTrue(first.totalMarketEvents > 0)
        assertTrue(first.history.any { it.marketEvent != null })
    }

    @Test
    fun `zero black swan probability disables random market events`() {
        val result = SimulationEngine().run(
            SimulationConfig(
                years = 20,
                blackSwanProbabilityPerYear = 0.0,
                randomSeed = 91L
            )
        )

        assertEquals(0, result.totalMarketEvents)
        assertTrue(result.history.all { it.marketEvent == null })
    }

    @Test
    fun `paid research has a visible recurring cost`() {
        val base = SimulationConfig(years = 2, randomSeed = 12L)
        val noResearch = SimulationEngine().run(
            base.copy(playerResearchLevel = MarketResearchLevel.NONE)
        )
        val premiumResearch = SimulationEngine().run(
            base.copy(playerResearchLevel = MarketResearchLevel.PREMIUM)
        )

        val noResearchExpense = noResearch.history.first().companies
            .first { it.isPlayer }.researchExpense
        val premiumExpense = premiumResearch.history.first().companies
            .first { it.isPlayer }.researchExpense

        assertEquals(0.0, noResearchExpense)
        assertEquals(MarketResearchLevel.PREMIUM.quarterlyCost, premiumExpense)
        assertTrue(premiumExpense > noResearchExpense)
    }

    @Test
    fun `paid research improves forecast accuracy against realized demand`() {
        val base = SimulationConfig(
            years = 1,
            startingCompanies = 10,
            demandVolatility = 0.35,
            annualEntryProbability = 0.0,
            blackSwanProbabilityPerYear = 0.0,
            randomSeed = 551L
        )
        val noResearch = SimulationEngine().run(
            base.copy(playerResearchLevel = MarketResearchLevel.NONE)
        )
        val premiumResearch = SimulationEngine().run(
            base.copy(playerResearchLevel = MarketResearchLevel.PREMIUM)
        )

        fun playerForecastMae(result: SimulationResult): Double {
            return result.history.mapNotNull { snapshot ->
                snapshot.companies.firstOrNull { it.isPlayer }?.let { company ->
                    kotlin.math.abs(company.forecastDemand - company.actualDemand).toDouble()
                }
            }.average()
        }

        assertTrue(
            playerForecastMae(premiumResearch) < playerForecastMae(noResearch),
            "Premium research should reduce forecast error for the same market seed."
        )
    }

    @Test
    fun `even a financially disciplined director can fail in a structurally tiny market`() {
        val result = SimulationEngine().run(
            SimulationConfig(
                years = 5,
                startingCompanies = 10,
                maxCompanies = 10,
                baseQuarterlyDemand = 1_500,
                demandVolatility = 0.0,
                annualEntryProbability = 0.0,
                blackSwanProbabilityPerYear = 0.0,
                playerResearchLevel = MarketResearchLevel.NONE,
                playerDirector = DirectorArchetype.FINANCIAL_STEWARD,
                startingPlayerCash = 40_000_000.0,
                randomSeed = 17L
            )
        )

        assertTrue(
            result.playerBankrupt,
            "A company with low reserves should not survive indefinitely when demand cannot cover fixed costs."
        )
    }


    @Test
    fun `market reports potential buyers affordable demand and segment budgets separately`() {
        val result = SimulationEngine().run(
            SimulationConfig(
                years = 8,
                demandVolatility = 0.30,
                blackSwanProbabilityPerYear = 0.0,
                randomSeed = 3401L
            )
        )

        assertTrue(result.history.all { it.totalPotentialBuyers >= it.totalDemand })
        assertTrue(result.history.all { it.totalPurchaseBudget > 0.0 })
        assertTrue(result.history.all { snapshot ->
            snapshot.segments.all { segment ->
                segment.potentialBuyers >= segment.demand &&
                    segment.averageBuyerBudget > 0.0 &&
                    segment.totalPurchaseBudget > 0.0 &&
                    segment.affordabilityIndex in 0.08..1.0
            }
        })
        assertTrue(
            result.history.last().segments.map { it.averageBuyerBudget }.distinct().size > 1,
            "The five segments should have distinct customer budget levels."
        )
    }

    @Test
    fun `long-lived manufacturers refresh models and build segment experience`() {
        val result = SimulationEngine().run(
            SimulationConfig(
                years = 12,
                startingCompanies = 2,
                baseQuarterlyDemand = 300_000,
                demandVolatility = 0.10,
                annualEntryProbability = 0.0,
                blackSwanProbabilityPerYear = 0.0,
                playerStrategy = StrategyProfile.PREMIUM,
                playerResearchLevel = MarketResearchLevel.NONE,
                startingPlayerCash = 500_000_000.0,
                randomSeed = 2407L
            )
        )

        val playerQuarters = result.history.flatMap { it.companies }
            .filter { it.isPlayer && it.isActive }
        assertTrue(playerQuarters.any { it.modelRefreshExpense > 0.0 })
        assertTrue((result.playerFinal?.modelRefreshCount ?: 0) > 0)
        assertTrue((result.playerFinal?.specializationExperienceYears ?: 0.0) > 1.0)
        assertTrue(playerQuarters.all { it.modelAttractiveness in 0.48..1.0 })
    }

    @Test
    fun `brand metrics evolve and are reported separately for every company`() {
        val result = SimulationEngine().run(
            SimulationConfig(
                years = 10,
                startingCompanies = 8,
                demandVolatility = 0.10,
                annualEntryProbability = 0.0,
                blackSwanProbabilityPerYear = 0.0,
                randomSeed = 6027L
            )
        )
        val playerQuarters = result.history.mapNotNull { snapshot ->
            snapshot.companies.firstOrNull { it.isPlayer }
        }
        assertTrue(playerQuarters.isNotEmpty())
        assertTrue(playerQuarters.all { quarter ->
            listOf(quarter.brandAwareness, quarter.brandReputation, quarter.brandSatisfaction,
                quarter.brandLoyalty, quarter.brandStrength).all { it.isFinite() && it in 0.0..1.0 } &&
                quarter.brandLoyaltyBySegment.keys == MarketSegment.values().toSet() &&
                quarter.brandLoyaltyBySegment.values.all { it in 0.0..1.0 }
        })
        assertTrue(playerQuarters.last().brandAwareness > playerQuarters.first().brandAwareness)
        assertTrue(playerQuarters.last().brandLoyalty > playerQuarters.first().brandLoyalty)
        val finalPlayer = result.playerFinal
        assertNotNull(finalPlayer)
        assertEquals(playerQuarters.last().brandAwareness, finalPlayer.brandAwareness)
        assertEquals(playerQuarters.last().brandReputation, finalPlayer.brandReputation)
        assertEquals(playerQuarters.last().brandSatisfaction, finalPlayer.brandSatisfaction)
        assertEquals(playerQuarters.last().brandLoyalty, finalPlayer.brandLoyalty)
    }

    @Test
    fun `director archetypes produce deterministic but different management outcomes`() {
        val base = SimulationConfig(
            years = 18,
            startingCompanies = 8,
            demandVolatility = 0.18,
            annualEntryProbability = 0.0,
            blackSwanProbabilityPerYear = 0.0,
            randomSeed = 77123L
        )
        val turnaround = SimulationEngine().run(
            base.copy(playerDirector = DirectorArchetype.TURNAROUND_SPECIALIST)
        )
        val reckless = SimulationEngine().run(
            base.copy(playerDirector = DirectorArchetype.RECKLESS_PROMOTER)
        )
        val turnaroundRepeat = SimulationEngine().run(
            base.copy(playerDirector = DirectorArchetype.TURNAROUND_SPECIALIST)
        )

        assertEquals(turnaround, turnaroundRepeat)
        assertTrue(turnaround.playerFinal?.directorArchetype == DirectorArchetype.TURNAROUND_SPECIALIST)
        assertTrue(reckless.playerFinal?.directorArchetype == DirectorArchetype.RECKLESS_PROMOTER)
        assertTrue(turnaround.playerFinal?.cash != reckless.playerFinal?.cash)
        assertTrue(turnaround.history.all { it.economicCycleIndex in 0.58..1.45 })
        assertTrue(turnaround.history.all { it.inputCostIndex in 0.82..1.22 })
    }

    @Test
    fun `long horizon market regimes change segment popularity and input costs`() {
        val result = SimulationEngine().run(
            SimulationConfig(
                years = 70,
                startingCompanies = 8,
                demandVolatility = 0.08,
                annualEntryProbability = 0.0,
                blackSwanProbabilityPerYear = 0.0,
                randomSeed = 90817L
            )
        )
        val snapshots = result.history
        val leadingSegments = snapshots.map { quarter ->
            quarter.segments.maxBy { it.preferenceWeight }.segment
        }.toSet()

        assertTrue(snapshots.map { it.economicCycleIndex }.max() -
            snapshots.map { it.economicCycleIndex }.min() > 0.08)
        assertTrue(snapshots.map { it.inputCostIndex }.max() -
            snapshots.map { it.inputCostIndex }.min() > 0.025)
        assertTrue(snapshots.map { it.segmentTrendCycleIndex }.min() < -0.8)
        assertTrue(snapshots.map { it.segmentTrendCycleIndex }.max() > 0.8)
        assertEquals(
            MarketSegment.values().toSet(),
            leadingSegments,
            "Every segment should lead demand during a sufficiently long multi-decade simulation."
        )
    }

    @Test
    fun `turnaround director can survive a long volatile market while facing severe quarters`() {
        val result = SimulationEngine().run(
            SimulationConfig(
                years = 100,
                startingCompanies = 10,
                demandVolatility = 0.45,
                annualEntryProbability = 0.30,
                blackSwanProbabilityPerYear = 0.30,
                randomSeed = 2001L,
                playerStrategy = StrategyProfile.PREMIUM,
                playerResearchLevel = MarketResearchLevel.ADVANCED,
                playerDirector = DirectorArchetype.TURNAROUND_SPECIALIST
            )
        )

        assertTrue(result.playerFinal?.isActive == true)
        val playerQuarters = result.history.mapNotNull { snapshot ->
            snapshot.companies.firstOrNull { it.isPlayer }
        }
        assertTrue(playerQuarters.any { it.operatingProfit < 0.0 })

        var peakCash = 0.0
        var maxDrawdown = 0.0
        playerQuarters.forEach { quarter ->
            peakCash = maxOf(peakCash, quarter.cash)
            if (peakCash > 0.0) {
                maxDrawdown = maxOf(maxDrawdown, (peakCash - quarter.cash) / peakCash)
            }
        }
        assertTrue(maxDrawdown > 0.02, "Survival should not imply immunity from cash drawdowns.")
    }

    @Test
    fun `player director replacements take effect at the selected quarter and remain in history`() {
        val config = SimulationConfig(
            years = 4,
            startingCompanies = 6,
            demandVolatility = 0.10,
            annualEntryProbability = 0.0,
            blackSwanProbabilityPerYear = 0.0,
            randomSeed = 8812L,
            playerDirector = DirectorArchetype.BALANCED,
            startingPlayerCash = 1_000_000_000.0,
            playerDirectorAppointments = listOf(
                DirectorAppointment(2, 2, DirectorArchetype.TURNAROUND_SPECIALIST),
                DirectorAppointment(3, 1, DirectorArchetype.MARKET_ADAPTER)
            )
        )

        val result = SimulationEngine().run(config)
        val repeated = SimulationEngine().run(config)

        fun playerQuarter(year: Int, quarter: Int) =
            result.history.first { it.year == year && it.quarter == quarter }
                .companies.first { it.isPlayer }

        assertEquals(DirectorArchetype.BALANCED, playerQuarter(1, 4).directorArchetype)
        assertEquals(DirectorArchetype.BALANCED, playerQuarter(2, 1).directorArchetype)
        assertEquals(DirectorArchetype.TURNAROUND_SPECIALIST, playerQuarter(2, 2).directorArchetype)
        assertEquals(DirectorArchetype.TURNAROUND_SPECIALIST, playerQuarter(2, 4).directorArchetype)
        assertEquals(DirectorArchetype.MARKET_ADAPTER, playerQuarter(3, 1).directorArchetype)
        assertEquals(DirectorArchetype.MARKET_ADAPTER, result.playerFinal?.directorArchetype)

        assertEquals(
            listOf(
                DirectorChangeSnapshot(
                    DirectorArchetype.BALANCED,
                    DirectorArchetype.TURNAROUND_SPECIALIST
                ),
                DirectorChangeSnapshot(
                    DirectorArchetype.TURNAROUND_SPECIALIST,
                    DirectorArchetype.MARKET_ADAPTER
                )
            ),
            result.history.mapNotNull { it.playerDirectorChange }
        )
        assertEquals(result, repeated)
    }

    @Test
    fun `director appointments outside the horizon or in duplicate periods are rejected`() {
        val outsideHorizon = runCatching {
            SimulationConfig(
                years = 2,
                playerDirectorAppointments = listOf(
                    DirectorAppointment(3, 1, DirectorArchetype.MARKET_ADAPTER)
                )
            )
        }.exceptionOrNull()

        val duplicatePeriod = runCatching {
            SimulationConfig(
                years = 2,
                playerDirectorAppointments = listOf(
                    DirectorAppointment(1, 2, DirectorArchetype.MARKET_ADAPTER),
                    DirectorAppointment(1, 2, DirectorArchetype.TURNAROUND_SPECIALIST)
                )
            )
        }.exceptionOrNull()

        val unorderedPeriods = runCatching {
            SimulationConfig(
                years = 2,
                playerDirectorAppointments = listOf(
                    DirectorAppointment(2, 1, DirectorArchetype.MARKET_ADAPTER),
                    DirectorAppointment(1, 4, DirectorArchetype.TURNAROUND_SPECIALIST)
                )
            )
        }.exceptionOrNull()

        assertTrue(outsideHorizon is IllegalArgumentException)
        assertTrue(duplicatePeriod is IllegalArgumentException)
        assertTrue(unorderedPeriods is IllegalArgumentException)
    }

    @Test
    fun `invalid configuration is rejected`() {
        val error = runCatching { SimulationConfig(years = 0) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun `approved quarterly plan controls player price production spending and is reported`() {
        val annualPlan = AnnualManagementPlan(
            year = 1,
            strategicFocus = MarketSegment.ECONOMY,
            marketResearchLevel = MarketResearchLevel.BASIC,
            annualSpendingLimits = ManagementSpending(
                marketing = 2_500_000.0,
                marketResearch = 1_000_000.0
            ),
            minimumCashReserve = 50_000_000.0
        )
        val quarterlyPlan = QuarterlyOperatingPlan(
            period = PlanningPeriod(1, 1),
            priceMultiplier = 1.10,
            plannedProductionUnits = 2_300,
            targetInventoryUnits = 700,
            plannedSpending = ManagementSpending(
                marketing = 1_250_000.0,
                marketResearch = MarketResearchLevel.BASIC.quarterlyCost
            )
        )
        val approvedPlan = ApprovedManagementPlan(
            annualPlan = annualPlan,
            quarterlyPlan = quarterlyPlan,
            approval = ManagementPlanApproval(ManagementPlanSource.PLAYER_MANUAL)
        )

        val result = SimulationEngine().run(
            SimulationConfig(
                years = 1,
                startingCompanies = 6,
                annualEntryProbability = 0.0,
                blackSwanProbabilityPerYear = 0.0,
                playerStrategy = StrategyProfile.MASS_MARKET,
                playerResearchLevel = MarketResearchLevel.NONE,
                startingPlayerCash = 500_000_000.0,
                randomSeed = 45L,
                playerApprovedManagementPlans = listOf(approvedPlan)
            )
        )
        val player = result.history.first().companies.first { it.isPlayer }

        assertEquals(2_300, player.unitsProduced)
        assertEquals(MarketSegment.ECONOMY.referencePrice * 1.10, player.price, 0.000001)
        assertEquals(MarketResearchLevel.BASIC.quarterlyCost, player.researchExpense)
        assertEquals(1.10, player.managementPlan?.plannedPriceMultiplier)
        assertEquals(2_300, player.managementPlan?.plannedProductionUnits)
        assertEquals(700, player.managementPlan?.targetInventoryUnits)
        assertEquals(1_250_000.0, player.managementPlan?.plannedSpending?.marketing)
        assertEquals(ManagementPlanSource.PLAYER_MANUAL, player.managementPlan?.approval?.source)
    }

    @Test
    fun `annual plan budget includes actual spending from earlier unplanned quarters`() {
        val annualPlan = AnnualManagementPlan(
            year = 1,
            strategicFocus = MarketSegment.ECONOMY,
            marketResearchLevel = MarketResearchLevel.BASIC,
            annualSpendingLimits = ManagementSpending(
                marketing = 1_500_000.0,
                marketResearch = 500_000.0
            ),
            minimumCashReserve = 25_000_000.0
        )
        fun approvedQuarter(quarter: Int, marketing: Double) = ApprovedManagementPlan(
            annualPlan = annualPlan,
            quarterlyPlan = QuarterlyOperatingPlan(
                period = PlanningPeriod(1, quarter),
                priceMultiplier = 0.90,
                plannedProductionUnits = 2_000,
                targetInventoryUnits = 500,
                plannedSpending = ManagementSpending(
                    marketing = marketing,
                    marketResearch = MarketResearchLevel.BASIC.quarterlyCost
                )
            ),
            approval = ManagementPlanApproval(ManagementPlanSource.PLAYER_MANUAL)
        )
        val config = SimulationConfig(
            years = 1,
            startingCompanies = 6,
            annualEntryProbability = 0.0,
            blackSwanProbabilityPerYear = 0.0,
            playerResearchLevel = MarketResearchLevel.NONE,
            startingPlayerCash = 500_000_000.0,
            randomSeed = 46L,
            playerApprovedManagementPlans = listOf(
                approvedQuarter(1, 1_000_000.0),
                approvedQuarter(2, 750_000.0)
            )
        )

        val error = runCatching { SimulationEngine().run(config) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains(PlanIssueCode.ANNUAL_BUDGET_EXCEEDED.name))
    }

    @Test
    fun `unsupported R and D and capital spending are rejected instead of silently charged`() {
        val annualPlan = AnnualManagementPlan(
            year = 1,
            strategicFocus = MarketSegment.ECONOMY,
            marketResearchLevel = MarketResearchLevel.NONE,
            annualSpendingLimits = ManagementSpending(
                researchAndDevelopment = 1_000_000.0,
                capitalInvestment = 1_000_000.0
            ),
            minimumCashReserve = 0.0
        )
        val approvedPlan = ApprovedManagementPlan(
            annualPlan = annualPlan,
            quarterlyPlan = QuarterlyOperatingPlan(
                period = PlanningPeriod(1, 1),
                priceMultiplier = 0.90,
                plannedProductionUnits = 2_000,
                targetInventoryUnits = 500,
                plannedSpending = ManagementSpending(
                    researchAndDevelopment = 100_000.0,
                    capitalInvestment = 100_000.0
                )
            ),
            approval = ManagementPlanApproval(ManagementPlanSource.PLAYER_MANUAL)
        )
        val error = runCatching {
            SimulationEngine().run(
                SimulationConfig(
                    years = 1,
                    playerResearchLevel = MarketResearchLevel.NONE,
                    playerApprovedManagementPlans = listOf(approvedPlan)
                )
            )
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains(PlanIssueCode.UNSUPPORTED_SPENDING_CATEGORY.name))
    }

    @Test
    fun `management plan schedule rejects duplicate periods and inconsistent annual plans`() {
        val annualPlan = AnnualManagementPlan(
            year = 1,
            strategicFocus = MarketSegment.ECONOMY,
            marketResearchLevel = MarketResearchLevel.NONE,
            annualSpendingLimits = ManagementSpending(),
            minimumCashReserve = 0.0
        )
        fun approvedQuarter(quarter: Int, plan: AnnualManagementPlan = annualPlan) =
            ApprovedManagementPlan(
                annualPlan = plan,
                quarterlyPlan = QuarterlyOperatingPlan(
                    period = PlanningPeriod(1, quarter),
                    priceMultiplier = 0.90,
                    plannedProductionUnits = 1_000,
                    targetInventoryUnits = 0,
                    plannedSpending = ManagementSpending()
                ),
                approval = ManagementPlanApproval(ManagementPlanSource.PLAYER_MANUAL)
            )
        val duplicate = runCatching {
            SimulationConfig(playerApprovedManagementPlans = listOf(
                approvedQuarter(1), approvedQuarter(1)
            ))
        }.exceptionOrNull()
        val inconsistentAnnualPlan = runCatching {
            SimulationConfig(playerApprovedManagementPlans = listOf(
                approvedQuarter(1),
                approvedQuarter(2, annualPlan.copy(minimumCashReserve = 1_000.0))
            ))
        }.exceptionOrNull()

        assertTrue(duplicate is IllegalArgumentException)
        assertTrue(inconsistentAnnualPlan is IllegalArgumentException)
    }

}
