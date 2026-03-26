package xyz.neruxov.abtest.integration

import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.restassured.RestAssured
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class CriteriaB5GuardrailsIntegrationTest : BaseIntegrationTest() {
    @Test
    @DisplayName("[B5-1,B5-2] Experiment stores guardrail metric_key and threshold")
    fun experimentStoresGuardrailMetricAndThreshold() {
        val actors = createActors()
        val guardrailEventTypeKey = randomKey("evt.guardrail.store")
        val guardrailMetricKey = randomKey("metric.guardrail.store")
        createEventType(token = actors.adminToken, key = guardrailEventTypeKey, requiresExposure = false).then().statusCode(201)
        createMetric(
            token = actors.adminToken,
            key = guardrailMetricKey,
            eventTypeKey = guardrailEventTypeKey,
            aggregation = "COUNT",
        ).then().statusCode(201)

        val guardrails =
            listOf(
                mapOf(
                    "metricKey" to guardrailMetricKey,
                    "threshold" to 10.0,
                    "windowSeconds" to 600,
                    "action" to "PAUSE",
                ),
            )
        val fixture = createDraftExperiment(actors = actors, guardrails = guardrails, metricKeys = listOf(guardrailMetricKey))

        RestAssured
            .given()
            .header("Authorization", "Bearer ${actors.experimenterToken}")
            .get("/api/v1/experiments/${fixture.experimentId}")
            .then()
            .statusCode(200)
            .body("guardrails[0].metricKey", equalTo(guardrailMetricKey))
            .body("guardrails[0].threshold", equalTo(10.0f))
    }

    @Test
    @DisplayName("[B5-3,B5-4,B5-5] Guardrail breach is detected, action applied, and audit recorded")
    fun guardrailBreachIsDetectedAndAudited() {
        val actors = createActors()
        val guardrailEventTypeKey = randomKey("evt.guardrail.trigger")
        val guardrailMetricKey = randomKey("metric.guardrail.trigger")
        createEventType(token = actors.adminToken, key = guardrailEventTypeKey, requiresExposure = false).then().statusCode(201)
        createMetric(
            token = actors.adminToken,
            key = guardrailMetricKey,
            eventTypeKey = guardrailEventTypeKey,
            aggregation = "COUNT",
        ).then().statusCode(201)

        val fixture =
            createDraftExperiment(
                actors = actors,
                metricKeys = listOf(guardrailMetricKey),
                guardrails =
                    listOf(
                        mapOf(
                            "metricKey" to guardrailMetricKey,
                            "threshold" to 0.0,
                            "windowSeconds" to 3600,
                            "action" to "PAUSE",
                        ),
                    ),
            )
        approveAndStart(actors, fixture.experimentId)

        val decision = decideOne(actors.experimenterToken, "subject-guardrail", fixture.flagKey)
        ingestEvents(
            token = actors.experimenterToken,
            events = listOf(event(eventTypeKey = guardrailEventTypeKey, decisionId = decision.decisionId)),
        ).then().statusCode(200)

        val triggers = waitForGuardrailTriggers(actors.experimenterToken, fixture.experimentId)
        triggers.shouldNotBeEmpty()
        val first = triggers.first()

        first["metricKey"] shouldBe guardrailMetricKey
        first["action"] shouldBe "PAUSE"
        (first["windowSeconds"] as Number).toInt() shouldBe 3600
        (first["threshold"] as Number).toDouble() shouldBe 0.0
        (first["actualValue"] as Number).toDouble() shouldBe 1.0
        first["triggeredAt"] shouldNotBe null
        getExperimentStatus(actors.experimenterToken, fixture.experimentId) shouldBe "PAUSED"
    }

    @Test
    @DisplayName("[B5-6] Participation policy limits how many active experiments affect one subject")
    fun participationPolicyLimitsConcurrentAssignments() {
        val actors = createActors()
        setParticipationPolicy(
            token = actors.adminToken,
            maxConcurrentExperiments = 1,
            cooldownSeconds = 86400,
            prioritizationStrategy = "OLDEST",
        ).then().statusCode(200)

        val first = createDraftExperiment(actors = actors, defaultValue = "default-a", variants = listOf(variant("A", "exp-a", 1.0, true)))
        approveAndStart(actors, first.experimentId)

        val second = createDraftExperiment(actors = actors, defaultValue = "default-b", variants = listOf(variant("B", "exp-b", 1.0, true)))
        approveAndStart(actors, second.experimentId)

        val subjectId = "subject-participation-policy"
        val decisions = decideMany(actors.experimenterToken, subjectId, listOf(first.flagKey, second.flagKey))
        val firstValue = decisions[first.flagKey]!!.value
        val secondValue = decisions[second.flagKey]!!.value

        firstValue shouldBe "exp-a"
        secondValue shouldBe "default-b"
    }
}
