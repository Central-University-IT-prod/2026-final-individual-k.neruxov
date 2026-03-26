package xyz.neruxov.abtest.integration

import io.restassured.RestAssured
import io.restassured.http.ContentType
import io.restassured.response.Response
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.PostgreSQLContainer
import xyz.neruxov.abtest.config.SeedAdminProperties
import xyz.neruxov.abtest.data.decision.repository.DecisionRepository
import xyz.neruxov.abtest.data.event.repository.EventRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentRepository
import xyz.neruxov.abtest.data.experiment.repository.GuardrailTriggerRepository
import xyz.neruxov.abtest.data.user.enum.UserRole
import xyz.neruxov.abtest.scheduler.GuardrailCheckScheduler
import xyz.neruxov.abtest.service.AdminSeedService
import xyz.neruxov.abtest.service.GuardrailActionExecutorService
import xyz.neruxov.abtest.service.GuardrailCheckService
import java.time.Duration
import java.time.Instant
import java.util.UUID

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
abstract class BaseIntegrationTest {
    @LocalServerPort
    protected var port: Int = 0

    @Autowired lateinit var jdbcTemplate: JdbcTemplate

    @Autowired lateinit var experimentRepository: ExperimentRepository

    @Autowired lateinit var decisionRepository: DecisionRepository

    @Autowired lateinit var eventRepository: EventRepository

    @Autowired lateinit var guardrailTriggerRepository: GuardrailTriggerRepository

    @Autowired lateinit var guardrailCheckService: GuardrailCheckService

    @Autowired lateinit var guardrailActionExecutorService: GuardrailActionExecutorService

    @Autowired lateinit var guardrailCheckScheduler: GuardrailCheckScheduler

    @Autowired lateinit var adminSeedService: AdminSeedService

    @Autowired lateinit var seedAdminProperties: SeedAdminProperties

    companion object {
        @JvmStatic
        val postgres: PostgreSQLContainer<*> =
            PostgreSQLContainer("postgres:18.1")
                .withDatabaseName("abtest")
                .withUsername("test")
                .withPassword("test")
                .apply { start() }

        @DynamicPropertySource
        @JvmStatic
        fun configureProperties(
            registry: DynamicPropertyRegistry,
        ) {
            registry.add("spring.datasource.url") { postgres.jdbcUrl }
            registry.add("spring.datasource.username") { postgres.username }
            registry.add("spring.datasource.password") { postgres.password }
        }

        const val TEST_PASSWORD = "testpass123"
    }

    @BeforeEach
    fun setUp() {
        require(port > 0) { "Local server port was not assigned: $port" }
        RestAssured.port = port
        RestAssured.baseURI = "http://127.0.0.1"
        cleanDatabase()
        adminSeedService.ensureDefaultAdmin()
    }

    private fun cleanDatabase() {
        jdbcTemplate.execute(
            """
            TRUNCATE TABLE
                conflict_resolution_audits,
                guardrail_triggers,
                event_ingest_batch_stats,
                notifications,
                events,
                decisions,
                subject_participations,
                experiment_reviews,
                experiment_versions,
                experiment_guardrails,
                experiment_variants,
                experiments,
                approver_group_members,
                approver_groups,
                metrics,
                event_type_fields,
                event_types,
                feature_flags,
                participation_policy,
                users
            CASCADE
            """.trimIndent(),
        )
    }

    protected fun registerUser(
        email: String,
        displayName: String = email.substringBefore("@"),
        role: UserRole = UserRole.VIEWER,
        adminToken: String = loginAsSeedAdmin(),
    ): Response =
        RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $adminToken")
            .body(
                mapOf(
                    "email" to email,
                    "password" to TEST_PASSWORD,
                    "displayName" to displayName,
                    "role" to role.name,
                ),
            ).post("/api/v1/users")

    protected fun loginAs(
        email: String,
        password: String = TEST_PASSWORD,
    ): String =
        RestAssured
            .given()
            .contentType(ContentType.JSON)
            .body(mapOf("email" to email, "password" to password))
            .post("/api/v1/sessions")
            .then()
            .statusCode(201)
            .extract()
            .path("accessToken")

    protected fun loginAsSeedAdmin(): String =
        loginAs(seedAdminProperties.email, seedAdminProperties.password)

    protected fun createUserWithRole(
        email: String,
        role: UserRole,
        displayName: String = email.substringBefore("@"),
    ): Pair<UUID, String> {
        val userId =
            registerUser(
                email = email,
                displayName = displayName,
                role = role,
            ).then()
                .statusCode(201)
                .extract()
                .path<String>("id")
        val token = loginAs(email)
        return UUID.fromString(userId) to token
    }

    protected fun createFlag(
        token: String,
        key: String,
        valueType: String = "STRING",
        defaultValue: Any = "default",
        description: String? = null,
    ): Response {
        val body =
            mutableMapOf<String, Any?>(
                "key" to key,
                "valueType" to valueType,
                "defaultValue" to defaultValue,
            )
        if (description != null) body["description"] = description
        return RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $token")
            .body(body)
            .post("/api/v1/feature-flags")
    }

    protected fun createExperiment(
        token: String,
        flagKey: String,
        name: String = "test-experiment",
        audiencePercentage: Double = 1.0,
        variants: List<Map<String, Any>> =
            listOf(
                mapOf("name" to "control", "value" to "default", "weight" to 0.5, "isControl" to true),
                mapOf("name" to "treatment", "value" to "variant", "weight" to 0.5, "isControl" to false),
            ),
        targetingRule: String? = null,
        primaryMetricKey: String? = null,
        metricKeys: List<String>? = null,
        guardrails: List<Map<String, Any>>? = null,
        conflictDomains: List<String>? = null,
        conflictPolicy: String? = null,
        conflictPriority: Int? = null,
        conflictBid: Double? = null,
    ): Response {
        val body =
            mutableMapOf<String, Any?>(
                "flagKey" to flagKey,
                "name" to name,
                "audiencePercentage" to audiencePercentage,
                "variants" to variants,
            )
        if (targetingRule != null) body["targetingRule"] = targetingRule
        if (primaryMetricKey != null) body["primaryMetricKey"] = primaryMetricKey
        if (metricKeys != null) body["metricKeys"] = metricKeys
        if (guardrails != null) body["guardrails"] = guardrails
        if (conflictDomains != null) body["conflictDomains"] = conflictDomains
        if (conflictPolicy != null) body["conflictPolicy"] = conflictPolicy
        if (conflictPriority != null) body["conflictPriority"] = conflictPriority
        if (conflictBid != null) body["conflictBid"] = conflictBid
        return RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $token")
            .body(body)
            .post("/api/v1/experiments")
    }

    protected fun submitForReview(
        token: String,
        experimentId: String,
    ): Response =
        RestAssured
            .given()
            .header("Authorization", "Bearer $token")
            .post("/api/v1/experiments/$experimentId/submit-review")

    protected fun reviewExperiment(
        token: String,
        experimentId: String,
        decision: String,
        comment: String? = null,
    ): Response {
        val body = mutableMapOf<String, Any?>("decision" to decision)
        if (comment != null) body["comment"] = comment
        return RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $token")
            .body(body)
            .post("/api/v1/experiments/$experimentId/reviews")
    }

    protected fun startExperiment(
        token: String,
        experimentId: String,
    ): Response =
        RestAssured
            .given()
            .header("Authorization", "Bearer $token")
            .post("/api/v1/experiments/$experimentId/start")

    protected fun pauseExperiment(
        token: String,
        experimentId: String,
    ): Response =
        RestAssured
            .given()
            .header("Authorization", "Bearer $token")
            .post("/api/v1/experiments/$experimentId/pause")

    protected fun resumeExperiment(
        token: String,
        experimentId: String,
    ): Response =
        RestAssured
            .given()
            .header("Authorization", "Bearer $token")
            .post("/api/v1/experiments/$experimentId/resume")

    protected fun completeExperiment(
        token: String,
        experimentId: String,
        outcome: String,
        comment: String,
        winnerVariantName: String? = null,
    ): Response {
        val body = mutableMapOf<String, Any?>("outcome" to outcome, "comment" to comment)
        if (winnerVariantName != null) body["winnerVariantName"] = winnerVariantName
        return RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $token")
            .body(body)
            .post("/api/v1/experiments/$experimentId/complete")
    }

    protected fun archiveExperiment(
        token: String,
        experimentId: String,
    ): Response =
        RestAssured
            .given()
            .header("Authorization", "Bearer $token")
            .post("/api/v1/experiments/$experimentId/archive")

    protected fun decide(
        token: String,
        subjectId: String,
        flagKeys: List<String>,
        attributes: Map<String, Any>? = null,
    ): Response {
        val body = mutableMapOf<String, Any?>("subjectId" to subjectId, "flagKeys" to flagKeys)
        if (attributes != null) body["attributes"] = attributes
        return RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $token")
            .body(body)
            .post("/api/v1/decide")
    }

    protected fun createEventType(
        token: String,
        key: String,
        name: String = key,
        eventKind: String = "BUSINESS",
        requiresExposure: Boolean = true,
        requiredFields: List<Map<String, String>>? = null,
    ): Response {
        val body =
            mutableMapOf<String, Any?>(
                "key" to key,
                "name" to name,
                "eventKind" to eventKind,
                "requiresExposure" to requiresExposure,
            )
        if (requiredFields != null) body["requiredFields"] = requiredFields
        return RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $token")
            .body(body)
            .post("/api/v1/event-types")
    }

    protected fun createMetric(
        token: String,
        key: String,
        name: String = key,
        aggregation: String = "COUNT",
        eventTypeKey: String,
        aggregationOptions: Map<String, Any>? = null,
    ): Response {
        val body =
            mutableMapOf<String, Any?>(
                "key" to key,
                "name" to name,
                "aggregation" to aggregation,
                "eventTypeKey" to eventTypeKey,
            )
        if (aggregationOptions != null) body["aggregationOptions"] = aggregationOptions
        return RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $token")
            .body(body)
            .post("/api/v1/metrics")
    }

    protected fun ingestEvents(
        token: String,
        events: List<Map<String, Any?>>,
    ): Response =
        RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $token")
            .body(mapOf("events" to events))
            .post("/api/v1/events")

    protected fun approveAndStartExperiment(
        experimenterToken: String,
        approverToken: String,
        experimentId: String,
    ) {
        submitForReview(experimenterToken, experimentId).then().statusCode(200)
        reviewExperiment(approverToken, experimentId, "APPROVED").then().statusCode(200)
        startExperiment(experimenterToken, experimentId).then().statusCode(200)
    }

    protected fun createActors(
        withSecondApprover: Boolean = false,
    ): Actors {
        val (adminId, adminToken) = createUserWithRole(randomEmail("admin"), UserRole.ADMIN)
        val (experimenterId, experimenterToken) = createUserWithRole(randomEmail("exp"), UserRole.EXPERIMENTER)
        val (approverId, approverToken) = createUserWithRole(randomEmail("approver"), UserRole.APPROVER)

        if (!withSecondApprover) {
            return Actors(
                adminId = adminId,
                adminToken = adminToken,
                experimenterId = experimenterId,
                experimenterToken = experimenterToken,
                approverId = approverId,
                approverToken = approverToken,
            )
        }

        val (secondApproverId, secondApproverToken) = createUserWithRole(randomEmail("approver2"), UserRole.APPROVER)
        return Actors(
            adminId = adminId,
            adminToken = adminToken,
            experimenterId = experimenterId,
            experimenterToken = experimenterToken,
            approverId = approverId,
            approverToken = approverToken,
            secondApproverId = secondApproverId,
            secondApproverToken = secondApproverToken,
        )
    }

    protected fun createDraftExperiment(
        actors: Actors,
        defaultValue: String = "default",
        variants: List<Map<String, Any>> =
            listOf(
                variant("control", "exp-control", 0.5, true),
                variant("treatment", "exp-treatment", 0.5, false),
            ),
        targetingRule: String? = null,
        metricKeys: List<String>? = null,
        guardrails: List<Map<String, Any>>? = null,
    ): ExperimentFixture {
        val flagKey = randomKey("ff.criteria")
        createFlag(
            token = actors.experimenterToken,
            key = flagKey,
            defaultValue = defaultValue,
            valueType = "STRING",
        ).then().statusCode(201)

        val experimentId =
            createExperiment(
                token = actors.experimenterToken,
                flagKey = flagKey,
                variants = variants,
                targetingRule = targetingRule,
                metricKeys = metricKeys,
                guardrails = guardrails,
            ).then()
                .statusCode(201)
                .extract()
                .path<String>("id")

        return ExperimentFixture(flagKey = flagKey, experimentId = experimentId)
    }

    protected fun approveAndStart(
        actors: Actors,
        experimentId: String,
    ) {
        setApproverGroup(
            token = actors.adminToken,
            experimenterId = actors.experimenterId,
            approverIds = listOf(actors.approverId),
            minApprovals = 1,
        ).then().statusCode(200)
        submitForReview(actors.experimenterToken, experimentId).then().statusCode(200)
        reviewExperiment(actors.approverToken, experimentId, "APPROVED").then().statusCode(200)
        startExperiment(actors.experimenterToken, experimentId).then().statusCode(200)
    }

    protected fun setApproverGroup(
        token: String,
        experimenterId: UUID,
        approverIds: List<UUID>,
        minApprovals: Int,
    ): Response =
        RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $token")
            .body(
                mapOf(
                    "approverIds" to approverIds.map { it.toString() },
                    "minApprovals" to minApprovals,
                ),
            ).put("/api/v1/approver-groups/$experimenterId")

    protected fun setParticipationPolicy(
        token: String,
        maxConcurrentExperiments: Int,
        cooldownSeconds: Long,
        prioritizationStrategy: String,
    ): Response =
        RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer $token")
            .body(
                mapOf(
                    "maxConcurrentExperiments" to maxConcurrentExperiments,
                    "cooldownSeconds" to cooldownSeconds,
                    "prioritizationStrategy" to prioritizationStrategy,
                ),
            ).put("/api/v1/participation-policy")

    protected fun decideOne(
        token: String,
        subjectId: String,
        flagKey: String,
        attributes: Map<String, Any>? = null,
    ): DecisionResult {
        val decisions = decideMany(token, subjectId, listOf(flagKey), attributes)
        return requireNotNull(decisions[flagKey]) { "No decision returned for flag $flagKey" }
    }

    protected fun decideMany(
        token: String,
        subjectId: String,
        flagKeys: List<String>,
        attributes: Map<String, Any>? = null,
    ): Map<String, DecisionResult> {
        val response = decide(token = token, subjectId = subjectId, flagKeys = flagKeys, attributes = attributes)

        @Suppress("UNCHECKED_CAST")
        val results =
            response
                .then()
                .statusCode(200)
                .extract()
                .path<List<Map<String, Any?>>>("results")
        return results.associate { item ->
            val key = item["flagKey"] as String
            val decisionId = item["decisionId"] as String
            key to
                DecisionResult(
                    value = item["value"],
                    decisionId = decisionId,
                    experimentId = item["experimentId"] as? String,
                    variantName = item["variantName"] as? String,
                )
        }
    }

    protected fun variant(
        name: String,
        value: String,
        weight: Double,
        isControl: Boolean,
    ): Map<String, Any> =
        mapOf(
            "name" to name,
            "value" to value,
            "weight" to weight,
            "isControl" to isControl,
        )

    protected fun event(
        eventId: UUID = UUID.randomUUID(),
        eventTypeKey: String,
        decisionId: String,
        timestamp: Instant = Instant.now(),
        properties: Map<String, Any?> = emptyMap(),
    ): Map<String, Any?> =
        mapOf(
            "eventId" to eventId.toString(),
            "eventTypeKey" to eventTypeKey,
            "decisionId" to decisionId,
            "timestamp" to timestamp.toString(),
            "properties" to properties,
        )

    protected fun getReport(
        token: String,
        experimentId: String,
        from: Instant,
        to: Instant,
    ): Response =
        RestAssured
            .given()
            .header("Authorization", "Bearer $token")
            .queryParam("from", from.toString())
            .queryParam("to", to.toString())
            .get("/api/v1/experiments/$experimentId/report")
            .then()
            .statusCode(200)
            .extract()
            .response()

    protected fun metricTotal(
        reportResponse: Response,
        metricKey: String,
    ): Double {
        val overallMetric =
            extractOverallMetrics(reportResponse)
                .first { it["metricKey"] == metricKey }
        return (overallMetric["value"] as Number).toDouble()
    }

    protected fun waitForMetricAtLeast(
        token: String,
        experimentId: String,
        metricKey: String,
        from: Instant,
        to: Instant,
        minExpected: Double,
        timeout: Duration = Duration.ofSeconds(8),
    ): Double {
        val deadline = System.nanoTime() + timeout.toNanos()
        var lastValue = 0.0
        while (System.nanoTime() < deadline) {
            val report = getReport(token, experimentId, from, to)
            lastValue = metricTotal(report, metricKey)
            if (lastValue >= minExpected) return lastValue
            Thread.sleep(200)
        }
        return lastValue
    }

    protected fun waitForGuardrailTriggers(
        token: String,
        experimentId: String,
        timeout: Duration = Duration.ofSeconds(8),
    ): List<Map<String, Any?>> {
        val deadline = System.nanoTime() + timeout.toNanos()
        while (System.nanoTime() < deadline) {
            @Suppress("UNCHECKED_CAST")
            val triggers =
                RestAssured
                    .given()
                    .header("Authorization", "Bearer $token")
                    .get("/api/v1/experiments/$experimentId/guardrail-triggers")
                    .then()
                    .statusCode(200)
                    .extract()
                    .path<List<Map<String, Any?>>>("$")

            if (triggers.isNotEmpty()) return triggers
            triggerGuardrailCheckIfPossible()
            Thread.sleep(200)
        }
        return emptyList()
    }

    protected fun waitForNotifications(
        token: String,
        channelId: String,
        triggerEvent: String,
        from: Instant,
        to: Instant,
        timeout: Duration = Duration.ofSeconds(8),
    ): List<Map<String, Any?>> {
        val deadline = System.nanoTime() + timeout.toNanos()
        while (System.nanoTime() < deadline) {
            @Suppress("UNCHECKED_CAST")
            val content =
                RestAssured
                    .given()
                    .header("Authorization", "Bearer $token")
                    .queryParam("channelId", channelId)
                    .queryParam("triggerEvent", triggerEvent)
                    .queryParam("from", from.toString())
                    .queryParam("to", to.toString())
                    .get("/api/v1/notifications")
                    .then()
                    .statusCode(200)
                    .extract()
                    .path<List<Map<String, Any?>>>("content")
                    .orEmpty()

            if (content.isNotEmpty()) {
                return content
            }

            Thread.sleep(200)
        }

        return emptyList()
    }

    private fun triggerGuardrailCheckIfPossible() {
        guardrailCheckScheduler.runGuardrailChecks()
    }

    protected fun getExperimentStatus(
        token: String,
        experimentId: String,
    ): String =
        RestAssured
            .given()
            .header("Authorization", "Bearer $token")
            .get("/api/v1/experiments/$experimentId")
            .then()
            .statusCode(200)
            .extract()
            .path("status")

    protected fun extractVariantReports(
        reportResponse: Response,
    ): List<Map<String, Any?>> =
        reportResponse
            .then()
            .statusCode(200)
            .extract()
            .path("variantReports")

    protected fun extractOverallMetrics(
        reportResponse: Response,
    ): List<Map<String, Any?>> =
        reportResponse
            .then()
            .statusCode(200)
            .extract()
            .path("overallMetrics")

    protected fun randomKey(
        prefix: String,
    ): String =
        "$prefix-${UUID.randomUUID()}".lowercase()

    protected fun randomEmail(
        prefix: String,
    ): String =
        "$prefix-${UUID.randomUUID()}@example.test"

    protected data class Actors(
        val adminId: UUID,
        val adminToken: String,
        val experimenterId: UUID,
        val experimenterToken: String,
        val approverId: UUID,
        val approverToken: String,
        val secondApproverId: UUID? = null,
        val secondApproverToken: String? = null,
    )

    protected data class ExperimentFixture(
        val flagKey: String,
        val experimentId: String,
    )

    protected data class DecisionResult(
        val value: Any?,
        val decisionId: String,
        val experimentId: String? = null,
        val variantName: String? = null,
    )
}
