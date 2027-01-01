package com.jaroapps.automotivetycoon.sim

import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Normalized management skills. These influence decisions and execution quality;
 * they do not directly add or subtract cash or force a bankruptcy outcome.
 */
data class DirectorTraits(
    val marketInsight: Double,
    val operationalDiscipline: Double,
    val financialDiscipline: Double,
    val adaptability: Double,
    val productVision: Double,
    val riskTolerance: Double,
    val commercialSkill: Double
) {
    init {
        val values = listOf(
            marketInsight, operationalDiscipline, financialDiscipline,
            adaptability, productVision, riskTolerance, commercialSkill
        )
        require(values.all { it.isFinite() && it in 0.0..1.0 }) {
            "Director traits must be finite values between 0 and 1."
        }
    }
}

/** Preset executive personalities. Individual AI directors receive a small seeded variation. */
enum class DirectorArchetype(
    val title: String,
    val traits: DirectorTraits
) {
    BALANCED(
        "Сбалансированный руководитель",
        DirectorTraits(0.55, 0.55, 0.55, 0.55, 0.55, 0.45, 0.55)
    ),
    FINANCIAL_STEWARD(
        "Финансовый управляющий",
        DirectorTraits(0.62, 0.82, 0.94, 0.38, 0.42, 0.18, 0.48)
    ),
    MARKET_ADAPTER(
        "Рыночный стратег",
        DirectorTraits(0.92, 0.58, 0.60, 0.94, 0.55, 0.46, 0.76)
    ),
    PRODUCT_VISIONARY(
        "Инженерный визионер",
        DirectorTraits(0.68, 0.48, 0.50, 0.60, 0.96, 0.62, 0.68)
    ),
    AGGRESSIVE_EXPANSIONIST(
        "Агрессивный экспансионист",
        DirectorTraits(0.44, 0.43, 0.28, 0.64, 0.70, 0.94, 0.74)
    ),
    RECKLESS_PROMOTER(
        "Безрассудный промоутер",
        DirectorTraits(0.18, 0.16, 0.10, 0.20, 0.28, 0.98, 0.92)
    ),
    TURNAROUND_SPECIALIST(
        "Антикризисный управляющий",
        DirectorTraits(0.86, 0.88, 0.92, 0.96, 0.62, 0.22, 0.70)
    )
}

/** Pure decision formulas shared by player and AI companies. */
internal object DirectorEconomy {
    fun forecastErrorMultiplier(traits: DirectorTraits): Double =
        (1.18 - traits.marketInsight * 0.42).coerceIn(0.72, 1.18)

    fun targetInventoryRatio(traits: DirectorTraits): Double =
        (0.015 + traits.riskTolerance * 0.12 -
            traits.operationalDiscipline * 0.02 -
            traits.financialDiscipline * 0.02).coerceIn(0.005, 0.13)

    fun productionCostMultiplier(traits: DirectorTraits): Double =
        (1.12 - traits.operationalDiscipline * 0.24).coerceIn(0.88, 1.12)

    fun fixedCostMultiplier(traits: DirectorTraits): Double =
        (1.12 - traits.financialDiscipline * 0.24).coerceIn(0.88, 1.12)

    fun priceResponseMultiplier(traits: DirectorTraits): Double =
        (0.65 + traits.adaptability * 0.70).coerceIn(0.65, 1.35)

    fun refreshReserveMultiplier(traits: DirectorTraits): Double =
        (1.35 + traits.financialDiscipline * 0.45 -
            traits.riskTolerance * 0.45).coerceIn(0.85, 1.85)

    fun refreshCostMultiplier(traits: DirectorTraits): Double =
        (0.90 + traits.productVision * 0.20).coerceIn(0.90, 1.10)

    fun generationQualityGain(traits: DirectorTraits): Double =
        0.025 + traits.productVision * 0.04

    fun faceliftQualityGain(traits: DirectorTraits): Double =
        0.008 + traits.productVision * 0.02

    fun marketingEffectiveness(traits: DirectorTraits): Double =
        (0.65 + traits.commercialSkill * 0.70).coerceIn(0.65, 1.35)

    fun minimumLossQuartersBeforePivot(traits: DirectorTraits): Int =
        (4.0 - traits.adaptability * 2.2 - traits.marketInsight * 0.6)
            .roundToInt().coerceIn(1, 4)

    fun pivotOpportunityThreshold(traits: DirectorTraits): Double =
        (1.55 - traits.adaptability * 0.40 -
            traits.marketInsight * 0.10).coerceIn(1.05, 1.60)

    fun pivotProbability(traits: DirectorTraits): Double =
        (0.10 + traits.adaptability * 0.75 +
            traits.marketInsight * 0.05).coerceIn(0.10, 0.90)

    fun randomizedTraits(archetype: DirectorArchetype, random: Random): DirectorTraits {
        fun vary(value: Double): Double =
            (value + random.nextDouble(-0.07, 0.07)).coerceIn(0.0, 1.0)

        val base = archetype.traits
        return DirectorTraits(
            marketInsight = vary(base.marketInsight),
            operationalDiscipline = vary(base.operationalDiscipline),
            financialDiscipline = vary(base.financialDiscipline),
            adaptability = vary(base.adaptability),
            productVision = vary(base.productVision),
            riskTolerance = vary(base.riskTolerance),
            commercialSkill = vary(base.commercialSkill)
        )
    }

    fun randomArchetype(random: Random): DirectorArchetype =
        DirectorArchetype.values()[random.nextInt(DirectorArchetype.values().size)]
}

/**
 * Slow external cycles. They change the environment gradually rather than
 * imposing scripted winners; firms still compete through price, quality and management.
 */
internal object MarketRegime {
    fun economicTarget(phase: Double): Double =
        (1.0 + 0.09 * sin(phase)).coerceIn(0.88, 1.12)

    fun inputCostTarget(phase: Double): Double =
        (1.0 + 0.075 * sin(phase + 2.0 * PI / 3.0)).coerceIn(0.88, 1.12)

    fun segmentPreferenceTarget(segment: MarketSegment, phase: Double): Double {
        val segmentPhase = phase + segment.ordinal * 2.0 * PI / MarketSegment.values().size
        return (segment.initialDemandWeight + 0.20 * sin(segmentPhase))
            .coerceAtLeast(0.018)
    }

    fun cycleIndex(phase: Double): Double = sin(phase)
}
