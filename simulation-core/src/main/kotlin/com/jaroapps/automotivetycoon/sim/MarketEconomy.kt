package com.jaroapps.automotivetycoon.sim

import kotlin.math.exp

/**
 * Deterministic market formulas. The simulation engine owns state and randomness.
 */
internal object MarketEconomy {

    /**
     * Reduces the number of buyers willing to proceed when the segment's
     * capacity-weighted offer price rises above the average buyer budget.
     * Premium demand is less elastic, but never perfectly inelastic. With no
     * available offers the potential market remains visible to future entrants.
     */
    fun affordabilityMultiplier(
        segment: MarketSegment,
        averageOfferPrice: Double,
        averageBuyerBudget: Double
    ): Double {
        if (!averageOfferPrice.isFinite() || averageOfferPrice <= 0.0 ||
            !averageBuyerBudget.isFinite() || averageBuyerBudget <= 0.0
        ) return 1.0

        // Buyer budgets are heterogeneous: the average is the centre of a
        // distribution, not a hard threshold shared by every household.
        // A logistic curve estimates the fraction of potential buyers whose
        // available budget covers the current segment's typical offer price.
        val priceToBudgetRatio = averageOfferPrice / averageBuyerBudget
        val exponent = (4.0 * segment.priceElasticity * (priceToBudgetRatio - 1.0))
            .coerceIn(-30.0, 30.0)
        return (1.0 / (1.0 + exp(exponent))).coerceIn(0.08, 1.0)
    }



    /**
     * Reference offer score used by the quarter engine.
     *
     * Extracted from SimulationEngine.calculateSegmentShares so a controlled
     * test adapter can exercise the exact production formula with explicit
     * offer inputs without constructing the engine's private mutable world.
     */
    fun offerAttractiveness(
        segment: MarketSegment,
        price: Double,
        baseQuality: Double,
        brand: BrandState,
        modelAgeQuarters: Int,
        specializationExperienceYears: Double
    ): Double {
        val maturity = specializationMaturity(specializationExperienceYears)
        val priceFit = (segment.referencePrice / price).coerceIn(0.42, 1.75)
        val qualityFit = 0.68 + effectiveQuality(baseQuality, specializationExperienceYears) * 0.58
        val brandFit = BrandEconomy.appealMultiplier(brand, segment)
        val ageFit = modelAgeAppealMultiplier(segment, modelAgeQuarters)
        val specialistFit = 1.0 + maturity * 0.12
        return (priceFit * qualityFit * brandFit * ageFit * specialistFit)
            .coerceAtLeast(0.015)
    }

    /**
     * Moves segment preference with household purchasing power. Value segments
     * gain relative weight in downturns; discretionary premium/sport segments
     * gain weight when household budgets expand.
     */
    fun incomePreferenceMultiplier(
        segment: MarketSegment,
        purchasingPower: Double
    ): Double {
        if (!purchasingPower.isFinite()) return 1.0
        val exponent = (
            segment.buyerIncomeSensitivity * (purchasingPower - 1.0)
        ).coerceIn(-1.0, 1.0)
        return exp(exponent).coerceIn(0.35, 2.0)
    }

    /** Design freshness decays with model age; periodic refreshes reset that age. */
    fun modelAgeAppealMultiplier(segment: MarketSegment, modelAgeQuarters: Int): Double {
        return (1.0 - modelAgeQuarters.coerceAtLeast(0) *
            segment.designObsolescenceRate).coerceAtLeast(0.48)
    }

    /**
     * Learning-by-doing grows with experience in a segment and has diminishing
     * returns. It is intentionally bounded so a specialist is strong, not invincible.
     */
    fun specializationMaturity(experienceYears: Double): Double {
        if (!experienceYears.isFinite() || experienceYears <= 0.0) return 0.0
        return (1.0 - exp(-experienceYears / 10.0)).coerceIn(0.0, 0.92)
    }

    fun effectiveQuality(baseQuality: Double, experienceYears: Double): Double =
        (baseQuality + 0.09 * specializationMaturity(experienceYears)).coerceIn(0.0, 0.99)

    fun effectiveProductionCostRatio(baseCostRatio: Double, experienceYears: Double): Double =
        baseCostRatio * (1.0 - 0.10 * specializationMaturity(experienceYears))
}
