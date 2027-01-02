package com.jaroapps.automotivetycoon.sim

import kotlin.math.min

/**
 * Explicit input for the common quarter subset. The test adapter intentionally
 * bypasses forecast/AI, macro evolution, random events and entry policy.
 */
internal data class MatchedQuarterCompanyInput(
    val id: String,
    val price: Double,
    val quality: Double,
    val productionCostRatio: Double,
    val capacityUnits: Int,
    val requestedProductionUnits: Int,
    val brand: BrandState,
    val openingCash: Double,
    val openingInventoryUnits: Int = 0,
    val modelAgeQuarters: Int = 0,
    val specializationExperienceYears: Double = 0.0,
    val directorTraits: DirectorTraits = MatchedQuarterReferenceAdapter.NEUTRAL_REFERENCE_TRAITS,
    val marketingExpense: Double = 0.0,
    val researchExpense: Double = 0.0
) {
    init {
        require(id.isNotBlank())
        require(price > 0.0 && price.isFinite())
        require(quality in 0.0..1.0)
        require(productionCostRatio > 0.0 && productionCostRatio.isFinite())
        require(capacityUnits >= 0 && requestedProductionUnits >= 0)
        require(openingCash >= 0.0 && openingCash.isFinite())
        require(openingInventoryUnits >= 0 && modelAgeQuarters >= 0)
        require(marketingExpense >= 0.0 && researchExpense >= 0.0)
    }
}

/** Per-company values produced by the prototype's common post-plan stages. */
internal data class MatchedQuarterCompanyResult(
    val id: String,
    val offerScore: Double,
    val allocatedDemandUnits: Int,
    val requestedProductionUnits: Int,
    val producedUnits: Int,
    val unitsSold: Int,
    val closingInventoryUnits: Int,
    val revenue: Double,
    val productionCashCost: Double,
    val effectiveUnitProductionCost: Double,
    val fixedOperatingCosts: Double,
    val marketingExpense: Double,
    val researchExpense: Double,
    val storageCosts: Double,
    val obsolescenceCosts: Double,
    val operatingProfit: Double,
    val cashChange: Double,
    val closingCash: Double,
    val nextBrand: BrandState
)

/**
 * Test-only adapter over pinned prototype pure formula stages.
 *
 * It is deliberately not SimulationEngine.run() or a second public production
 * API. It feeds an explicit one-quarter snapshot through the same MarketEconomy,
 * BrandEconomy and DirectorEconomy functions used by SimulationEngine, while
 * keeping planning inputs and exogenous factors fixed for matched testing.
 */
internal object MatchedQuarterReferenceAdapter {

    fun resolve(
        segment: MarketSegment,
        potentialBuyers: Int,
        averageBuyerBudget: Double,
        inputCostIndex: Double,
        demandMultiplier: Double,
        companies: List<MatchedQuarterCompanyInput>
    ): List<MatchedQuarterCompanyResult> {
        require(potentialBuyers >= 0)
        require(averageBuyerBudget > 0.0 && averageBuyerBudget.isFinite())
        require(inputCostIndex > 0.0 && inputCostIndex.isFinite())
        require(demandMultiplier >= 0.0 && demandMultiplier.isFinite())
        require(companies.isNotEmpty())
        require(companies.map { it.id }.distinct().size == companies.size)
        require(companies.all { it.openingInventoryUnits == 0 }) {
            "The first controlled fixture starts with zero inventory."
        }

        // Match SimulationEngine's capacity-weighted market price calculation.
        val totalCapacity = companies.sumOf { it.capacityUnits.toDouble() }
        val averageOfferPrice = if (totalCapacity <= 0.0) {
            companies.map { it.price }.average()
        } else {
            companies.sumOf { it.price * it.capacityUnits } / totalCapacity
        }
        val affordability = MarketEconomy.affordabilityMultiplier(
            segment = segment,
            averageOfferPrice = averageOfferPrice,
            averageBuyerBudget = averageBuyerBudget
        )
        val realizedDemand = (potentialBuyers * affordability * demandMultiplier)
            .toInt().coerceAtLeast(0)

        // The prototype independently truncates each company's share. It may
        // intentionally leave fewer than companies.size buyers unallocated.
        val offerScores = companies.associate { company ->
            company.id to MarketEconomy.offerAttractiveness(
                segment = segment,
                price = company.price,
                baseQuality = company.quality,
                brand = company.brand,
                modelAgeQuarters = company.modelAgeQuarters + 1,
                specializationExperienceYears = company.specializationExperienceYears
            )
        }
        val totalScore = offerScores.values.sum().coerceAtLeast(0.0001)
        return companies.map { company ->
            val allocatedDemand = (realizedDemand *
                offerScores.getValue(company.id) / totalScore).toInt().coerceAtLeast(0)
            val actualProduction = min(
                company.requestedProductionUnits,
                company.capacityUnits
            )
            val availableInventory = company.openingInventoryUnits + actualProduction
            val unitsSold = min(availableInventory, allocatedDemand)
            val closingInventory = availableInventory - unitsSold

            val effectiveCostRatio =
                MarketEconomy.effectiveProductionCostRatio(
                    company.productionCostRatio,
                    company.specializationExperienceYears
                ) * DirectorEconomy.productionCostMultiplier(company.directorTraits)
            val effectiveUnitCost = company.price * effectiveCostRatio * inputCostIndex
            val productionCashCost = actualProduction * effectiveUnitCost
            val revenue = unitsSold * company.price
            val fixedCosts = (5_800_000.0 + company.capacityUnits * 165.0) *
                segment.fixedOverheadMultiplier *
                DirectorEconomy.fixedCostMultiplier(company.directorTraits)
            val storageCosts = closingInventory * effectiveUnitCost * 0.008
            val obsolescenceCosts = closingInventory * effectiveUnitCost * 0.004
            val operatingProfit = revenue - productionCashCost - fixedCosts -
                company.marketingExpense - company.researchExpense -
                storageCosts - obsolescenceCosts
            val closingCash = (company.openingCash + operatingProfit).coerceAtLeast(0.0)
            val nextBrand = BrandEconomy.advance(
                brand = company.brand,
                focus = segment,
                productQuality = MarketEconomy.effectiveQuality(
                    company.quality,
                    company.specializationExperienceYears
                ),
                modelAppeal = MarketEconomy.modelAgeAppealMultiplier(
                    segment,
                    company.modelAgeQuarters + 1
                ),
                price = company.price,
                referencePrice = segment.referencePrice,
                unitsSold = unitsSold,
                actualDemand = allocatedDemand,
                marketingSpend = company.marketingExpense,
                marketingEffectiveness = DirectorEconomy.marketingEffectiveness(company.directorTraits)
            )

            MatchedQuarterCompanyResult(
                id = company.id,
                offerScore = offerScores.getValue(company.id),
                allocatedDemandUnits = allocatedDemand,
                requestedProductionUnits = company.requestedProductionUnits,
                producedUnits = actualProduction,
                unitsSold = unitsSold,
                closingInventoryUnits = closingInventory,
                revenue = revenue,
                productionCashCost = productionCashCost,
                effectiveUnitProductionCost = effectiveUnitCost,
                fixedOperatingCosts = fixedCosts,
                marketingExpense = company.marketingExpense,
                researchExpense = company.researchExpense,
                storageCosts = storageCosts,
                obsolescenceCosts = obsolescenceCosts,
                operatingProfit = operatingProfit,
                cashChange = operatingProfit,
                closingCash = closingCash,
                nextBrand = nextBrand
            )
        }
    }

    val NEUTRAL_REFERENCE_TRAITS = DirectorTraits(
        marketInsight = 0.5,
        operationalDiscipline = 0.5,
        financialDiscipline = 0.5,
        adaptability = 0.5,
        productVision = 0.5,
        riskTolerance = 0.5,
        commercialSkill = 0.5
    )
}
