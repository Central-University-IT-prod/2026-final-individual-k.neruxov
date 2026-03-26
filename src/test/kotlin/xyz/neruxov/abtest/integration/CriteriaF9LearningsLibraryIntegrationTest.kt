package xyz.neruxov.abtest.integration

import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.restassured.RestAssured
import io.restassured.http.ContentType
import org.hamcrest.Matchers.equalTo
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class CriteriaF9LearningsLibraryIntegrationTest : BaseIntegrationTest() {
    @Test
    @DisplayName("[F9-1] Learnings flow: create, search/filter, and version history")
    fun learningsFlowCreateSearchAndAudit() {
        val actors = createActors()
        setApproverGroup(
            token = actors.adminToken,
            experimenterId = actors.experimenterId,
            approverIds = listOf(actors.approverId),
            minApprovals = 1,
        ).then().statusCode(200)

        val flagKey = randomKey("ff.f9.learnings")
        createFlag(actors.experimenterToken, flagKey, defaultValue = "control").then().statusCode(201)

        val exp1Id =
            createExperiment(
                token = actors.experimenterToken,
                flagKey = flagKey,
                name = "f9-exp-1",
                variants =
                    listOf(
                        variant("control", "control", 0.5, true),
                        variant("treatment", "variant-a", 0.5, false),
                    ),
            ).then().statusCode(201).extract().path<String>("id")
        submitForReview(actors.experimenterToken, exp1Id).then().statusCode(200)
        reviewExperiment(actors.approverToken, exp1Id, "APPROVED").then().statusCode(200)
        startExperiment(actors.experimenterToken, exp1Id).then().statusCode(200)
        completeExperiment(
            token = actors.experimenterToken,
            experimentId = exp1Id,
            outcome = "NO_EFFECT",
            comment = "no significant effect",
        ).then().statusCode(200)

        val learning1Id = createLearning(actors.experimenterToken, exp1Id, "checkout hypothesis 1", "note 1", listOf("checkout", "ui"))
        val exp2Id =
            createExperiment(
                token = actors.experimenterToken,
                flagKey = flagKey,
                name = "f9-exp-2",
                variants =
                    listOf(
                        variant("control", "control", 0.5, true),
                        variant("treatment", "variant-b", 0.5, false),
                    ),
            ).then().statusCode(201).extract().path<String>("id")
        submitForReview(actors.experimenterToken, exp2Id).then().statusCode(200)
        reviewExperiment(actors.approverToken, exp2Id, "APPROVED").then().statusCode(200)
        startExperiment(actors.experimenterToken, exp2Id).then().statusCode(200)
        completeExperiment(
            token = actors.experimenterToken,
            experimentId = exp2Id,
            outcome = "NO_EFFECT",
            comment = "no significant effect",
        ).then().statusCode(200)
        val learning2Id = createLearning(actors.experimenterToken, exp2Id, "pricing hypothesis", "note 2", listOf("pricing", "backend"))

        val listResponse =
            RestAssured
                .given()
                .header("Authorization", "Bearer ${actors.experimenterToken}")
                .queryParam("tag", "checkout")
                .queryParam("q", "hypothesis 1")
                .queryParam("flagKey", flagKey)
                .queryParam("outcome", "NO_EFFECT")
                .get("/api/v1/learnings")
                .then()
                .statusCode(200)
                .extract()
                .response()

        @Suppress("UNCHECKED_CAST")
        val content = listResponse.path<List<Map<String, Any?>>>("content")
        val foundIds = content.mapNotNull { it["id"] as? String }.toSet()
        foundIds shouldBe setOf(learning1Id)
        foundIds shouldNotContain learning2Id
        content.first { it["id"] == learning1Id }["flagKey"] shouldBe flagKey
        listResponse.path<Int>("totalElements") shouldBe 1

        RestAssured
            .given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer ${actors.experimenterToken}")
            .body(mapOf("notes" to "updated learning note"))
            .patch("/api/v1/learnings/$learning1Id")
            .then()
            .statusCode(200)
            .body("notes", equalTo("updated learning note"))

        @Suppress("UNCHECKED_CAST")
        val versions =
            RestAssured
                .given()
                .header("Authorization", "Bearer ${actors.experimenterToken}")
                .get("/api/v1/learnings/$learning1Id/versions")
                .then()
                .statusCode(200)
                .extract()
                .path<List<Map<String, Any?>>>("$")

        versions.shouldNotBeEmpty()
        versions.size shouldBe 2
        val latest = versions.first()
        latest["id"] shouldBe learning1Id
        latest["version"] shouldBe 2
        latest["notes"] shouldBe "updated learning note"
        latest["updatedById"] shouldBe actors.experimenterId.toString()
        val initial = versions.last()
        initial["id"] shouldBe learning1Id
        initial["version"] shouldBe 1
        initial["notes"] shouldBe "note 1"
    }

    private fun createLearning(
        token: String,
        experimentId: String,
        hypothesis: String,
        notes: String,
        tags: List<String>,
    ): String {
        val learningId =
            RestAssured
                .given()
                .contentType(ContentType.JSON)
                .header("Authorization", "Bearer $token")
                .body(
                    mapOf(
                        "experimentId" to experimentId,
                        "hypothesis" to hypothesis,
                        "notes" to notes,
                        "tags" to tags,
                        "reportLink" to "/api/v1/experiments/$experimentId/report",
                        "ticketLink" to "https://example.test/ticket/$experimentId",
                    ),
                ).post("/api/v1/learnings")
                .then()
                .statusCode(201)
                .extract()
                .path<String>("id")
        RestAssured
            .given()
            .header(
                "Authorization",
                "Bearer $token",
            ).get("/api/v1/learnings/$learningId")
            .then()
            .statusCode(200)
            .extract()
            .path<String>("experimentId") shouldBe experimentId
        return learningId
    }
}
