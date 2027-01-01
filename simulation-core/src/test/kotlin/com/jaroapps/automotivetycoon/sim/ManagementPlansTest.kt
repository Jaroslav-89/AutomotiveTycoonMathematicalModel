package com.jaroapps.automotivetycoon.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ManagementPlansTest {

    private val period = PlanningPeriod(1, 2)

    private val annualPlan = AnnualManagementPlan(
        year = 1,
        strategicFocus = MarketSegment.FAMILY,
        marketResearchLevel = MarketResearchLevel.ADVANCED,
        annualSpendingLimits = ManagementSpending(
            marketing = 8_000_000.0,
            marketResearch = 4_000_000.0,
            researchAndDevelopment = 12_000_000.0,
            capitalInvestment = 5_000_000.0
        ),
        minimumCashReserve = 5_000_000.0
    )

    private val quarterlyPlan = QuarterlyOperatingPlan(
        period = period,
        priceMultiplier = 1.05,
        plannedProductionUnits = 5_000,
        targetInventoryUnits = 1_200,
        plannedSpending = ManagementSpending(
            marketing = 2_000_000.0,
            marketResearch = MarketResearchLevel.ADVANCED.quarterlyCost,
            researchAndDevelopment = 1_000_000.0,
            capitalInvestment = 500_000.0
        )
    )

    private val context = ManagementPlanContext(
        period = period,
        currentCash = 12_000_000.0,
        availableProductionCapacity = 6_000,
        yearToDateSpending = ManagementSpending(
            marketing = 1_000_000.0,
            marketResearch = 1_500_000.0,
            researchAndDevelopment = 2_000_000.0,
            capitalInvestment = 500_000.0
        )
    )

    private fun approvedPlan(source: ManagementPlanSource, modified: Boolean = false) =
        ApprovedManagementPlan(
            annualPlan = annualPlan,
            quarterlyPlan = quarterlyPlan,
            approval = ManagementPlanApproval(
                source = source,
                proposalId = if (source == ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL) {
                    "proposal-1"
                } else null,
                modifiedFromProposal = modified
            )
        )

    private fun proposal() = DecisionProposal(
        proposalId = "director-2027-q2",
        annualPlan = annualPlan,
        quarterlyPlan = quarterlyPlan,
        directorArchetype = DirectorArchetype.MARKET_ADAPTER,
        rationale = listOf("Recent demand is shifting toward the family segment."),
        confidence = 0.72
    )

    @Test
    fun validPlanProducesExecutableOrders() {
        val result = ManagementPlanExecutor.prepareExecution(
            approvedPlan(ManagementPlanSource.PLAYER_MANUAL),
            context
        )

        assertTrue(result.validation.isValid)
        assertTrue(result.isExecutable)
        val orders = assertNotNull(result.orders)
        assertEquals(period, orders.period)
        assertEquals(MarketSegment.FAMILY, orders.strategicFocus)
        assertEquals(MarketResearchLevel.ADVANCED, orders.marketResearchLevel)
        assertEquals(1.05, orders.priceMultiplier)
        assertEquals(5_000, orders.plannedProductionUnits)
        assertEquals(1_200, orders.targetInventoryUnits)
        assertEquals(4_250_000.0, orders.spending.total)
    }

    @Test
    fun manualDirectorAndAiPlansUseTheSameExecutionMapping() {
        val manual = ManagementPlanExecutor.prepareExecution(
            approvedPlan(ManagementPlanSource.PLAYER_MANUAL), context
        )
        val director = ManagementPlanExecutor.prepareExecution(
            approvedPlan(ManagementPlanSource.PLAYER_DIRECTOR_PROPOSAL, modified = true),
            context
        )
        val ai = ManagementPlanExecutor.prepareExecution(
            approvedPlan(ManagementPlanSource.AI_POLICY), context
        )

        assertTrue(manual.isExecutable)
        assertTrue(director.isExecutable)
        assertTrue(ai.isExecutable)
        assertEquals(
            manual.orders?.copy(approval = director.orders!!.approval),
            director.orders
        )
        assertEquals(
            manual.orders?.copy(approval = ai.orders!!.approval),
            ai.orders
        )
    }

    @Test
    fun annualSpendingLimitIncludesYearToDateAndCurrentQuarter() {
        val lowLimitPlan = annualPlan.copy(
            annualSpendingLimits = annualPlan.annualSpendingLimits.copy(marketing = 2_500_000.0)
        )
        val result = ManagementPlanValidator.validate(lowLimitPlan, quarterlyPlan, context)

        assertFalse(result.isValid)
        assertTrue(result.issues.any {
            it.code == PlanIssueCode.ANNUAL_BUDGET_EXCEEDED &&
                it.field == "plannedSpending.marketing"
        })
    }

    @Test
    fun productionAboveCapacityAndOutOfRangePriceAreRejectedWithoutClamping() {
        val invalidPlan = quarterlyPlan.copy(
            priceMultiplier = 2.0,
            plannedProductionUnits = 6_001
        )
        val result = ManagementPlanExecutor.prepareExecution(
            approvedPlan(ManagementPlanSource.PLAYER_MANUAL).copy(
                quarterlyPlan = invalidPlan
            ),
            context
        )

        assertFalse(result.validation.isValid)
        assertNull(result.orders)
        assertTrue(result.validation.issues.any {
            it.code == PlanIssueCode.INVALID_PRICE_MULTIPLIER
        })
        assertTrue(result.validation.issues.any {
            it.code == PlanIssueCode.PRODUCTION_EXCEEDS_CAPACITY
        })
        assertEquals(2.0, invalidPlan.priceMultiplier)
    }

    @Test
    fun unaffordablePlanIsRejectedButReservePressureIsOnlyWarned() {
        val unaffordable = ManagementPlanValidator.validate(
            annualPlan,
            quarterlyPlan,
            context.copy(currentCash = 2_000_000.0)
        )
        assertFalse(unaffordable.isValid)
        assertTrue(unaffordable.issues.any {
            it.code == PlanIssueCode.INSUFFICIENT_CASH
        })

        val reserveWarning = ManagementPlanValidator.validate(
            annualPlan,
            quarterlyPlan,
            context.copy(currentCash = 8_000_000.0)
        )
        assertTrue(reserveWarning.isValid)
        assertTrue(reserveWarning.issues.any {
            it.code == PlanIssueCode.MINIMUM_CASH_RESERVE_AT_RISK &&
                it.severity == PlanIssueSeverity.WARNING
        })
    }

    @Test
    fun mismatchedPeriodsAndNegativeSpendingAreRejected() {
        val wrongPeriod = quarterlyPlan.copy(period = PlanningPeriod(2, 1))
        val negativeSpending = quarterlyPlan.copy(
            plannedSpending = ManagementSpending(marketing = -1.0)
        )

        val periodResult = ManagementPlanValidator.validate(annualPlan, wrongPeriod, context)
        val spendingResult = ManagementPlanValidator.validate(annualPlan, negativeSpending, context)

        assertFalse(periodResult.isValid)
        assertTrue(periodResult.issues.any { it.code == PlanIssueCode.PERIOD_MISMATCH })
        assertFalse(spendingResult.isValid)
        assertTrue(spendingResult.issues.any { it.code == PlanIssueCode.NEGATIVE_SPENDING })
    }

    @Test
    fun decisionProposalCanBeAcceptedModifiedOrRejected() {
        val proposal = proposal()
        val accepted = DecisionProposalWorkflow.acceptUnchanged(proposal)
        val modifiedPlan = quarterlyPlan.copy(priceMultiplier = 1.12)
        val modified = DecisionProposalWorkflow.acceptModified(
            proposal = proposal,
            annualPlan = annualPlan,
            quarterlyPlan = modifiedPlan
        )
        val rejected = DecisionProposalWorkflow.reject(proposal)

        assertEquals(ProposalReviewStatus.ACCEPTED_AS_PROPOSED, accepted.status)
        assertEquals(proposal.quarterlyPlan, accepted.approvedPlan?.quarterlyPlan)
        assertFalse(accepted.approvedPlan?.approval?.modifiedFromProposal ?: true)

        assertEquals(ProposalReviewStatus.MODIFIED_AND_ACCEPTED, modified.status)
        assertEquals(1.12, modified.approvedPlan?.quarterlyPlan?.priceMultiplier)
        assertTrue(modified.approvedPlan?.approval?.modifiedFromProposal == true)

        assertEquals(ProposalReviewStatus.REJECTED, rejected.status)
        assertNull(rejected.approvedPlan)
    }

    @Test
    fun manualModeDoesNotAllowDirectorRecommendations() {
        assertFalse(ManagementMode.MANUAL.allowsDirectorProposals)
        assertTrue(ManagementMode.DIRECTOR_ASSISTED.allowsDirectorProposals)
    }

    @Test
    fun selectedMarketResearchTierMustBeBudgetedAtItsRecurringQuarterlyCost() {
        val underfunded = quarterlyPlan.copy(
            plannedSpending = quarterlyPlan.plannedSpending.copy(marketResearch = 0.0)
        )
        val result = ManagementPlanValidator.validate(annualPlan, underfunded, context)

        assertFalse(result.isValid)
        assertTrue(result.issues.any {
            it.code == PlanIssueCode.MARKET_RESEARCH_SPEND_MISMATCH
        })
    }

    @Test
    fun decisionProposalRequiresValidConfidenceAndModifiedApprovalRequiresDirectorSource() {
        val invalidProposal = runCatching {
            DecisionProposal(
                proposalId = "bad",
                annualPlan = annualPlan,
                quarterlyPlan = quarterlyPlan,
                directorArchetype = DirectorArchetype.BALANCED,
                rationale = emptyList(),
                confidence = 1.2
            )
        }.exceptionOrNull()
        val invalidApproval = runCatching {
            ManagementPlanApproval(
                source = ManagementPlanSource.PLAYER_MANUAL,
                modifiedFromProposal = true
            )
        }.exceptionOrNull()

        assertTrue(invalidProposal is IllegalArgumentException)
        assertTrue(invalidApproval is IllegalArgumentException)
    }
}
