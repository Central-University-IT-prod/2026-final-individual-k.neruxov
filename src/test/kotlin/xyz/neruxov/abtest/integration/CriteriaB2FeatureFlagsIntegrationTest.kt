package xyz.neruxov.abtest.integration

import io.kotest.matchers.collections.shouldBeIn
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.UUID
import kotlin.math.abs

class CriteriaB2FeatureFlagsIntegrationTest : BaseIntegrationTest() {
    @Test
    @DisplayName("[B2-1] Decide returns default when there is no active experiment")
    fun decideReturnsDefaultWhenNoActiveExperiment() {
        val actors = createActors()
        val flagKey = randomKey("ff.noexp")
        val defaultValue = "fallback"

        createFlag(actors.experimenterToken, flagKey, defaultValue = defaultValue).then().statusCode(201)
        createExperiment(
            token = actors.experimenterToken,
            flagKey = flagKey,
            variants =
                listOf(
                    variant("control", "exp-control", 0.5, true),
                    variant("treatment", "exp-treatment", 0.5, false),
                ),
        ).then().statusCode(201)

        val decision = decideOne(actors.experimenterToken, "subject-no-exp", flagKey)

        decision.value shouldBe defaultValue
        decision.decisionId shouldNotBe null
        decision.experimentId shouldBe null
        decision.variantName shouldBe null
        UUID.fromString(decision.decisionId)
    }

    @Test
    @DisplayName("[B2-2] Decide returns default when targeting does not match")
    fun decideReturnsDefaultWhenTargetingDoesNotMatch() {
        val actors = createActors()
        val defaultValue = "fallback"
        val variantA = "variant-a"
        val variantB = "variant-b"
        val fixture =
            createDraftExperiment(
                actors = actors,
                defaultValue = defaultValue,
                targetingRule = "country == 'US'",
                variants =
                    listOf(
                        variant("A", variantA, 0.5, true),
                        variant("B", variantB, 0.5, false),
                    ),
            )
        approveAndStart(actors, fixture.experimentId)

        val decision =
            decideOne(
                token = actors.experimenterToken,
                subjectId = "subject-outside-targeting",
                flagKey = fixture.flagKey,
                attributes = mapOf("country" to "DE"),
            )

        decision.value shouldBe defaultValue
        decision.experimentId shouldBe null
        decision.variantName shouldBe null
    }

    @Test
    @DisplayName("[B2-3] Decide returns experiment variant when experiment applies")
    fun decideReturnsVariantWhenExperimentApplies() {
        val actors = createActors()
        val defaultValue = "fallback"
        val variantA = "variant-a"
        val variantB = "variant-b"
        val fixture =
            createDraftExperiment(
                actors = actors,
                defaultValue = defaultValue,
                targetingRule = "country == 'US'",
                variants =
                    listOf(
                        variant("A", variantA, 0.5, true),
                        variant("B", variantB, 0.5, false),
                    ),
            )
        approveAndStart(actors, fixture.experimentId)

        val decision =
            decideOne(
                token = actors.experimenterToken,
                subjectId = "subject-inside-targeting",
                flagKey = fixture.flagKey,
                attributes = mapOf("country" to "US"),
            )

        decision.value shouldBeIn setOf(variantA, variantB)
        decision.experimentId shouldBe fixture.experimentId
        decision.variantName shouldBeIn setOf("A", "B")
    }

    @Test
    @DisplayName("[B2-4] Decide is deterministic for same subject and unchanged config")
    fun decideIsDeterministicForSameSubject() {
        val actors = createActors()
        val fixture =
            createDraftExperiment(
                actors = actors,
                defaultValue = "fallback",
                variants =
                    listOf(
                        variant("A", "variant-a", 0.5, true),
                        variant("B", "variant-b", 0.5, false),
                    ),
            )
        approveAndStart(actors, fixture.experimentId)

        val subjectId = "stable-subject"
        val seenValues =
            (1..10)
                .map {
                    decideOne(
                        token = actors.experimenterToken,
                        subjectId = subjectId,
                        flagKey = fixture.flagKey,
                        attributes = mapOf("platform" to "ios"),
                    ).value
                }.toSet()

        seenValues.size shouldBe 1
    }

    @Test
    @DisplayName("[B2-5] Variant distribution follows configured weights")
    fun decideFollowsVariantWeights() {
        val actors = createActors()
        val fixture =
            createDraftExperiment(
                actors = actors,
                defaultValue = "fallback",
                variants =
                    listOf(
                        variant("A", "variant-a", 0.8, true),
                        variant("B", "variant-b", 0.2, false),
                    ),
            )
        approveAndStart(actors, fixture.experimentId)

        val sampleSize = 1000
        var countA = 0
        var countB = 0
        repeat(sampleSize) { idx ->
            val decision = decideOne(actors.experimenterToken, "weight-subject-$idx", fixture.flagKey)
            when (decision.value) {
                "variant-a" -> countA++
                "variant-b" -> countB++
            }
        }

        val ratioA = countA.toDouble() / sampleSize.toDouble()
        val ratioB = countB.toDouble() / sampleSize.toDouble()
        val diffA = abs(ratioA - 0.8)
        val diffB = abs(ratioB - 0.2)
        val tolerance = 0.04

        println(
            "Weight distribution check: ratioA=$ratioA diffA=$diffA expectedA=0.8, " +
                "ratioB=$ratioB diffB=$diffB expectedB=0.2, tolerance=$tolerance",
        )

        countA shouldBeGreaterThan 0
        countB shouldBeGreaterThan 0
        diffA shouldBeLessThanOrEqualTo tolerance
        diffB shouldBeLessThanOrEqualTo tolerance
    }
}
