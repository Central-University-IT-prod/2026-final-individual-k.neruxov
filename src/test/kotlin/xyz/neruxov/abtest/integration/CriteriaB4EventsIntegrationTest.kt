package xyz.neruxov.abtest.integration

import io.kotest.matchers.shouldBe
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.util.UUID

class CriteriaB4EventsIntegrationTest : BaseIntegrationTest() {
    @Test
    @DisplayName("[B4-1] Event ingest rejects wrong field types")
    fun ingestRejectsWrongFieldTypes() {
        val actors = createActors()
        val flagKey = randomKey("ff.events.type")
        createFlag(actors.experimenterToken, flagKey, defaultValue = "fallback").then().statusCode(201)
        val decision = decideOne(actors.experimenterToken, "event-type-subject", flagKey)

        val eventTypeKey = randomKey("evt.typecheck")
        createEventType(
            token = actors.adminToken,
            key = eventTypeKey,
            requiresExposure = false,
            requiredFields = listOf(mapOf("name" to "latency_ms", "fieldType" to "NUMBER")),
        ).then().statusCode(201)

        val response =
            ingestEvents(
                token = actors.experimenterToken,
                events =
                    listOf(
                        event(
                            eventTypeKey = eventTypeKey,
                            decisionId = decision.decisionId,
                            properties = mapOf("latency_ms" to "very-fast"),
                        ),
                    ),
            )

        response
            .then()
            .statusCode(200)
            .body("accepted", equalTo(0))
            .body("duplicates", equalTo(0))
            .body("rejected", equalTo(1))
    }

    @Test
    @DisplayName("[B4-2] Event ingest rejects missing required fields")
    fun ingestRejectsMissingRequiredFields() {
        val actors = createActors()
        val flagKey = randomKey("ff.events.required")
        createFlag(actors.experimenterToken, flagKey, defaultValue = "fallback").then().statusCode(201)
        val decision = decideOne(actors.experimenterToken, "event-required-subject", flagKey)

        val eventTypeKey = randomKey("evt.required")
        createEventType(
            token = actors.adminToken,
            key = eventTypeKey,
            requiresExposure = false,
            requiredFields = listOf(mapOf("name" to "screen", "fieldType" to "STRING")),
        ).then().statusCode(201)

        val response =
            ingestEvents(
                token = actors.experimenterToken,
                events = listOf(event(eventTypeKey = eventTypeKey, decisionId = decision.decisionId)),
            )

        response
            .then()
            .statusCode(200)
            .body("accepted", equalTo(0))
            .body("duplicates", equalTo(0))
            .body("rejected", equalTo(1))
    }

    @Test
    @DisplayName("[B4-3] Event ingest deduplicates duplicate event_id")
    fun ingestDeduplicatesByEventId() {
        val actors = createActors()
        val flagKey = randomKey("ff.events.dedup")
        createFlag(actors.experimenterToken, flagKey, defaultValue = "fallback").then().statusCode(201)
        val decision = decideOne(actors.experimenterToken, "event-dedup-subject", flagKey)

        val eventTypeKey = randomKey("evt.dedup")
        createEventType(token = actors.adminToken, key = eventTypeKey, requiresExposure = false).then().statusCode(201)

        val eventId = UUID.randomUUID()
        val payload = event(eventId = eventId, eventTypeKey = eventTypeKey, decisionId = decision.decisionId)

        ingestEvents(actors.experimenterToken, listOf(payload))
            .then()
            .statusCode(200)
            .body("accepted", equalTo(1))
            .body("duplicates", equalTo(0))
            .body("rejected", equalTo(0))

        ingestEvents(actors.experimenterToken, listOf(payload))
            .then()
            .statusCode(200)
            .body("accepted", equalTo(0))
            .body("duplicates", equalTo(1))
            .body("rejected", equalTo(0))
    }

    @Test
    @DisplayName("[B4-4] Exposure linked to valid decision_id is attributed in report")
    fun exposureWithValidDecisionIdIsAttributed() {
        val actors = createActors()
        val exposureEventTypeKey = randomKey("evt.exposure")
        val metricKey = randomKey("metric.exposure.count")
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

        val decision = decideOne(actors.experimenterToken, "subject-exposure-linked", fixture.flagKey)
        ingestEvents(
            token = actors.experimenterToken,
            events = listOf(event(eventTypeKey = exposureEventTypeKey, decisionId = decision.decisionId)),
        ).then().statusCode(200)

        val from = Instant.now().minus(Duration.ofDays(1))
        val to = Instant.now().plus(Duration.ofDays(1))
        val report = getReport(actors.experimenterToken, fixture.experimentId, from, to)
        val totalExposure = metricTotal(report, metricKey)

        totalExposure shouldBe 1.0
    }

    @Test
    @DisplayName("[B4-5] Conversion is counted only when matching exposure exists (supports out-of-order)")
    fun conversionCountRequiresExposure() {
        val actors = createActors()
        val exposureEventTypeKey = randomKey("evt.exposure.req")
        val conversionEventTypeKey = randomKey("evt.conversion.req")
        val conversionMetricKey = randomKey("metric.conversion.count")

        createEventType(
            token = actors.adminToken,
            key = exposureEventTypeKey,
            eventKind = "EXPOSURE",
            requiresExposure = false,
        ).then().statusCode(201)
        createEventType(
            token = actors.adminToken,
            key = conversionEventTypeKey,
            eventKind = "BUSINESS",
            requiresExposure = true,
        ).then().statusCode(201)
        createMetric(
            token = actors.adminToken,
            key = conversionMetricKey,
            eventTypeKey = conversionEventTypeKey,
            aggregation = "COUNT",
        ).then().statusCode(201)

        val fixture = createDraftExperiment(actors = actors, metricKeys = listOf(conversionMetricKey))
        approveAndStart(actors, fixture.experimentId)

        val decision = decideOne(actors.experimenterToken, "subject-attribution", fixture.flagKey)
        val now = Instant.now()

        ingestEvents(
            token = actors.experimenterToken,
            events =
                listOf(
                    event(
                        eventTypeKey = conversionEventTypeKey,
                        decisionId = decision.decisionId,
                        timestamp = now,
                    ),
                ),
        ).then().statusCode(200)

        val from = now.minus(Duration.ofDays(1))
        val to = now.plus(Duration.ofDays(1))
        val noExposureReport = getReport(actors.experimenterToken, fixture.experimentId, from, to)
        metricTotal(noExposureReport, conversionMetricKey) shouldBe 0.0

        ingestEvents(
            token = actors.experimenterToken,
            events =
                listOf(
                    event(
                        eventTypeKey = exposureEventTypeKey,
                        decisionId = decision.decisionId,
                        timestamp = now.minusSeconds(30),
                    ),
                ),
        ).then().statusCode(200)

        val attributedReport = getReport(actors.experimenterToken, fixture.experimentId, from, to)
        metricTotal(attributedReport, conversionMetricKey) shouldBe 1.0
    }
}
