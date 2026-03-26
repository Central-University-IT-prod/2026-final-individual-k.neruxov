package xyz.neruxov.abtest.integration

import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotBeBlank
import io.restassured.RestAssured
import io.restassured.http.ContentType
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class CriteriaF7NotificationsIntegrationTest : BaseIntegrationTest() {
    @Test
    @DisplayName("[F7-1] Notification platform flow: channel/rule management + guardrail-triggered history")
    fun notificationPlatformFlowWorks() {
        val actors = createActors()
        val channelName = "f7-channel-${System.nanoTime()}"

        val channelId =
            RestAssured
                .given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer ${actors.adminToken}")
                .body(
                    mapOf(
                        "name" to channelName,
                        "channelType" to "SLACK",
                        "config" to mapOf("webhookUrl" to "https://example.invalid/hooks/f7"),
                    ),
                ).post("/api/v1/notification-channels")
                .then()
                .statusCode(201)
                .extract()
                .path<String>("id")

        val ruleId =
            RestAssured
                .given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer ${actors.adminToken}")
                .body(
                    mapOf(
                        "name" to "f7-rule-${System.nanoTime()}",
                        "triggerEvents" to listOf("GUARDRAIL_TRIGGERED"),
                        "channelIds" to listOf(channelId),
                        "rateLimitSeconds" to 60,
                    ),
                ).post("/api/v1/notification-rules")
                .then()
                .statusCode(201)
                .body("channelIds[0]", equalTo(channelId))
                .body("triggerEvents[0]", equalTo("GUARDRAIL_TRIGGERED"))
                .extract()
                .path<String>("id")

        RestAssured
            .given()
            .header("Authorization", "Bearer ${actors.adminToken}")
            .get("/api/v1/notification-rules/$ruleId")
            .then()
            .statusCode(200)
            .body("id", equalTo(ruleId))
            .body("channelIds[0]", equalTo(channelId))

        RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer ${actors.adminToken}")
            .body(
                mapOf(
                    "name" to "$channelName-updated",
                    "enabled" to true,
                ),
            ).patch("/api/v1/notification-channels/$channelId")
            .then()
            .statusCode(200)
            .body("id", equalTo(channelId))
            .body("enabled", equalTo(true))

        RestAssured
            .given()
            .header("Authorization", "Bearer ${actors.adminToken}")
            .get("/api/v1/notification-channels/$channelId")
            .then()
            .statusCode(200)
            .body("id", equalTo(channelId))
            .body("channelType", equalTo("SLACK"))

        RestAssured
            .given()
            .header("Authorization", "Bearer ${actors.adminToken}")
            .queryParam("size", 100)
            .get("/api/v1/notification-channels")
            .then()
            .statusCode(200)
            .body("totalElements", equalTo(1))
            .body("content[0].id", equalTo(channelId))

        RestAssured
            .given()
            .header("Authorization", "Bearer ${actors.adminToken}")
            .queryParam("size", 100)
            .get("/api/v1/notification-rules")
            .then()
            .statusCode(200)
            .body("totalElements", equalTo(1))
            .body("content[0].id", equalTo(ruleId))

        val guardrailEventTypeKey = randomKey("evt.f7.guardrail")
        val guardrailMetricKey = randomKey("metric.f7.guardrail")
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

        val decision = decideOne(actors.experimenterToken, "", fixture.flagKey)
        ingestEvents(
            token = actors.experimenterToken,
            events = listOf(event(eventTypeKey = guardrailEventTypeKey, decisionId = decision.decisionId)),
        ).then().statusCode(200)
        guardrailCheckScheduler.runGuardrailChecks()
        getExperimentStatus(actors.experimenterToken, fixture.experimentId) shouldBe "PAUSED"

        RestAssured
            .given()
            .header("Authorization", "Bearer ${actors.adminToken}")
            .get("/api/v1/notification-rules/$ruleId")
            .then()
            .statusCode(200)
            .body("id", equalTo(ruleId))

        RestAssured
            .given()
            .header("Authorization", "Bearer ${actors.adminToken}")
            .get("/api/v1/notification-channels/$channelId")
            .then()
            .statusCode(200)
            .body("id", equalTo(channelId))

        val from = Instant.now().minus(Duration.ofDays(1))
        val to = Instant.now().plus(Duration.ofDays(1))
        val content =
            waitForNotifications(
                token = actors.adminToken,
                channelId = channelId,
                triggerEvent = "GUARDRAIL_TRIGGERED",
                from = from,
                to = to,
            )
        content.shouldNotBeEmpty()
        content.forEach { item ->
            item["channelId"] shouldBe channelId
            item["ruleId"] shouldBe ruleId
            item["channelType"] shouldBe "SLACK"
            item["triggerEvent"] shouldBe "GUARDRAIL_TRIGGERED"
            val messageValue = item["message"] as? String
            messageValue shouldNotBe null
            messageValue!!.shouldNotBeBlank()
            item["status"] shouldNotBe null
        }
    }
}
