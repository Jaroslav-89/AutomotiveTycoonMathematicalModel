package com.jaroapps.automotivetycoon.sim

enum class MarketSegment(
    val title: String,
    val initialDemandWeight: Double,
    val referencePrice: Double,
    /** Average buyer budget relative to the segment reference price. */
    val buyerBudgetMultiplier: Double,
    /** Relative fixed operating overhead from product/service complexity. */
    val fixedOverheadMultiplier: Double,
    /** Relative engineering and model-development cost. */
    val productDevelopmentCostMultiplier: Double,
    /** Income sensitivity of segment interest, negative for value segments. */
    val buyerIncomeSensitivity: Double,
    val priceElasticity: Double,
    val designObsolescenceRate: Double
) {
    ECONOMY("Budget", 0.30, 20_000.0, 1.00, 0.90, 0.85, -1.00, 1.75, 0.006),
    FAMILY("Family", 0.25, 31_000.0, 1.06, 1.00, 1.00, -0.45, 1.45, 0.007),
    SUV("SUV", 0.20, 38_000.0, 1.10, 1.10, 1.15, 0.05, 1.20, 0.009),
    SPORT("Sport", 0.10, 56_000.0, 1.22, 1.30, 1.65, 0.65, 1.00, 0.014),
    PREMIUM("Premium", 0.15, 72_000.0, 1.30, 1.55, 2.05, 1.00, 0.70, 0.015)
}

enum class StrategyProfile(
    val title: String,
    val focus: MarketSegment,
    val priceMultiplier: Double,
    val quality: Double,
    val capacityMultiplier: Double,
    val productionCostRatio: Double
) {
    MASS_MARKET("Mass market", MarketSegment.ECONOMY, 0.88, 0.62, 1.35, 0.89),
    FAMILY("Family", MarketSegment.FAMILY, 0.98, 0.76, 1.00, 0.92),
    SUV("SUV specialist", MarketSegment.SUV, 1.02, 0.72, 0.95, 0.94),
    SPORT("Sports", MarketSegment.SPORT, 1.22, 0.88, 0.55, 0.98),
    PREMIUM("Premium", MarketSegment.PREMIUM, 1.28, 0.92, 0.58, 1.00),
    NICHE("Niche specialist", MarketSegment.SPORT, 1.38, 0.95, 0.30, 0.91)
}

/**
 * Market research changes the uncertainty of a forecast, not the actual market.
 * More expensive research narrows the forecast error band, but cannot predict a
 * newly occurring market shock with certainty.
 */
enum class MarketResearchLevel(
    val title: String,
    val forecastAccuracy: Double,
    val quarterlyCost: Double
) {
    NONE("No research", 0.20, 0.0),
    BASIC("Basic", 0.45, 250_000.0),
    ADVANCED("Advanced", 0.72, 750_000.0),
    PREMIUM("Premium", 0.90, 1_800_000.0)
}

enum class MarketEventType(
    val title: String,
    val description: String,
    val isPositive: Boolean
) {
    RECESSION(
        "Economic recession",
        "Households reduce purchases, especially in expensive segments.",
        false
    ),
    FUEL_PRICE_SHOCK(
        "Fuel price shock",
        "Buyers shift toward economical cars and away from large, powerful vehicles.",
        false
    ),
    SUPPLY_CHAIN_CRISIS(
        "Supply-chain crisis",
        "Component shortages reduce production capacity across the industry.",
        false
    ),
    EXPORT_BOOM(
        "New export opportunities",
        "New markets temporarily increase the total addressable customer base.",
        true
    ),
    CONSUMER_BOOM(
        "Consumer confidence boom",
        "Household confidence and purchasing power rise.",
        true
    ),
    SPORTS_TREND(
        "Sports-car fashion trend",
        "A cultural trend temporarily increases demand for sports cars.",
        true
    )
}

/**
 * A player director appointment becomes effective at the start of the selected quarter.
 * Years and quarters are one-based to match the in-game calendar.
 */
data class DirectorAppointment(
    val year: Int,
    val quarter: Int,
    val archetype: DirectorArchetype
) {
    init {
        require(year >= 1) { "Director appointment year must be positive." }
        require(quarter in 1..4) { "Director appointment quarter must be between 1 and 4." }
    }
}

/** Audit record for a player director replacement applied at a quarter boundary. */
data class DirectorChangeSnapshot(
    val previousArchetype: DirectorArchetype,
    val newArchetype: DirectorArchetype
)

data class SimulationConfig(
    val years: Int = 30,
    val startingCompanies: Int = 10,
    val demandVolatility: Double = 0.25,
    val annualEntryProbability: Double = 0.30,
    val randomSeed: Long = 42L,
    val playerStrategy: StrategyProfile = StrategyProfile.MASS_MARKET,
    val playerResearchLevel: MarketResearchLevel = MarketResearchLevel.ADVANCED,
    val playerDirector: DirectorArchetype = DirectorArchetype.BALANCED,
    val baseQuarterlyDemand: Int = 100_000,
    val maxCompanies: Int = 50,
    val blackSwanProbabilityPerYear: Double = 0.30,
    val startingPlayerCash: Double = 250_000_000.0,
    /** Chronological director replacements for the player company. */
    val playerDirectorAppointments: List<DirectorAppointment> = emptyList(),
    /** Optional, explicitly approved quarter plans for the player company. */
    val playerApprovedManagementPlans: List<ApprovedManagementPlan> = emptyList()
) {
    init {
        require(years in 1..200) { "years must be between 1 and 200" }
        require(startingCompanies in 2..20) { "startingCompanies must be between 2 and 20" }
        require(demandVolatility in 0.0..0.5) { "demandVolatility must be between 0.0 and 0.5" }
        require(annualEntryProbability in 0.0..1.0) { "annualEntryProbability must be between 0.0 and 1.0" }
        require(baseQuarterlyDemand > 0) { "baseQuarterlyDemand must be positive" }
        require(maxCompanies >= startingCompanies) { "maxCompanies must be >= startingCompanies" }
        require(blackSwanProbabilityPerYear in 0.0..1.0) {
            "blackSwanProbabilityPerYear must be between 0.0 and 1.0"
        }
        require(startingPlayerCash > 0.0 && startingPlayerCash.isFinite()) {
            "startingPlayerCash must be positive and finite"
        }
        require(playerDirectorAppointments.all { it.year in 1..years }) {
            "Director appointment years must be within the simulation horizon."
        }
        val appointmentPeriods = playerDirectorAppointments.map {
            (it.year - 1) * 4 + it.quarter
        }
        require(appointmentPeriods == appointmentPeriods.sorted()) {
            "Director appointments must be ordered chronologically."
        }
        require(appointmentPeriods.distinct().size == appointmentPeriods.size) {
            "Only one director appointment can be scheduled per quarter."
        }

        val managementPeriodKeys = playerApprovedManagementPlans.map {
            (it.quarterlyPlan.period.year - 1) * 4 + it.quarterlyPlan.period.quarter
        }
        require(playerApprovedManagementPlans.all {
            it.quarterlyPlan.period.year in 1..years &&
                it.annualPlan.year == it.quarterlyPlan.period.year
        }) {
            "Management plans must use matching annual/quarterly years inside the simulation horizon."
        }
        require(managementPeriodKeys == managementPeriodKeys.sorted()) {
            "Player management plans must be ordered chronologically."
        }
        require(managementPeriodKeys.distinct().size == managementPeriodKeys.size) {
            "Only one approved player management plan can be scheduled per quarter."
        }
        require(playerApprovedManagementPlans.groupBy { it.annualPlan.year }.values.all { annualPlans ->
            annualPlans.map { it.annualPlan }.distinct().size == 1
        }) {
            "All quarterly plans in one year must use the same approved annual plan."
        }
    }
}

data class SegmentQuarterResult(
    val segment: MarketSegment,
    val demand: Int,
    val unitsSold: Int,
    val unmetDemand: Int,
    val preferenceWeight: Double,
    val potentialBuyers: Int = demand,
    val averageBuyerBudget: Double = 0.0,
    val totalPurchaseBudget: Double = 0.0,
    val affordabilityIndex: Double = 1.0
)

data class CompanyQuarterResult(
    val companyId: String,
    val companyName: String,
    val isPlayer: Boolean,
    val focus: MarketSegment,
    val cash: Double,
    val revenue: Double,
    val operatingProfit: Double,
    val unitsProduced: Int,
    val unitsSold: Int,
    val inventory: Int,
    val forecastDemand: Int,
    val actualDemand: Int,
    val researchExpense: Double,
    val marketShare: Double,
    val brandStrength: Double,
    val isActive: Boolean,
    /** True when this company actually traded and generated this quarter's P&L. */
    val operatedThisQuarter: Boolean = false,
    /** Segment that generated this quarter's P&L; focus may already reflect a Q4 pivot. */
    val operatingSegment: MarketSegment = focus,
    val modelAgeQuarters: Int = 0,
    val modelRefreshExpense: Double = 0.0,
    val modelRefreshCount: Int = 0,
    val specializationExperienceYears: Double = 0.0,
    val modelAttractiveness: Double = 1.0,
    val brandAwareness: Double = brandStrength,
    val brandReputation: Double = brandStrength,
    val brandSatisfaction: Double = brandStrength,
    val brandLoyalty: Double = brandStrength,
    val brandLoyaltyBySegment: Map<MarketSegment, Double> = emptyMap(),
    val directorArchetype: DirectorArchetype = DirectorArchetype.BALANCED,
    val directorTraits: DirectorTraits = directorArchetype.traits,
    /** Actual transaction price used for this quarter. */
    val price: Double = 0.0,
    /** Approved player orders, when the quarter used an explicit management plan. */
    val managementPlan: ManagementPlanQuarterSnapshot? = null
)

data class MarketEventSnapshot(
    val type: MarketEventType,
    val severity: Double,
    val remainingQuarters: Int,
    val demandMultiplier: Double,
    val supplyMultiplier: Double
)

data class QuarterSnapshot(
    val year: Int,
    val quarter: Int,
    val totalDemand: Int,
    val segments: List<SegmentQuarterResult>,
    val companies: List<CompanyQuarterResult>,
    val activeCompanyCount: Int,
    val totalEntrants: Int,
    val totalBankruptcies: Int,
    val purchasingPowerIndex: Double,
    val playerCash: Double,
    val industryCash: Double,
    val industryInventory: Long,
    val marketEvent: MarketEventSnapshot?,
    val marketSizeIndex: Double = 1.0,
    val totalPotentialBuyers: Int = totalDemand,
    val totalPurchaseBudget: Double = 0.0,
    val economicCycleIndex: Double = 1.0,
    val inputCostIndex: Double = 1.0,
    val segmentTrendCycleIndex: Double = 0.0,
    /** Player director replacement applied at the start of this quarter, if any. */
    val playerDirectorChange: DirectorChangeSnapshot? = null
)

data class CompanyFinalState(
    val companyId: String,
    val name: String,
    val isPlayer: Boolean,
    val focus: MarketSegment,
    val cash: Double,
    val cumulativeRevenue: Double,
    val cumulativeUnitsSold: Long,
    val remainingInventory: Int,
    val latestMarketShare: Double,
    val brandStrength: Double,
    val isActive: Boolean,
    val modelAgeQuarters: Int = 0,
    val modelRefreshCount: Int = 0,
    val specializationExperienceYears: Double = 0.0,
    val brandAwareness: Double = brandStrength,
    val brandReputation: Double = brandStrength,
    val brandSatisfaction: Double = brandStrength,
    val brandLoyalty: Double = brandStrength,
    val brandLoyaltyBySegment: Map<MarketSegment, Double> = emptyMap(),
    val directorArchetype: DirectorArchetype = DirectorArchetype.BALANCED,
    val directorTraits: DirectorTraits = directorArchetype.traits
)

data class SimulationResult(
    val config: SimulationConfig,
    val history: List<QuarterSnapshot>,
    val finalCompanies: List<CompanyFinalState>,
    val totalEntrants: Int,
    val totalBankruptcies: Int,
    val totalMarketEvents: Int
) {
    val playerFinal: CompanyFinalState?
        get() = finalCompanies.firstOrNull { it.isPlayer }

    val playerBankrupt: Boolean
        get() = playerFinal?.isActive == false
}
