package xyz.neruxov.abtest.integration

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class CriteriaB3LifecycleIntegrationTest : BaseIntegrationTest() {
    @Test
    @DisplayName("[B3-1] Experiment transitions from DRAFT to IN_REVIEW")
    fun transitionsDraftToInReview() {
        val actors = createActors()
        val fixture = createDraftExperiment(actors)

        submitForReview(actors.experimenterToken, fixture.experimentId)
            .then()
            .statusCode(200)
            .body("status", equalTo("IN_REVIEW"))
    }

    @Test
    @DisplayName("[B3-2] Experiment transitions from IN_REVIEW to APPROVED when threshold met")
    fun transitionsInReviewToApprovedWhenThresholdMet() {
        val actors = createActors()
        val fixture = createDraftExperiment(actors)
        setApproverGroup(
            token = actors.adminToken,
            experimenterId = actors.experimenterId,
            approverIds = listOf(actors.approverId),
            minApprovals = 1,
        ).then().statusCode(200)

        submitForReview(actors.experimenterToken, fixture.experimentId).then().statusCode(200)
        reviewExperiment(actors.approverToken, fixture.experimentId, "APPROVED")
            .then()
            .statusCode(200)
            .body("status", equalTo("APPROVED"))
    }

    @Test
    @DisplayName("[B3-3] Start is blocked when approvals are below threshold")
    fun startIsBlockedWithoutEnoughApprovals() {
        val actors = createActors(withSecondApprover = true)
        val secondApproverId = requireNotNull(actors.secondApproverId)
        val fixture = createDraftExperiment(actors)
        setApproverGroup(
            token = actors.adminToken,
            experimenterId = actors.experimenterId,
            approverIds = listOf(actors.approverId, secondApproverId),
            minApprovals = 2,
        ).then().statusCode(200)

        submitForReview(actors.experimenterToken, fixture.experimentId).then().statusCode(200)
        reviewExperiment(actors.approverToken, fixture.experimentId, "APPROVED").then().statusCode(200)
        val startResponse = startExperiment(actors.experimenterToken, fixture.experimentId)

        startResponse.statusCode shouldBe 409
        val statusAfterStartAttempt = getExperimentStatus(actors.experimenterToken, fixture.experimentId)
        statusAfterStartAttempt shouldNotBe "RUNNING"
    }

    @Test
    @DisplayName("[B3-4] Invalid lifecycle transition is blocked")
    fun invalidTransitionIsBlocked() {
        val actors = createActors()
        val fixture = createDraftExperiment(actors)

        val response = startExperiment(actors.experimenterToken, fixture.experimentId)

        response.statusCode shouldBe 409
    }

    @Test
    @DisplayName("[B3-5] Only configured approvers can review")
    fun onlyConfiguredApproversCanReview() {
        val actors = createActors(withSecondApprover = true)
        val secondApproverToken = requireNotNull(actors.secondApproverToken)
        val fixture = createDraftExperiment(actors)
        setApproverGroup(
            token = actors.adminToken,
            experimenterId = actors.experimenterId,
            approverIds = listOf(actors.approverId),
            minApprovals = 1,
        ).then().statusCode(200)

        submitForReview(actors.experimenterToken, fixture.experimentId).then().statusCode(200)
        val unauthorizedReview = reviewExperiment(secondApproverToken, fixture.experimentId, "APPROVED")

        unauthorizedReview.statusCode shouldBe 403
        getExperimentStatus(actors.experimenterToken, fixture.experimentId) shouldBe "IN_REVIEW"
    }
}
