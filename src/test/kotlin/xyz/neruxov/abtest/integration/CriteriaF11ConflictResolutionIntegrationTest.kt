package xyz.neruxov.abtest.integration

import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class CriteriaF11ConflictResolutionIntegrationTest : BaseIntegrationTest() {
    @Test
    @DisplayName("[F11-1] Conflict domain resolves to one deterministic winner with audit")
    fun conflictDomainResolvesWithDeterministicWinnerAndAudit() {
        val actors = createActors()
        setApproverGroup(
            token = actors.adminToken,
            experimenterId = actors.experimenterId,
            approverIds = listOf(actors.approverId),
            minApprovals = 1,
        ).then().statusCode(200)

        val lowFlag = randomKey("ff.f11.low")
        val highFlag = randomKey("ff.f11.high")
        createFlag(actors.experimenterToken, lowFlag, defaultValue = "default-low").then().statusCode(201)
        createFlag(actors.experimenterToken, highFlag, defaultValue = "default-high").then().statusCode(201)

        val lowExpId =
            createExperiment(
                token = actors.experimenterToken,
                flagKey = lowFlag,
                name = "f11-low-priority",
                variants = listOf(variant("control", "variant-low", 1.0, true)),
                conflictDomains = listOf("checkout-ui"),
                conflictPolicy = "PRIORITY_TIERS",
                conflictPriority = 1,
            ).then().statusCode(201).extract().path<String>("id")
        submitForReview(actors.experimenterToken, lowExpId).then().statusCode(200)
        reviewExperiment(actors.approverToken, lowExpId, "APPROVED").then().statusCode(200)
        startExperiment(actors.experimenterToken, lowExpId).then().statusCode(200)

        val highExpId =
            createExperiment(
                token = actors.experimenterToken,
                flagKey = highFlag,
                name = "f11-high-priority",
                variants = listOf(variant("control", "variant-high", 1.0, true)),
                conflictDomains = listOf("checkout-ui"),
                conflictPolicy = "PRIORITY_TIERS",
                conflictPriority = 10,
            ).then().statusCode(201).extract().path<String>("id")
        submitForReview(actors.experimenterToken, highExpId).then().statusCode(200)
        reviewExperiment(actors.approverToken, highExpId, "APPROVED").then().statusCode(200)
        startExperiment(actors.experimenterToken, highExpId).then().statusCode(200)

        val subjectId = "f11-subject-001"
        val firstDecisions = decideMany(actors.experimenterToken, subjectId, listOf(lowFlag, highFlag))
        val secondDecisions = decideMany(actors.experimenterToken, subjectId, listOf(lowFlag, highFlag))

        firstDecisions.getValue(lowFlag).value shouldBe "default-low"
        firstDecisions.getValue(highFlag).value shouldBe "variant-high"
        secondDecisions.getValue(lowFlag).value shouldBe firstDecisions.getValue(lowFlag).value
        secondDecisions.getValue(highFlag).value shouldBe firstDecisions.getValue(highFlag).value
        val firstNonDefaultCount =
            listOf(
                firstDecisions.getValue(lowFlag).value to "default-low",
                firstDecisions.getValue(highFlag).value to "default-high",
            ).count { (actual, default) -> actual != default }
        val secondNonDefaultCount =
            listOf(
                secondDecisions.getValue(lowFlag).value to "default-low",
                secondDecisions.getValue(highFlag).value to "default-high",
            ).count { (actual, default) -> actual != default }
        firstNonDefaultCount shouldBe 1
        secondNonDefaultCount shouldBe 1

        val auditRows =
            jdbcTemplate.queryForList(
                """
                SELECT policy, conflict_domain, winner_experiment_id::text AS winner_id, losing_experiment_ids
                FROM conflict_resolution_audits
                WHERE subject_id = ?
                ORDER BY resolved_at DESC
                """.trimIndent(),
                subjectId,
            )
        auditRows.shouldNotBeEmpty()

        auditRows.forEach { audit ->
            audit["policy"] shouldBe "PRIORITY_TIERS"
            audit["conflict_domain"] shouldBe "checkout-ui"
            audit["winner_id"] shouldBe highExpId
            (audit["losing_experiment_ids"]?.toString() ?: "") shouldContain lowExpId
        }
    }
}
