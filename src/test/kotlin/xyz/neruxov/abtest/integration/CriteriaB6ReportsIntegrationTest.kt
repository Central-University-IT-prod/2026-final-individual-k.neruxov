package xyz.neruxov.abtest.integration

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.restassured.RestAssured
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class CriteriaB6ReportsIntegrationTest : BaseIntegrationTest() {
    @Test
    @DisplayName("[B6-1] Report supports time-window filtering")
    fun reportSupportsTimeWindowFiltering() {
        val actors = createActors()
        val reportEventTypeKey = randomKey("evt.report.window")
        val metricKey = randomKey("metric.report.window")
        createEventType(token = actors.adminToken, key = reportEventTypeKey, requiresExposure = false).then().statusCode(201)
        createMetric(
            token = actors.adminToken,
            key = metricKey,
            eventTypeKey = reportEventTypeKey,
            aggregation = "COUNT",
        ).then().statusCode(201)

        val fixture = createDraftExperiment(actors = actors, metricKeys = listOf(metricKey))
        approveAndStart(actors, fixture.experimentId)

        val decision = decideOne(actors.experimenterToken, "subject-report-window", fixture.flagKey)
        val oldTs = Instant.now().minus(Duration.ofDays(2))
        val newTs = Instant.now().minus(Duration.ofHours(1))
        ingestEvents(
            actors.experimenterToken,
            listOf(
                event(eventTypeKey = reportEventTypeKey, decisionId = decision.decisionId, timestamp = oldTs),
                event(eventTypeKey = reportEventTypeKey, decisionId = decision.decisionId, timestamp = newTs),
            ),
        ).then().statusCode(200)

        val wide =
            getReport(
                actors.experimenterToken,
                fixture.experimentId,
                oldTs.minus(Duration.ofHours(1)),
                Instant.now().plus(Duration.ofHours(1)),
            )
        val narrow =
            getReport(
                actors.experimenterToken,
                fixture.experimentId,
                Instant.now().minus(Duration.ofHours(2)),
                Instant.now().plus(Duration.ofHours(1)),
            )

        metricTotal(wide, metricKey) shouldBe 2.0
        metricTotal(narrow, metricKey) shouldBe 1.0
    }

    @Test
    @DisplayName("[B6-2] Report provides per-variant breakdown")
    fun reportProvidesPerVariantBreakdown() {
        val actors = createActors()
        val exposureEventTypeKey = randomKey("evt.report.variants")
        val metricKey = randomKey("metric.report.variants")
        createEventType(
            token = actors.adminToken,
            key = exposureEventTypeKey,
            eventKind = "EXPOSURE",
            requiresExposure = false,
        ).then().statusCode(201)
        createMetric(
            token = actors.adminToken,
            key = metricKey,
            eventTypeKey = exposureEventTypeKey,
            aggregation = "COUNT",
        ).then().statusCode(201)

        val fixture =
            createDraftExperiment(
                actors = actors,
                metricKeys = listOf(metricKey),
                variants =
                    listOf(
                        variant("control", "exp-control", 0.5, true),
                        variant("treatment", "exp-treatment", 0.5, false),
                    ),
            )
        approveAndStart(actors, fixture.experimentId)

        repeat(80) { i ->
            val decision = decideOne(actors.experimenterToken, "subject-report-variant-$i", fixture.flagKey)
            ingestEvents(
                actors.experimenterToken,
                listOf(event(eventTypeKey = exposureEventTypeKey, decisionId = decision.decisionId)),
            ).then().statusCode(200)
        }

        val report =
            getReport(
                actors.experimenterToken,
                fixture.experimentId,
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(1)),
            )
        val variantReports = extractVariantReports(report)

        val perVariantCount =
            variantReports.associate { variant ->
                val variantName = variant["variantName"] as String

                @Suppress("UNCHECKED_CAST")
                val metrics = variant["metrics"] as? List<Map<String, Any?>> ?: emptyList()
                val metricValue = (metrics.first { it["metricKey"] == metricKey }["value"] as Number).toDouble()
                variantName to metricValue
            }

        val controlCount = perVariantCount.getValue("control")
        val treatmentCount = perVariantCount.getValue("treatment")

        controlCount shouldNotBe 0.0
        treatmentCount shouldNotBe 0.0
        (controlCount + treatmentCount) shouldBe 80.0
        metricTotal(report, metricKey) shouldBe 80.0
    }

    @Test
    @DisplayName("[B6-3] Report includes metrics selected in experiment configuration")
    fun reportIncludesConfiguredMetrics() {
        val actors = createActors()
        val eventA = randomKey("evt.report.metric.a")
        val eventB = randomKey("evt.report.metric.b")
        val metricA = randomKey("metric.report.a")
        val metricB = randomKey("metric.report.b")

        createEventType(token = actors.adminToken, key = eventA, requiresExposure = false).then().statusCode(201)
        createEventType(token = actors.adminToken, key = eventB, requiresExposure = false).then().statusCode(201)
        createMetric(token = actors.adminToken, key = metricA, eventTypeKey = eventA, aggregation = "COUNT").then().statusCode(201)
        createMetric(token = actors.adminToken, key = metricB, eventTypeKey = eventB, aggregation = "COUNT").then().statusCode(201)

        val fixture = createDraftExperiment(actors = actors, metricKeys = listOf(metricA, metricB))
        approveAndStart(actors, fixture.experimentId)

        val decision = decideOne(actors.experimenterToken, "subject-report-metrics", fixture.flagKey)
        ingestEvents(
            actors.experimenterToken,
            listOf(
                event(eventTypeKey = eventA, decisionId = decision.decisionId),
                event(eventTypeKey = eventB, decisionId = decision.decisionId),
            ),
        ).then().statusCode(200)

        val report =
            getReport(
                actors.experimenterToken,
                fixture.experimentId,
                Instant.now().minus(Duration.ofDays(1)),
                Instant.now().plus(Duration.ofDays(1)),
            )
        val metricKeysInReport =
            extractVariantReports(report)
                .flatMap { variant ->
                    @Suppress("UNCHECKED_CAST")
                    val metrics = variant["metrics"] as? List<Map<String, Any?>> ?: emptyList()
                    metrics.map { it["metricKey"] as String }
                }.toSet()
        val overallMetricKeysInReport =
            extractOverallMetrics(report)
                .map { it["metricKey"] as String }
                .toSet()

        val variantReports = extractVariantReports(report)
        variantReports.forEach { variant ->
            @Suppress("UNCHECKED_CAST")
            val metrics = variant["metrics"] as? List<Map<String, Any?>> ?: emptyList()
            metrics.size shouldBe 2
            metrics.map { it["metricKey"] as String }.toSet() shouldBe setOf(metricA, metricB)
        }

        metricTotal(report, metricA) shouldBe 1.0
        metricTotal(report, metricB) shouldBe 1.0
        metricKeysInReport shouldBe setOf(metricA, metricB)
        overallMetricKeysInReport shouldBe setOf(metricA, metricB)
    }

    @Test
    @DisplayName("[B6-4] Completion supports rollout winner, rollback, and no effect outcomes")
    fun completionSupportsAllOutcomes() {
        val actors = createActors()

        run {
            val fixture = createDraftExperiment(actors = actors)
            approveAndStart(actors, fixture.experimentId)
            completeExperiment(
                token = actors.experimenterToken,
                experimentId = fixture.experimentId,
                outcome = "NO_EFFECT",
                comment = "no effect found",
            ).then()
                .statusCode(200)
                .body("status", equalTo("COMPLETED"))
                .body("outcome", equalTo("NO_EFFECT"))
        }

        run {
            val fixture = createDraftExperiment(actors = actors)
            approveAndStart(actors, fixture.experimentId)
            completeExperiment(
                token = actors.experimenterToken,
                experimentId = fixture.experimentId,
                outcome = "ROLLBACK",
                comment = "rollback chosen",
            ).then()
                .statusCode(200)
                .body("status", equalTo("COMPLETED"))
                .body("outcome", equalTo("ROLLBACK"))
        }

        run {
            val fixture =
                createDraftExperiment(
                    actors = actors,
                    variants =
                        listOf(
                            variant("control", "exp-control", 0.5, true),
                            variant("winner", "exp-winner", 0.5, false),
                        ),
                )
            approveAndStart(actors, fixture.experimentId)
            completeExperiment(
                token = actors.experimenterToken,
                experimentId = fixture.experimentId,
                outcome = "ROLLOUT_WINNER",
                comment = "winner chosen",
                winnerVariantName = "winner",
            ).then()
                .statusCode(200)
                .body("status", equalTo("COMPLETED"))
                .body("outcome", equalTo("ROLLOUT_WINNER"))
                .body("winnerVariantName", equalTo("winner"))
        }
    }

    @Test
    @DisplayName("[B6-5] Completion persists decision justification comment")
    fun completionPersistsOutcomeComment() {
        val actors = createActors()
        val fixture = createDraftExperiment(actors = actors)
        approveAndStart(actors, fixture.experimentId)
        val comment = "documented business rationale"

        completeExperiment(
            token = actors.experimenterToken,
            experimentId = fixture.experimentId,
            outcome = "NO_EFFECT",
            comment = comment,
        ).then().statusCode(200)

        RestAssured
            .given()
            .header("Authorization", "Bearer ${actors.experimenterToken}")
            .get("/api/v1/experiments/${fixture.experimentId}")
            .then()
            .statusCode(200)
            .body("outcomeComment", equalTo(comment))
    }
}
