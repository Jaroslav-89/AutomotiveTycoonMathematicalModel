package com.jaroapps.automotivetycoon.sim

import kotlin.math.abs

/** A brand is a market asset, separate from the legal company that owns it. */
internal data class BrandState(
    val awareness: Double,
    val reputation: Double,
    val satisfaction: Double,
    val loyaltyBySegment: Map<MarketSegment, Double>
) {
    fun loyalty(segment: MarketSegment): Double = loyaltyBySegment[segment] ?: 0.0

    /** Compatibility aggregate for older reports; decisions use separate signals. */
    val overallStrength: Double
        get() = (
            awareness * 0.35 + reputation * 0.30 + satisfaction * 0.25 +
                (loyaltyBySegment.values.average().takeIf { it.isFinite() } ?: 0.0) * 0.10
            ).coerceIn(0.0, 1.0)
}

/** Pure brand formulas. The simulation engine owns time and company state. */
internal object BrandEconomy {
    fun initial(awareness: Double, productQuality: Double, focus: MarketSegment): BrandState {
        val safeAwareness = awareness.coerceIn(0.05, 0.95)
        val safeQuality = productQuality.coerceIn(0.0, 1.0)
        val reputation = (0.48 + safeQuality * 0.22).coerceIn(0.05, 0.95)
        val satisfaction = (0.50 + safeQuality * 0.20).coerceIn(0.05, 0.95)
        val loyalty = MarketSegment.values().associateWith { segment ->
            if (segment == focus) (0.15 + safeAwareness * 0.10).coerceIn(0.02, 0.95)
            else (0.03 + safeAwareness * 0.04).coerceIn(0.02, 0.95)
        }
        return BrandState(safeAwareness, reputation, satisfaction, loyalty)
    }

    /**
     * Uses only model signals currently represented in the prototype. Independent
     * reliability, warranty, dealer-service and review systems are not invented here.
     */
    fun advance(
        brand: BrandState,
        focus: MarketSegment,
        productQuality: Double,
        modelAppeal: Double,
        price: Double,
        referencePrice: Double,
        unitsSold: Int,
        actualDemand: Int,
        marketingSpend: Double,
        marketingEffectiveness: Double = 1.0
    ): BrandState {
        val quality = productQuality.coerceIn(0.0, 1.0)
        val freshness = modelAppeal.coerceIn(0.0, 1.0)
        val priceRatio = if (price.isFinite() && referencePrice.isFinite() && referencePrice > 0.0) {
            price / referencePrice
        } else 1.0
        val valueFit = (1.0 - abs(priceRatio - 1.0) * 0.35).coerceIn(0.55, 1.0)
        val fulfilment = if (actualDemand <= 0) 1.0
            else (unitsSold.toDouble() / actualDemand).coerceIn(0.0, 1.0)

        val satisfactionTarget = (
            quality * 0.42 + freshness * 0.18 + valueFit * 0.18 + fulfilment * 0.22
            ).coerceIn(0.05, 0.98)
        val satisfaction = approach(brand.satisfaction, satisfactionTarget, 0.04)
        val reputationTarget = (
            quality * 0.42 + satisfaction * 0.22 + freshness * 0.16 +
                valueFit * 0.12 + brand.awareness * 0.08
            ).coerceIn(0.05, 0.98)
        val reputation = approach(brand.reputation, reputationTarget, 0.025)

        val marketingIntensity = (
            marketingSpend * marketingEffectiveness.coerceIn(0.65, 1.35) / 1_500_000.0
        ).coerceIn(0.0, 2.0)
        val salesVisibility = (unitsSold / 7_000.0).coerceIn(0.0, 1.0)
        // Marketing has diminishing returns as awareness approaches saturation.
        // Market presence helps maintain recognition; without support, awareness decays.
        val awarenessChange = marketingIntensity * 0.0030 * (1.0 - brand.awareness) +
            salesVisibility * 0.0007 - 0.0010
        val awareness = (brand.awareness + awarenessChange).coerceIn(0.05, 0.98)

        val loyalty = MarketSegment.values().associateWith { segment ->
            val target = if (segment == focus) {
                (0.08 + satisfaction * 0.36 + reputation * 0.26 + awareness * 0.18)
                    .coerceIn(0.02, 0.95)
            } else {
                (0.015 + awareness * 0.10).coerceIn(0.02, 0.95)
            }
            approach(brand.loyalty(segment), target, if (segment == focus) 0.025 else 0.01)
                .coerceIn(0.02, 0.95)
        }
        return BrandState(awareness, reputation, satisfaction, loyalty)
    }

    /** Bounded contribution to offer attractiveness, varying by customer segment. */
    fun appealMultiplier(brand: BrandState, segment: MarketSegment): Double = (
        0.82 + brand.awareness * 0.08 + brand.reputation * 0.08 +
            brand.satisfaction * 0.08 + brand.loyalty(segment) * 0.13
        ).coerceIn(0.75, 1.20)

    private fun approach(current: Double, target: Double, rate: Double): Double =
        (current + (target - current) * rate).coerceIn(0.0, 1.0)
}
