package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.ExperimentsApi
import xyz.neruxov.abtest.api.model.CompleteExperimentRequest
import xyz.neruxov.abtest.api.model.CreateExperimentRequest
import xyz.neruxov.abtest.api.model.Experiment
import xyz.neruxov.abtest.api.model.ExperimentPage
import xyz.neruxov.abtest.api.model.ExperimentStatus
import xyz.neruxov.abtest.api.model.GuardrailTrigger
import xyz.neruxov.abtest.api.model.ReviewEntry
import xyz.neruxov.abtest.api.model.ReviewRequest
import xyz.neruxov.abtest.api.model.UpdateExperimentRequest
import xyz.neruxov.abtest.service.ExperimentService
import xyz.neruxov.abtest.util.created
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import xyz.neruxov.abtest.web.security.annotation.IsApproverOrAdmin
import xyz.neruxov.abtest.web.security.annotation.IsExperimenterOrAdmin
import java.util.UUID

@Component
class ExperimentController(
    private val experimentService: ExperimentService,
) : ExperimentsApi {
    @IsExperimenterOrAdmin
    override fun createExperiment(
        createExperimentRequest: CreateExperimentRequest,
    ): ResponseEntity<Experiment> =
        experimentService.create(createExperimentRequest).created()

    @Authorized
    override fun listExperiments(
        page: Int,
        size: Int,
        flagKey: String?,
        status: ExperimentStatus?,
    ): ResponseEntity<ExperimentPage> =
        experimentService
            .list(
                page = page,
                size = size,
                flagKey = flagKey,
                status = status,
            ).ok()

    @Authorized
    override fun getExperiment(
        experimentId: UUID,
    ): ResponseEntity<Experiment> =
        experimentService.getById(experimentId).ok()

    @IsExperimenterOrAdmin
    override fun updateExperiment(
        experimentId: UUID,
        updateExperimentRequest: UpdateExperimentRequest,
    ): ResponseEntity<Experiment> =
        experimentService.patch(experimentId, updateExperimentRequest).ok()

    @Authorized
    override fun listExperimentVersions(
        experimentId: UUID,
    ): ResponseEntity<List<Experiment>> =
        experimentService.listVersions(experimentId).ok()

    @Authorized
    override fun listGuardrailTriggers(
        experimentId: UUID,
    ): ResponseEntity<List<GuardrailTrigger>> =
        experimentService.listGuardrailTriggers(experimentId).ok()

    @IsExperimenterOrAdmin
    override fun submitExperimentForReview(
        experimentId: UUID,
    ): ResponseEntity<Experiment> =
        experimentService.submitForReview(experimentId).ok()

    @IsExperimenterOrAdmin
    override fun startExperiment(
        experimentId: UUID,
    ): ResponseEntity<Experiment> =
        experimentService.start(experimentId).ok()

    @IsExperimenterOrAdmin
    override fun pauseExperiment(
        experimentId: UUID,
    ): ResponseEntity<Experiment> =
        experimentService.pause(experimentId).ok()

    @IsExperimenterOrAdmin
    override fun resumeExperiment(
        experimentId: UUID,
    ): ResponseEntity<Experiment> =
        experimentService.resume(experimentId).ok()

    @IsExperimenterOrAdmin
    override fun completeExperiment(
        experimentId: UUID,
        completeExperimentRequest: CompleteExperimentRequest,
    ): ResponseEntity<Experiment> =
        experimentService.complete(experimentId, completeExperimentRequest).ok()

    @IsExperimenterOrAdmin
    override fun archiveExperiment(
        experimentId: UUID,
    ): ResponseEntity<Experiment> =
        experimentService.archive(experimentId).ok()

    @Authorized
    override fun listExperimentReviews(
        experimentId: UUID,
    ): ResponseEntity<List<ReviewEntry>> =
        experimentService.listReviews(experimentId).ok()

    @IsApproverOrAdmin
    override fun reviewExperiment(
        experimentId: UUID,
        reviewRequest: ReviewRequest,
    ): ResponseEntity<Experiment> =
        experimentService.review(experimentId, reviewRequest).ok()
}
