package com.jaroapps.automotivetycoon.sim

/** Selects how a player company's decisions are authored, not how they are executed. */
enum class ManagementMode {
    MANUAL,
    DIRECTOR_ASSISTED
}

/** Manual mode never creates player-director recommendations. */
val ManagementMode.allowsDirectorProposals: Boolean
    get() = this == ManagementMode.DIRECTOR_ASSISTED

data class PlanningPeriod(
    val year: Int,
    val quarter: Int
) {
    init {
        require(year >= 1) { "Planning year must be positive." }
        require(quarter in 1..4) { "Planning quarter must be between 1 and 4." }
    }
}

enum class ManagementPlanSource {
    PLAYER_MANUAL,
    PLAYER_DIRECTOR_PROPOSAL,
    AI_POLICY
}

data class ManagementSpending(
    val marketing: Double = 0.0,
    /** Recurring market-intelligence subscription selected by MarketResearchLevel. */
    val marketResearch: Double = 0.0,
    val researchAndDevelopment: Double = 0.0,
    val capitalInvestment: Double = 0.0
) {
    val total: Double
        get() = marketing + marketResearch + researchAndDevelopment + capitalInvestment
}

/** Annual strategic direction and spending ceilings. Limits are not spend targets. */
data class AnnualManagementPlan(
    val year: Int,
    val strategicFocus: MarketSegment,
    val marketResearchLevel: MarketResearchLevel,
    val annualSpendingLimits: ManagementSpending,
    val minimumCashReserve: Double
)

/** Concrete, executable operating decisions for one quarter. */
data class QuarterlyOperatingPlan(
    val period: PlanningPeriod,
    /** Price relative to the selected segment's reference price. */
    val priceMultiplier: Double,
    val plannedProductionUnits: Int,
    val targetInventoryUnits: Int,
    val plannedSpending: ManagementSpending
)

/** Immutable pre-execution snapshot used by the validator. */
data class ManagementPlanContext(
    val period: PlanningPeriod,
    val currentCash: Double,
    val availableProductionCapacity: Int,
    val yearToDateSpending: ManagementSpending = ManagementSpending(),
    /** Current focus; the prototype cannot yet execute a product/segment pivot. */
    val currentFocus: MarketSegment? = null
)

/** A recommendation is inert until the player or AI approves it. */
data class DecisionProposal(
    val proposalId: String,
    val annualPlan: AnnualManagementPlan,
    val quarterlyPlan: QuarterlyOperatingPlan,
    val directorArchetype: DirectorArchetype,
    val rationale: List<String>,
    /** Confidence in the recommendation, not a guarantee of its outcome. */
    val confidence: Double
) {
    val period: PlanningPeriod
        get() = quarterlyPlan.period

    init {
        require(proposalId.isNotBlank()) { "Proposal ID must not be blank." }
        require(confidence.isFinite() && confidence in 0.0..1.0) {
            "Proposal confidence must be finite and between 0 and 1."
        }
    }
}

enum class ProposalReviewStatus {
    ACCEPTED_AS_PROPOSED,
    MODIFIED_AND_ACCEPTED,
    REJECTED
}

data class ManagementPlanApproval(
    val source: ManagementPlanSource,
    val proposalId: String? = null,
    val modifiedFromProposal: Boolean = false
) {
    init {
        require(!modifiedFromProposal || source == ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL) {
            "Only a player-approved director proposal can be marked as modified."
        }
        if (source == ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL) {
            require(!proposalId.isNullOrBlank()) {
                "A director-approved plan must retain its proposal ID."
            }
        }
        if (source == ManagementPlanSource.PLAYER_MANUAL) {
            require(proposalId == null) {
                "A manual plan must not reference a director proposal."
            }
        }
    }
}

data class ApprovedManagementPlan(
    val annualPlan: AnnualManagementPlan,
    val quarterlyPlan: QuarterlyOperatingPlan,
    val approval: ManagementPlanApproval
)

/** Result of reviewing a director proposal. Rejection never produces an approved plan. */
data class ProposalReviewResult(
    val proposalId: String,
    val status: ProposalReviewStatus,
    val approvedPlan: ApprovedManagementPlan?
) {
    init {
        require(proposalId.isNotBlank()) { "Proposal ID must not be blank." }
        if (status == ProposalReviewStatus.REJECTED) {
            require(approvedPlan == null) {
                "A rejected proposal cannot contain an approved plan."
            }
        } else {
            require(approvedPlan != null) {
                "An accepted proposal must contain an approved plan."
            }
            require(approvedPlan.approval.proposalId == proposalId) {
                "Approved plan must preserve the reviewed proposal ID."
            }
            require(
                approvedPlan.approval.modifiedFromProposal ==
                    (status == ProposalReviewStatus.MODIFIED_AND_ACCEPTED)
            ) {
                "Approval metadata must match the proposal review status."
            }
        }
    }
}

object DecisionProposalWorkflow {
    fun acceptUnchanged(proposal: DecisionProposal): ProposalReviewResult =
        ProposalReviewResult(
            proposalId = proposal.proposalId,
            status = ProposalReviewStatus.ACCEPTED_AS_PROPOSED,
            approvedPlan = ApprovedManagementPlan(
                annualPlan = proposal.annualPlan,
                quarterlyPlan = proposal.quarterlyPlan,
                approval = ManagementPlanApproval(
                    source = ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL,
                    proposalId = proposal.proposalId
                )
            )
        )

    fun acceptModified(
        proposal: DecisionProposal,
        annualPlan: AnnualManagementPlan,
        quarterlyPlan: QuarterlyOperatingPlan
    ): ProposalReviewResult {
        require(annualPlan != proposal.annualPlan || quarterlyPlan != proposal.quarterlyPlan) {
            "A modified proposal must differ from the original recommendation."
        }
        return ProposalReviewResult(
            proposalId = proposal.proposalId,
            status = ProposalReviewStatus.MODIFIED_AND_ACCEPTED,
            approvedPlan = ApprovedManagementPlan(
                annualPlan = annualPlan,
                quarterlyPlan = quarterlyPlan,
                approval = ManagementPlanApproval(
                    source = ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL,
                    proposalId = proposal.proposalId,
                    modifiedFromProposal = true
                )
            )
        )
    }

    fun reject(proposal: DecisionProposal): ProposalReviewResult =
        ProposalReviewResult(
            proposalId = proposal.proposalId,
            status = ProposalReviewStatus.REJECTED,
            approvedPlan = null
        )
}

enum class PlanIssueSeverity {
    ERROR,
    WARNING
}

enum class PlanIssueCode {
    PERIOD_MISMATCH,
    INVALID_FINANCIAL_VALUE,
    NEGATIVE_SPENDING,
    ANNUAL_BUDGET_EXCEEDED,
    MARKET_RESEARCH_SPEND_MISMATCH,
    INVALID_PRICE_MULTIPLIER,
    NEGATIVE_PRODUCTION,
    PRODUCTION_EXCEEDS_CAPACITY,
    NEGATIVE_TARGET_INVENTORY,
    INVALID_PRODUCTION_CAPACITY,
    UNSUPPORTED_STRATEGIC_FOCUS_CHANGE,
    UNSUPPORTED_SPENDING_CATEGORY,
    INSUFFICIENT_CASH,
    MINIMUM_CASH_RESERVE_AT_RISK
}

data class PlanValidationIssue(
    val code: PlanIssueCode,
    val severity: PlanIssueSeverity,
    val field: String,
    val message: String
)

data class PlanValidationResult(
    val issues: List<PlanValidationIssue>
) {
    val errors: List<PlanValidationIssue>
        get() = issues.filter { it.severity == PlanIssueSeverity.ERROR }

    val warnings: List<PlanValidationIssue>
        get() = issues.filter { it.severity == PlanIssueSeverity.WARNING }

    val isValid: Boolean
        get() = errors.isEmpty()
}

/** Typed instructions produced only after an approved plan passes validation. */
data class ExecutableManagementOrders(
    val period: PlanningPeriod,
    val strategicFocus: MarketSegment,
    val marketResearchLevel: MarketResearchLevel,
    val priceMultiplier: Double,
    val plannedProductionUnits: Int,
    val targetInventoryUnits: Int,
    val spending: ManagementSpending,
    val approval: ManagementPlanApproval
)

/** Immutable quarter report of approved orders; actual outcomes live on CompanyQuarterResult. */
data class ManagementPlanQuarterSnapshot(
    val period: PlanningPeriod,
    val approval: ManagementPlanApproval,
    val strategicFocus: MarketSegment,
    val marketResearchLevel: MarketResearchLevel,
    val plannedPriceMultiplier: Double,
    val plannedProductionUnits: Int,
    val targetInventoryUnits: Int,
    val plannedSpending: ManagementSpending
)

fun ExecutableManagementOrders.toQuarterSnapshot(): ManagementPlanQuarterSnapshot =
    ManagementPlanQuarterSnapshot(
        period = period,
        approval = approval,
        strategicFocus = strategicFocus,
        marketResearchLevel = marketResearchLevel,
        plannedPriceMultiplier = priceMultiplier,
        plannedProductionUnits = plannedProductionUnits,
        targetInventoryUnits = targetInventoryUnits,
        plannedSpending = spending
    )

data class ManagementPlanExecutionResult(
    val validation: PlanValidationResult,
    val orders: ExecutableManagementOrders?
) {
    val isExecutable: Boolean
        get() = orders != null && validation.isValid
}

/**
 * Validates plans without silently clamping or rewriting values.
 * A reserve shortfall is a warning so the user can knowingly accept liquidity risk.
 */
object ManagementPlanValidator {
    private const val MIN_PRICE_MULTIPLIER = 0.55
    private const val MAX_PRICE_MULTIPLIER = 1.65

    fun validate(
        annualPlan: AnnualManagementPlan,
        quarterlyPlan: QuarterlyOperatingPlan,
        context: ManagementPlanContext
    ): PlanValidationResult {
        val issues = mutableListOf<PlanValidationIssue>()

        fun issue(
            code: PlanIssueCode,
            field: String,
            message: String,
            severity: PlanIssueSeverity = PlanIssueSeverity.ERROR
        ) {
            issues += PlanValidationIssue(code, severity, field, message)
        }

        if (annualPlan.year != quarterlyPlan.period.year ||
            context.period != quarterlyPlan.period
        ) {
            issue(
                PlanIssueCode.PERIOD_MISMATCH,
                "period",
                "Annual plan, quarterly plan and execution context must refer to the same year and quarter."
            )
        }
        if (context.currentFocus != null && annualPlan.strategicFocus != context.currentFocus) {
            issue(
                PlanIssueCode.UNSUPPORTED_STRATEGIC_FOCUS_CHANGE,
                "strategicFocus",
                "Changing the company's product segment requires a product-pivot system that is not available in this prototype."
            )
        }

        if (!context.currentCash.isFinite() || context.currentCash < 0.0) {
            issue(
                PlanIssueCode.INVALID_FINANCIAL_VALUE,
                "currentCash",
                "Current cash must be finite and non-negative."
            )
        }
        if (context.availableProductionCapacity < 0) {
            issue(
                PlanIssueCode.INVALID_PRODUCTION_CAPACITY,
                "availableProductionCapacity",
                "Available production capacity cannot be negative."
            )
        }

        fun validateSpending(spending: ManagementSpending, prefix: String) {
            listOf(
                "marketing" to spending.marketing,
                "marketResearch" to spending.marketResearch,
                "researchAndDevelopment" to spending.researchAndDevelopment,
                "capitalInvestment" to spending.capitalInvestment
            ).forEach { (field, amount) ->
                when {
                    !amount.isFinite() -> issue(
                        PlanIssueCode.INVALID_FINANCIAL_VALUE,
                        "$prefix.$field",
                        "Spending must be finite."
                    )
                    amount < 0.0 -> issue(
                        PlanIssueCode.NEGATIVE_SPENDING,
                        "$prefix.$field",
                        "Spending cannot be negative."
                    )
                }
            }
        }

        validateSpending(annualPlan.annualSpendingLimits, "annualSpendingLimits")
        validateSpending(quarterlyPlan.plannedSpending, "plannedSpending")
        validateSpending(context.yearToDateSpending, "yearToDateSpending")

        if (quarterlyPlan.plannedSpending.researchAndDevelopment.isFinite() &&
            quarterlyPlan.plannedSpending.researchAndDevelopment > 0.0
        ) {
            issue(
                PlanIssueCode.UNSUPPORTED_SPENDING_CATEGORY,
                "plannedSpending.researchAndDevelopment",
                "Product R&D spending cannot be executed until engineering projects are implemented."
            )
        }
        if (quarterlyPlan.plannedSpending.capitalInvestment.isFinite() &&
            quarterlyPlan.plannedSpending.capitalInvestment > 0.0
        ) {
            issue(
                PlanIssueCode.UNSUPPORTED_SPENDING_CATEGORY,
                "plannedSpending.capitalInvestment",
                "Capital investment cannot be executed until plants and capacity investment are implemented."
            )
        }

        if (!annualPlan.minimumCashReserve.isFinite() || annualPlan.minimumCashReserve < 0.0) {
            issue(
                PlanIssueCode.INVALID_FINANCIAL_VALUE,
                "minimumCashReserve",
                "Minimum cash reserve must be finite and non-negative."
            )
        }

        val budgetChecks = listOf(
            Triple("marketing", annualPlan.annualSpendingLimits.marketing,
                quarterlyPlan.plannedSpending.marketing) to context.yearToDateSpending.marketing,
            Triple("marketResearch", annualPlan.annualSpendingLimits.marketResearch,
                quarterlyPlan.plannedSpending.marketResearch) to context.yearToDateSpending.marketResearch,
            Triple("researchAndDevelopment", annualPlan.annualSpendingLimits.researchAndDevelopment,
                quarterlyPlan.plannedSpending.researchAndDevelopment) to
                context.yearToDateSpending.researchAndDevelopment,
            Triple("capitalInvestment", annualPlan.annualSpendingLimits.capitalInvestment,
                quarterlyPlan.plannedSpending.capitalInvestment) to
                context.yearToDateSpending.capitalInvestment
        )

        budgetChecks.forEach { (category, spentBefore) ->
            val (field, annualLimit, planned) = category
            if (annualLimit.isFinite() && annualLimit >= 0.0 &&
                spentBefore.isFinite() && spentBefore >= 0.0 &&
                planned.isFinite() && planned >= 0.0 &&
                spentBefore + planned > annualLimit
            ) {
                issue(
                    PlanIssueCode.ANNUAL_BUDGET_EXCEEDED,
                    "plannedSpending.$field",
                    "Year-to-date plus this quarter's spending exceeds the approved annual limit."
                )
            }
        }

        val plannedMarketResearchSpend = quarterlyPlan.plannedSpending.marketResearch
        val requiredMarketResearchSpend = annualPlan.marketResearchLevel.quarterlyCost
        if (plannedMarketResearchSpend.isFinite() && plannedMarketResearchSpend >= 0.0 &&
            kotlin.math.abs(plannedMarketResearchSpend - requiredMarketResearchSpend) > 0.000001
        ) {
            issue(
                PlanIssueCode.MARKET_RESEARCH_SPEND_MISMATCH,
                "plannedSpending.marketResearch",
                "Quarterly market-research spending must match the selected research level's recurring cost."
            )
        }

        if (!quarterlyPlan.priceMultiplier.isFinite() ||
            quarterlyPlan.priceMultiplier !in MIN_PRICE_MULTIPLIER..MAX_PRICE_MULTIPLIER
        ) {
            issue(
                PlanIssueCode.INVALID_PRICE_MULTIPLIER,
                "priceMultiplier",
                "Price multiplier must be between 0.55 and 1.65."
            )
        }

        when {
            quarterlyPlan.plannedProductionUnits < 0 -> issue(
                PlanIssueCode.NEGATIVE_PRODUCTION,
                "plannedProductionUnits",
                "Planned production cannot be negative."
            )
            context.availableProductionCapacity >= 0 &&
                quarterlyPlan.plannedProductionUnits > context.availableProductionCapacity -> issue(
                PlanIssueCode.PRODUCTION_EXCEEDS_CAPACITY,
                "plannedProductionUnits",
                "Planned production exceeds available quarterly capacity."
            )
        }

        if (quarterlyPlan.targetInventoryUnits < 0) {
            issue(
                PlanIssueCode.NEGATIVE_TARGET_INVENTORY,
                "targetInventoryUnits",
                "Target inventory cannot be negative."
            )
        }

        val quarterSpend = quarterlyPlan.plannedSpending.total
        val spendingValuesAreValid = listOf(
            quarterlyPlan.plannedSpending.marketing,
            quarterlyPlan.plannedSpending.marketResearch,
            quarterlyPlan.plannedSpending.researchAndDevelopment,
            quarterlyPlan.plannedSpending.capitalInvestment
        ).all { it.isFinite() && it >= 0.0 }

        if (spendingValuesAreValid && !quarterSpend.isFinite()) {
            issue(
                PlanIssueCode.INVALID_FINANCIAL_VALUE,
                "plannedSpending.total",
                "Total quarterly spending must be finite."
            )
        } else if (spendingValuesAreValid && context.currentCash.isFinite() &&
            context.currentCash >= 0.0 && quarterSpend > context.currentCash
        ) {
            issue(
                PlanIssueCode.INSUFFICIENT_CASH,
                "plannedSpending",
                "Quarterly spending exceeds the company's current cash."
            )
        } else if (spendingValuesAreValid && context.currentCash.isFinite() &&
            context.currentCash >= 0.0 && quarterSpend.isFinite() &&
            annualPlan.minimumCashReserve.isFinite() && annualPlan.minimumCashReserve >= 0.0 &&
            context.currentCash - quarterSpend < annualPlan.minimumCashReserve
        ) {
            issue(
                PlanIssueCode.MINIMUM_CASH_RESERVE_AT_RISK,
                "minimumCashReserve",
                "Executing this plan would reduce cash below the annual minimum reserve.",
                PlanIssueSeverity.WARNING
            )
        }

        return PlanValidationResult(issues)
    }
}

/**
 * The one conversion path for manual player, player-approved director, and AI plans.
 * Approval source is carried as audit metadata; it never changes execution mapping.
 */
object ManagementPlanExecutor {
    fun prepareExecution(
        approvedPlan: ApprovedManagementPlan,
        context: ManagementPlanContext
    ): ManagementPlanExecutionResult {
        val validation = ManagementPlanValidator.validate(
            approvedPlan.annualPlan,
            approvedPlan.quarterlyPlan,
            context
        )
        if (!validation.isValid) {
            return ManagementPlanExecutionResult(validation = validation, orders = null)
        }

        return ManagementPlanExecutionResult(
            validation = validation,
            orders = ExecutableManagementOrders(
                period = approvedPlan.quarterlyPlan.period,
                strategicFocus = approvedPlan.annualPlan.strategicFocus,
                marketResearchLevel = approvedPlan.annualPlan.marketResearchLevel,
                priceMultiplier = approvedPlan.quarterlyPlan.priceMultiplier,
                plannedProductionUnits = approvedPlan.quarterlyPlan.plannedProductionUnits,
                targetInventoryUnits = approvedPlan.quarterlyPlan.targetInventoryUnits,
                spending = approvedPlan.quarterlyPlan.plannedSpending,
                approval = approvedPlan.approval
            )
        )
    }
}
