package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.LearningsApi
import xyz.neruxov.abtest.api.model.CreateLearningRequest
import xyz.neruxov.abtest.api.model.ExperimentOutcome
import xyz.neruxov.abtest.api.model.Learning
import xyz.neruxov.abtest.api.model.LearningPage
import xyz.neruxov.abtest.api.model.SimilarLearning
import xyz.neruxov.abtest.api.model.UpdateLearningRequest
import xyz.neruxov.abtest.service.LearningService
import xyz.neruxov.abtest.util.created
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import xyz.neruxov.abtest.web.security.annotation.IsExperimenterOrAdmin
import java.time.OffsetDateTime
import java.util.UUID

@Component
class LearningsController(
    private val learningService: LearningService,
) : LearningsApi {
    @IsExperimenterOrAdmin
    override fun createLearning(
        createLearningRequest: CreateLearningRequest,
    ): ResponseEntity<Learning> =
        learningService.create(createLearningRequest).created()

    @Authorized
    override fun listLearnings(
        page: Int,
        size: Int,
        q: String?,
        flagKey: String?,
        ownerUserId: UUID?,
        outcome: ExperimentOutcome?,
        primaryMetricKey: String?,
        tag: String?,
        from: OffsetDateTime?,
        to: OffsetDateTime?,
    ): ResponseEntity<LearningPage> =
        learningService
            .list(
                page = page,
                size = size,
                q = q,
                flagKey = flagKey,
                ownerUserId = ownerUserId,
                outcome = outcome,
                primaryMetricKey = primaryMetricKey,
                tag = tag,
                from = from,
                to = to,
            ).ok()

    @Authorized
    override fun getLearning(
        learningId: UUID,
    ): ResponseEntity<Learning> =
        learningService.getById(learningId).ok()

    @Authorized
    override fun findSimilarLearnings(
        experimentId: UUID,
        limit: Int,
    ): ResponseEntity<List<SimilarLearning>> =
        learningService.findSimilar(experimentId, limit).ok()

    @Authorized
    override fun listLearningVersions(
        learningId: UUID,
    ): ResponseEntity<List<Learning>> =
        learningService.listVersions(learningId).ok()

    @IsExperimenterOrAdmin
    override fun updateLearning(
        learningId: UUID,
        updateLearningRequest: UpdateLearningRequest,
    ): ResponseEntity<Learning> =
        learningService.patch(learningId, updateLearningRequest).ok()
}
