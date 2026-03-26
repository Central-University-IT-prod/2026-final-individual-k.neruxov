package xyz.neruxov.abtest.integration

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.restassured.RestAssured
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class CriteriaB1IntegrationTest : BaseIntegrationTest() {
    @Test
    @DisplayName("[B1-4] Service reaches working state and health endpoints are available")
    fun serviceReachesWorkingState() {
        RestAssured.get("/health").then().statusCode(200)
        RestAssured.get("/ready").then().statusCode(200)
    }

    @Test
    @DisplayName("[B1-5] Happy path decide -> event -> report works end-to-end")
    fun happyPathDecideEventReport() {
        val actors = createActors()
        val eventTypeKey = randomKey("evt.b1.happy")
        val metricKey = randomKey("metric.b1.happy")

        createEventType(token = actors.adminToken, key = eventTypeKey, requiresExposure = false).then().statusCode(201)
        createMetric(
            token = actors.adminToken,
            key = metricKey,
            eventTypeKey = eventTypeKey,
            aggregation = "COUNT",
        ).then().statusCode(201)

        val fixture = createDraftExperiment(actors = actors, metricKeys = listOf(metricKey))
        approveAndStart(actors, fixture.experimentId)

        val decision = decideOne(actors.experimenterToken, "subject-b1-happy-path", fixture.flagKey)
        decision.decisionId shouldNotBe null

        ingestEvents(
            token = actors.experimenterToken,
            events = listOf(event(eventTypeKey = eventTypeKey, decisionId = decision.decisionId)),
        ).then().statusCode(200)

        val from = Instant.now().minus(Duration.ofDays(1))
        val to = Instant.now().plus(Duration.ofDays(1))
        val report = getReport(actors.experimenterToken, fixture.experimentId, from, to)
        metricTotal(report, metricKey) shouldBe 1.0
    }
}
