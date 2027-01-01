package com.jaroapps.automotivetycoon.sim

enum class MarketSegment(
    val title: String,
    val initialDemandWeight: Double,
    val referencePrice: Double
) {
    ECONOMY("Budget", 0.30, 20_000.0),
    FAMILY("Family", 0.25, 31_000.0),
    SUV("SUV", 0.20, 38_000.0),
    SPORT("Sport", 0.10, 56_000.0),
    PREMIUM("Premium", 0.15, 72_000.0)
}

enum class StrategyProfile(
    val title: String,
    val focus: MarketSegment,
    val priceMultiplier: Double,
    val quality: Double,
    val capacityMultiplier: Double,
    val productionCostRatio: Double
) {
    MASS_MARKET("Mass market", MarketSegment.ECONOMY, 0.88, 0.62, 1.35, 0.82),
    FAMILY("Family", MarketSegment.FAMILY, 0.98, 0.76, 1.00, 0.80),
    SUV("SUV specialist", MarketSegment.SUV, 1.02, 0.72, 0.95, 0.81),
    SPORT("Sports", MarketSegment.SPORT, 1.22, 0.88, 0.55, 0.74),
    PREMIUM("Premium", MarketSegment.PREMIUM, 1.28, 0.92, 0.58, 0.72),
    NICHE("Niche specialist", MarketSegment.SPORT, 1.38, 0.95, 0.30, 0.70)
}

data class SimulationConfig(
    val years: Int = 30,
    val startingCompanies: Int = 6,
    val demandVolatility: Double = 0.15,
    val annualEntryProbability: Double = 0.30,
    val randomSeed: Long = 42L,
    val playerStrategy: StrategyProfile = StrategyProfile.MASS_MARKET,
    val baseQuarterlyDemand: Int = 100_000,
    val maxCompanies: Int = 24
) {
    init {
        require(years in 1..200) { "years must be between 1 and 200" }
        require(startingCompanies in 2..20) { "startingCompanies must be between 2 and 20" }
        require(demandVolatility in 0.0..0.5) { "demandVolatility must be between 0.0 and 0.5" }
        require(annualEntryProbability in 0.0..1.0) { "annualEntryProbability must be between 0.0 and 1.0" }
        require(baseQuarterlyDemand > 0) { "baseQuarterlyDemand must be positive" }
        require(maxCompanies >= startingCompanies) { "maxCompanies must be >= startingCompanies" }
    }
}

data class SegmentQuarterResult(
    val segment: MarketSegment,
    val demand: Int,
    val unitsSold: Int,
    val unmetDemand: Int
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
    val marketShare: Double,
    val brandStrength: Double,
    val isActive: Boolean
)

data class QuarterSnapshot(
    val year: Int,
    val quarter: Int,
    val totalDemand: Int,
    val segments: List<SegmentQuarterResult>,
    val companies: List<CompanyQuarterResult>,
    val activeCompanyCount: Int,
    val totalEntrants: Int,
    val totalBankruptcies: Int
)

data class CompanyFinalState(
    val companyId: String,
    val name: String,
    val isPlayer: Boolean,
    val focus: MarketSegment,
    val cash: Double,
    val cumulativeRevenue: Double,
    val cumulativeUnitsSold: Long,
    val latestMarketShare: Double,
    val brandStrength: Double,
    val isActive: Boolean
)

data class SimulationResult(
    val config: SimulationConfig,
    val history: List<QuarterSnapshot>,
    val finalCompanies: List<CompanyFinalState>,
    val totalEntrants: Int,
    val totalBankruptcies: Int
) {
    val playerFinal: CompanyFinalState?
        get() = finalCompanies.firstOrNull { it.isPlayer }
}
