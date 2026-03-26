package xyz.neruxov.abtest.service

import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.api.model.CompleteExperimentRequest
import xyz.neruxov.abtest.api.model.ConflictPolicy
import xyz.neruxov.abtest.api.model.CreateExperimentRequest
import xyz.neruxov.abtest.api.model.Experiment
import xyz.neruxov.abtest.api.model.ExperimentPage
import xyz.neruxov.abtest.api.model.ExperimentVariant
import xyz.neruxov.abtest.api.model.GuardrailConfig
import xyz.neruxov.abtest.api.model.GuardrailTrigger
import xyz.neruxov.abtest.api.model.ReviewEntry
import xyz.neruxov.abtest.api.model.ReviewRequest
import xyz.neruxov.abtest.api.model.UpdateExperimentRequest
import xyz.neruxov.abtest.data.experiment.dao.ExperimentEntity
import xyz.neruxov.abtest.data.experiment.dao.ExperimentEntity.Companion.asEntity
import xyz.neruxov.abtest.data.experiment.dao.ExperimentEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.dao.ExperimentGuardrailEntity.Companion.asEntity
import xyz.neruxov.abtest.data.experiment.dao.ExperimentGuardrailEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.dao.ExperimentReviewEntity
import xyz.neruxov.abtest.data.experiment.dao.ExperimentVariantEntity.Companion.asEntity
import xyz.neruxov.abtest.data.experiment.dao.ExperimentVariantEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.dao.ExperimentVersionEntity
import xyz.neruxov.abtest.data.experiment.dao.GuardrailTriggerEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.enum.ExperimentConflictPolicy
import xyz.neruxov.abtest.data.experiment.enum.ExperimentOutcome
import xyz.neruxov.abtest.data.experiment.enum.ExperimentStatus
import xyz.neruxov.abtest.data.experiment.enum.ReviewDecision
import xyz.neruxov.abtest.data.experiment.enum.toApiConflictPolicy
import xyz.neruxov.abtest.data.experiment.enum.toApiDecision
import xyz.neruxov.abtest.data.experiment.enum.toInternalAction
import xyz.neruxov.abtest.data.experiment.enum.toInternalConflictPolicy
import xyz.neruxov.abtest.data.experiment.enum.toInternalDecision
import xyz.neruxov.abtest.data.experiment.enum.toInternalOutcome
import xyz.neruxov.abtest.data.experiment.enum.toInternalStatus
import xyz.neruxov.abtest.data.experiment.model.ExperimentGuardrailModel
import xyz.neruxov.abtest.data.experiment.model.ExperimentMetrics
import xyz.neruxov.abtest.data.experiment.model.ExperimentModel
import xyz.neruxov.abtest.data.experiment.model.ExperimentVariantModel
import xyz.neruxov.abtest.data.experiment.model.resolveExperimentMetrics
import xyz.neruxov.abtest.data.experiment.model.toDto
import xyz.neruxov.abtest.data.experiment.repository.ExperimentGuardrailRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentMetricRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentReviewRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentSpecifications
import xyz.neruxov.abtest.data.experiment.repository.ExperimentVariantRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentVersionRepository
import xyz.neruxov.abtest.data.experiment.repository.GuardrailTriggerRepository
import xyz.neruxov.abtest.data.featureflag.enum.FeatureFlagValueType
import xyz.neruxov.abtest.data.featureflag.model.deserializeFlagValue
import xyz.neruxov.abtest.data.featureflag.model.serializeFlagValue
import xyz.neruxov.abtest.data.featureflag.repository.FeatureFlagRepository
import xyz.neruxov.abtest.data.metric.enum.MetricStatus
import xyz.neruxov.abtest.data.metric.repository.MetricRepository
import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import xyz.neruxov.abtest.data.subjectparticipation.repository.SubjectParticipationRepository
import xyz.neruxov.abtest.data.user.enum.UserRole
import xyz.neruxov.abtest.event.ExperimentLifecycleNotificationEvent
import xyz.neruxov.abtest.util.TargetingRuleEvaluator
import xyz.neruxov.abtest.util.getRequestUser
import xyz.neruxov.abtest.web.exception.base.AccessDeniedException
import xyz.neruxov.abtest.web.exception.base.ConflictException
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import xyz.neruxov.abtest.api.model.ExperimentStatus as ApiExperimentStatus

@Service
class ExperimentService(
    private val experimentRepository: ExperimentRepository,
    private val experimentVariantRepository: ExperimentVariantRepository,
    private val experimentGuardrailRepository: ExperimentGuardrailRepository,
    private val experimentMetricRepository: ExperimentMetricRepository,
    private val metricRepository: MetricRepository,
    private val experimentReviewRepository: ExperimentReviewRepository,
    private val experimentVersionRepository: ExperimentVersionRepository,
    private val guardrailTriggerRepository: GuardrailTriggerRepository,
    private val featureFlagRepository: FeatureFlagRepository,
    private val subjectParticipationRepository: SubjectParticipationRepository,
    private val approverGroupService: ApproverGroupService,
    private val decisionCacheService: DecisionCacheService,
    private val applicationEventPublisher: ApplicationEventPublisher,
    private val objectMapper: ObjectMapper,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun create(
        request: CreateExperimentRequest,
    ): Experiment {
        val requestedFlagKey = request.flagKey.trim()
        val flag =
            featureFlagRepository.findByKeyIgnoreCase(requestedFlagKey)
                ?: throw NotFoundException("Feature flag not found")

        if (experimentRepository.existsByFlagKeyIgnoreCaseAndStatusIn(flag.key, ACTIVE_EXPERIMENT_STATUSES)) {
            throw ConflictException("Active experiment already exists for this flag")
        }

        val preparedVariants =
            prepareVariants(
                experimentVariants = request.variants,
                flagValueType = flag.valueType,
                expectedTotalWeight = request.audiencePercentage,
            )
        val preparedMetrics =
            prepareMetrics(
                primaryMetricKey = request.primaryMetricKey,
                metricKeys = request.metricKeys,
            )
        val preparedGuardrails = prepareGuardrails(request.guardrails)
        val preparedTargetingRule = normalizeAndValidateTargetingRule(request.targetingRule)
        validateGuardrailsWithinMetricCatalog(
            guardrails = preparedGuardrails,
            metricSelection = preparedMetrics,
        )
        val preparedConflictConfig =
            prepareConflictConfig(
                conflictDomains = request.conflictDomains,
                conflictPolicy = request.conflictPolicy,
                conflictPriority = request.conflictPriority,
                conflictBid = request.conflictBid,
            )

        try {
            val experiment =
                experimentRepository.save(
                    ExperimentModel(
                        flagKey = flag.key,
                        name = request.name,
                        description = request.description,
                        status = ExperimentStatus.DRAFT,
                        version = 1,
                        audiencePercentage = request.audiencePercentage,
                        targetingRule = preparedTargetingRule,
                        primaryMetricKey = preparedMetrics.primaryMetricKey,
                        metricKeys = preparedMetrics.metricKeys,
                        conflictDomains = preparedConflictConfig.conflictDomains,
                        conflictPolicy = preparedConflictConfig.conflictPolicy,
                        conflictPriority = preparedConflictConfig.conflictPriority,
                        conflictBid = preparedConflictConfig.conflictBid,
                        createdById = getRequestUser().id!!,
                    ).asEntity(),
                )

            val variants =
                experimentVariantRepository
                    .saveAll(
                        preparedVariants.map {
                            it.copy(experimentId = experiment.id!!).asEntity()
                        },
                    ).map { it.asModel() }
            replaceExperimentMetrics(
                experimentId = experiment.id!!,
                metricSelection = preparedMetrics,
            )
            val guardrails =
                experimentGuardrailRepository
                    .saveAll(
                        preparedGuardrails.map {
                            it.copy(experimentId = experiment.id!!).asEntity()
                        },
                    ).map { it.asModel() }
            val response =
                experiment
                    .asModel(
                        primaryMetricKey = preparedMetrics.primaryMetricKey,
                        metricKeys = preparedMetrics.metricKeys,
                    ).toDto(
                        variants =
                            variants.map { model ->
                                model.toDto { payload -> deserializeFlagValue(payload, flag.valueType) }
                            },
                        guardrails = guardrails.map { guardrail -> guardrail.toDto() },
                    )
            saveExperimentSnapshot(response)
            decisionCacheService.evictAll()
            return response
        } catch (_: DataIntegrityViolationException) {
            throw ConflictException("Experiment creation conflict")
        }
    }

    @Transactional
    fun patch(
        experimentId: UUID,
        request: UpdateExperimentRequest,
    ): Experiment {
        val experiment =
            experimentRepository.findByIdForUpdate(experimentId).orElseThrow {
                NotFoundException("Experiment not found")
            }
        requireOwnerOrAdmin(experiment)

        if (experiment.status !in PATCHABLE_STATUSES) {
            throw ConflictException("Experiment is not in patchable status")
        }
        val shouldMoveRejectedToDraft = experiment.status == ExperimentStatus.REJECTED

        val flag =
            featureFlagRepository.findByKeyIgnoreCase(experiment.flagKey)
                ?: throw NotFoundException("Feature flag not found")

        val currentVariants =
            experimentVariantRepository
                .findAllByExperimentIdOrderByNameAsc(experimentId)
                .map { it.asModel() }
        val currentGuardrails =
            experimentGuardrailRepository
                .findAllByExperimentIdOrderByIdAsc(experimentId)
                .map { it.asModel() }
        val currentMetrics = resolveMetricSelection(experiment)
        val finalAudiencePercentage = request.audiencePercentage ?: experiment.audiencePercentage
        val finalTargetingRule =
            if (request.targetingRule != null) {
                normalizeAndValidateTargetingRule(request.targetingRule)
            } else {
                experiment.targetingRule
            }

        val finalVariants =
            if (request.variants != null) {
                prepareVariants(
                    experimentVariants = request.variants,
                    flagValueType = flag.valueType,
                    expectedTotalWeight = finalAudiencePercentage,
                ).map { it.copy(experimentId = experimentId) }
            } else {
                currentVariants
            }
        if (request.variants == null && request.audiencePercentage != null) {
            validateVariantWeightTotal(
                variantWeights = finalVariants.map { it.weight },
                expectedTotalWeight = finalAudiencePercentage,
            )
        }

        val metricsUpdated = request.primaryMetricKey != null || request.metricKeys != null
        val finalMetrics =
            if (metricsUpdated) {
                prepareMetrics(
                    primaryMetricKey = request.primaryMetricKey ?: currentMetrics.primaryMetricKey,
                    metricKeys = request.metricKeys ?: currentMetrics.metricKeys,
                )
            } else {
                currentMetrics
            }

        val finalGuardrails =
            if (request.guardrails != null) {
                prepareGuardrails(request.guardrails)
                    .map { it.copy(experimentId = experimentId) }
            } else {
                currentGuardrails
            }
        validateGuardrailsWithinMetricCatalog(
            guardrails = finalGuardrails,
            metricSelection = finalMetrics,
        )

        experiment.name = request.name ?: experiment.name
        experiment.description = request.description ?: experiment.description
        experiment.audiencePercentage = finalAudiencePercentage
        experiment.targetingRule = finalTargetingRule

        val hasConflictConfigUpdate =
            request.conflictDomains != null ||
                request.conflictPolicy != null ||
                request.conflictPriority != null ||
                request.conflictBid != null

        if (hasConflictConfigUpdate) {
            val current =
                experiment.asModel(
                    primaryMetricKey = currentMetrics.primaryMetricKey,
                    metricKeys = currentMetrics.metricKeys,
                )
            val preparedConflictConfig =
                if (request.conflictDomains != null) {
                    prepareConflictConfig(
                        conflictDomains = request.conflictDomains,
                        conflictPolicy = request.conflictPolicy,
                        conflictPriority = request.conflictPriority,
                        conflictBid = request.conflictBid,
                    )
                } else {
                    prepareConflictConfig(
                        conflictDomains = current.conflictDomains,
                        conflictPolicy = request.conflictPolicy ?: current.conflictPolicy?.toApiConflictPolicy(),
                        conflictPriority = request.conflictPriority ?: current.conflictPriority,
                        conflictBid = request.conflictBid ?: current.conflictBid,
                    )
                }

            experiment.conflictDomainsPayload =
                preparedConflictConfig.conflictDomains
                    .takeIf { it.isNotEmpty() }
                    ?.joinToString(",")
            experiment.conflictPolicy = preparedConflictConfig.conflictPolicy
            experiment.conflictPriority = preparedConflictConfig.conflictPriority
            experiment.conflictBid = preparedConflictConfig.conflictBid
        }
        if (shouldMoveRejectedToDraft) {
            experiment.status = ExperimentStatus.DRAFT
        }

        experiment.version += 1

        val saved = experimentRepository.save(experiment)

        val persistedVariants =
            if (request.variants != null) {
                experimentVariantRepository.deleteAllByExperimentId(experimentId)
                experimentVariantRepository.flush()
                experimentVariantRepository.saveAll(finalVariants.map { it.asEntity() }).map { it.asModel() }
            } else {
                currentVariants
            }
        val persistedGuardrails =
            if (request.guardrails != null) {
                experimentGuardrailRepository.deleteAllByExperimentId(experimentId)
                experimentGuardrailRepository.flush()
                experimentGuardrailRepository.saveAll(finalGuardrails.map { it.asEntity() }).map { it.asModel() }
            } else {
                currentGuardrails
            }
        if (metricsUpdated) {
            replaceExperimentMetrics(
                experimentId = experimentId,
                metricSelection = finalMetrics,
            )
        }

        val response =
            saved
                .asModel(
                    primaryMetricKey = finalMetrics.primaryMetricKey,
                    metricKeys = finalMetrics.metricKeys,
                ).toDto(
                    variants = toApiVariants(persistedVariants, flag.valueType),
                    guardrails = persistedGuardrails.map { guardrail -> guardrail.toDto() },
                )
        saveExperimentSnapshot(response)
        decisionCacheService.evictAll()
        return response
    }

    fun list(
        page: Int,
        size: Int,
        flagKey: String?,
        status: ApiExperimentStatus?,
    ): ExperimentPage {
        val pageable = PageRequest.of(page, size)
        val internalStatus = status?.toInternalStatus()
        val filters =
            ExperimentSpecifications
                .hasFlagKey(flagKey)
                .and(ExperimentSpecifications.hasStatus(internalStatus))

        val experimentsPage = experimentRepository.findAll(filters, pageable)
        val content = mapExperimentDtos(experimentsPage.content)

        return ExperimentPage(
            content = content,
            page = page,
            propertySize = size,
            totalElements = experimentsPage.totalElements,
            totalPages = experimentsPage.totalPages,
            hasNext = experimentsPage.hasNext(),
        )
    }

    fun getById(
        experimentId: UUID,
    ): Experiment {
        val experiment =
            experimentRepository.findById(experimentId).orElseThrow {
                NotFoundException("Experiment not found")
            }

        return buildExperimentDto(experiment)
    }

    fun listVersions(
        experimentId: UUID,
    ): List<Experiment> {
        if (!experimentRepository.existsById(experimentId)) {
            throw NotFoundException("Experiment not found")
        }

        return experimentVersionRepository
            .findAllByExperimentIdOrderByVersionDesc(experimentId)
            .map { objectMapper.readValue(it.snapshot, Experiment::class.java) }
    }

    @Transactional
    fun submitForReview(
        experimentId: UUID,
    ): Experiment =
        transitionFrom(
            experimentId = experimentId,
            fromStatus = ExperimentStatus.DRAFT,
            targetStatus = ExperimentStatus.IN_REVIEW,
            notificationEvent = NotificationTriggerEvent.EXPERIMENT_SUBMITTED_FOR_REVIEW,
        )

    @Transactional
    fun start(
        experimentId: UUID,
    ): Experiment =
        transitionFrom(
            experimentId = experimentId,
            fromStatus = ExperimentStatus.APPROVED,
            targetStatus = ExperimentStatus.RUNNING,
            notificationEvent = NotificationTriggerEvent.EXPERIMENT_STARTED,
        )

    @Transactional
    fun pause(
        experimentId: UUID,
    ): Experiment =
        transitionFrom(
            experimentId = experimentId,
            fromStatus = ExperimentStatus.RUNNING,
            targetStatus = ExperimentStatus.PAUSED,
            notificationEvent = NotificationTriggerEvent.EXPERIMENT_PAUSED,
        )

    @Transactional
    fun resume(
        experimentId: UUID,
    ): Experiment =
        transitionFrom(
            experimentId = experimentId,
            fromStatus = ExperimentStatus.PAUSED,
            targetStatus = ExperimentStatus.RUNNING,
            notificationEvent = NotificationTriggerEvent.EXPERIMENT_RESUMED,
        )

    @Transactional
    fun complete(
        experimentId: UUID,
        request: CompleteExperimentRequest,
    ): Experiment {
        val experiment =
            experimentRepository.findByIdForUpdate(experimentId).orElseThrow {
                NotFoundException("Experiment not found")
            }
        requireOwnerOrAdmin(experiment)

        if (experiment.status !in setOf(ExperimentStatus.RUNNING, ExperimentStatus.PAUSED)) {
            throw ConflictException("Invalid status transition")
        }

        val outcome = request.outcome.toInternalOutcome()
        val winnerVariantName = request.winnerVariantName?.trim()

        if (outcome == ExperimentOutcome.ROLLOUT_WINNER) {
            if (winnerVariantName.isNullOrBlank()) {
                throw InvalidBodyException("winnerVariantName is required for ROLLOUT_WINNER")
            }

            val variantNames =
                experimentVariantRepository
                    .findAllByExperimentIdOrderByNameAsc(experimentId)
                    .map { it.name }
                    .toSet()
            if (winnerVariantName !in variantNames) {
                throw InvalidBodyException("winnerVariantName must reference an existing variant")
            }
        }

        experiment.outcome = outcome
        experiment.outcomeComment = request.comment
        experiment.winnerVariantName = if (outcome == ExperimentOutcome.ROLLOUT_WINNER) winnerVariantName else null

        return transitionExperiment(
            experiment = experiment,
            targetStatus = ExperimentStatus.COMPLETED,
            notificationEvent = NotificationTriggerEvent.EXPERIMENT_COMPLETED,
        )
    }

    @Transactional
    fun archive(
        experimentId: UUID,
    ): Experiment =
        transitionFrom(
            experimentId = experimentId,
            fromStatus = ExperimentStatus.COMPLETED,
            targetStatus = ExperimentStatus.ARCHIVED,
            notificationEvent = NotificationTriggerEvent.EXPERIMENT_ARCHIVED,
        )

    fun listReviews(
        experimentId: UUID,
    ): List<ReviewEntry> {
        if (!experimentRepository.existsById(experimentId)) {
            throw NotFoundException("Experiment not found")
        }

        return experimentReviewRepository.findAllByExperimentIdOrderByCreatedAtAsc(experimentId).map { review ->
            ReviewEntry(
                id = review.id!!,
                experimentId = review.experimentId,
                reviewerId = review.reviewerId,
                decision = review.decision.toApiDecision(),
                createdAt = review.createdAt.atOffset(ZoneOffset.UTC),
                comment = review.comment,
            )
        }
    }

    fun listGuardrailTriggers(
        experimentId: UUID,
    ): List<GuardrailTrigger> {
        if (!experimentRepository.existsById(experimentId)) {
            throw NotFoundException("Experiment not found")
        }

        return guardrailTriggerRepository
            .findAllByExperimentIdOrderByTriggeredAtDesc(experimentId)
            .map { trigger -> trigger.asModel().toDto() }
    }

    @Transactional
    fun review(
        experimentId: UUID,
        request: ReviewRequest,
    ): Experiment {
        val experiment =
            experimentRepository.findByIdForUpdate(experimentId).orElseThrow {
                NotFoundException("Experiment not found")
            }

        if (experiment.status != ExperimentStatus.IN_REVIEW) {
            throw ConflictException("Experiment is not in review status")
        }

        val decision = request.decision.toInternalDecision()
        if (decision in
            setOf(
                ReviewDecision.CHANGES_REQUESTED,
                ReviewDecision.REJECTED,
            ) && request.comment.isNullOrBlank()
        ) {
            throw InvalidBodyException("Comment is required for CHANGES_REQUESTED and REJECTED")
        }

        val reviewer = getRequestUser()
        val reviewerId = reviewer.id!!
        val reviewedVersion = experiment.version
        val approverPolicy = approverGroupService.resolvePolicy(experiment.createdById)

        if (reviewer.role != UserRole.ADMIN) {
            if (reviewer.role != UserRole.APPROVER) {
                throw AccessDeniedException("Only approvers or admins can review experiments")
            }

            if (!approverPolicy.fallback && reviewerId !in approverPolicy.approverIds) {
                throw AccessDeniedException("Reviewer is not allowed for this experiment")
            }
        }

        if (experimentReviewRepository.hasReviewFromReviewerForVersion(
                experimentId = experimentId,
                reviewerId = reviewerId,
                reviewedVersion = reviewedVersion,
            )
        ) {
            throw ConflictException("Reviewer has already reviewed this experiment")
        }

        experimentReviewRepository.save(
            ExperimentReviewEntity(
                experimentId = experimentId,
                reviewerId = reviewerId,
                decision = decision,
                reviewedVersion = reviewedVersion,
                comment = request.comment,
            ),
        )

        when (decision) {
            ReviewDecision.APPROVED -> {
                val approvals =
                    experimentReviewRepository.countDistinctReviewersByDecisionForVersion(
                        experimentId = experimentId,
                        decision = ReviewDecision.APPROVED,
                        reviewedVersion = reviewedVersion,
                    )

                if (approvals >= approverPolicy.minApprovals) {
                    return transitionExperiment(
                        experiment = experiment,
                        targetStatus = ExperimentStatus.APPROVED,
                        notificationEvent = NotificationTriggerEvent.EXPERIMENT_APPROVED,
                    )
                }
            }

            ReviewDecision.CHANGES_REQUESTED -> {
                return transitionExperiment(
                    experiment = experiment,
                    targetStatus = ExperimentStatus.DRAFT,
                    notificationEvent = NotificationTriggerEvent.EXPERIMENT_CHANGES_REQUESTED,
                )
            }

            ReviewDecision.REJECTED -> {
                return transitionExperiment(
                    experiment = experiment,
                    targetStatus = ExperimentStatus.REJECTED,
                    notificationEvent = NotificationTriggerEvent.EXPERIMENT_REJECTED,
                )
            }
        }

        return buildExperimentDto(experiment)
    }

    private fun mapExperimentDtos(
        entities: List<ExperimentEntity>,
    ): List<Experiment> {
        val experimentIds = entities.mapNotNull { it.id }
        val variantsByExperimentId =
            experimentVariantRepository
                .findAllByExperimentIdIn(experimentIds)
                .map { it.asModel() }
                .groupBy { it.experimentId }
        val guardrailsByExperimentId =
            experimentGuardrailRepository
                .findAllByExperimentIdIn(experimentIds)
                .map { it.asModel() }
                .groupBy { it.experimentId }
        val flagTypesByKey =
            featureFlagRepository
                .findAllByKeyIn(entities.map { it.flagKey }.distinct())
                .associate { it.key to it.valueType }

        return entities.map { entity ->
            entity.asModel().toDto(
                variants =
                    toApiVariants(
                        variantsByExperimentId[entity.id].orEmpty(),
                        flagTypesByKey[entity.flagKey]!!,
                    ),
                guardrails = toApiGuardrails(guardrailsByExperimentId[entity.id].orEmpty()),
            )
        }
    }

    private fun buildExperimentDto(
        experimentEntity: ExperimentEntity,
    ): Experiment {
        val experimentId = experimentEntity.id!!
        val variants =
            experimentVariantRepository
                .findAllByExperimentIdOrderByNameAsc(experimentId)
                .map { it.asModel() }
        val guardrails =
            experimentGuardrailRepository
                .findAllByExperimentIdOrderByIdAsc(experimentId)
                .map { it.asModel() }
        val valueType = featureFlagRepository.findByKeyIgnoreCase(experimentEntity.flagKey)?.valueType!!
        return experimentEntity.asModel().toDto(
            variants = toApiVariants(variants, valueType),
            guardrails = toApiGuardrails(guardrails),
        )
    }

    private fun toApiVariants(
        variants: List<ExperimentVariantModel>,
        valueType: FeatureFlagValueType,
    ): List<ExperimentVariant> =
        variants.map { variant ->
            variant.toDto { payload -> deserializeFlagValue(payload, valueType) }
        }

    private fun toApiGuardrails(
        guardrails: List<ExperimentGuardrailModel>,
    ): List<GuardrailConfig> =
        guardrails.map { guardrail -> guardrail.toDto() }

    private fun prepareVariants(
        experimentVariants: List<ExperimentVariant>,
        flagValueType: FeatureFlagValueType,
        expectedTotalWeight: Double,
    ): List<ExperimentVariantModel> {
        if (experimentVariants.isEmpty()) {
            throw InvalidBodyException("At least one variant is required")
        }

        val controlCount = experimentVariants.count { it.isControl }
        if (controlCount != 1) {
            throw InvalidBodyException("Exactly one control variant is required")
        }

        val invalidWeight = experimentVariants.firstOrNull { it.weight !in 0.0..1.0 }
        if (invalidWeight != null) {
            throw InvalidBodyException("Variant weight must be between 0 and 1")
        }

        validateVariantWeightTotal(
            variantWeights = experimentVariants.map { it.weight },
            expectedTotalWeight = expectedTotalWeight,
        )

        return experimentVariants.map { variant ->
            val value =
                variant.value
                    ?: throw InvalidBodyException("Variant value must not be null")
            validateVariantType(value, flagValueType)
            ExperimentVariantModel(
                name = variant.name,
                value = serializeFlagValue(value),
                weight = variant.weight,
                isControl = variant.isControl,
                experimentId = UUID(0, 0),
            )
        }
    }

    private fun validateVariantWeightTotal(
        variantWeights: List<Double>,
        expectedTotalWeight: Double,
    ) {
        val totalWeight =
            variantWeights.fold(BigDecimal.ZERO) { acc, variantWeight ->
                acc + BigDecimal.valueOf(variantWeight)
            }
        if (totalWeight.compareTo(BigDecimal.valueOf(expectedTotalWeight)) != 0) {
            throw InvalidBodyException("Sum of variant weights must equal audiencePercentage")
        }
    }

    private fun normalizeAndValidateTargetingRule(
        targetingRule: String?,
    ): String? {
        val normalized = targetingRule?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        TargetingRuleEvaluator.compile(normalized)
        return normalized
    }

    private fun prepareMetrics(
        primaryMetricKey: String?,
        metricKeys: List<String>?,
    ): ExperimentMetrics {
        val normalizedPrimary = normalizeOptionalMetricKey(primaryMetricKey)
        val normalizedSecondary = normalizeSecondaryMetricKeys(metricKeys)

        val normalizedPrimaryLower = normalizedPrimary?.lowercase()
        val normalizedSecondaryLower = normalizedSecondary.map { metricKey -> metricKey.lowercase() }
        if (normalizedPrimaryLower != null && normalizedPrimaryLower in normalizedSecondaryLower) {
            throw InvalidBodyException("primaryMetricKey must not be present in metricKeys")
        }

        val metricSelection =
            ExperimentMetrics(
                primaryMetricKey = normalizedPrimary,
                metricKeys = normalizedSecondary,
            )
        validateMetricsExistAndActive(metricSelection)
        return metricSelection
    }

    private fun normalizeOptionalMetricKey(
        metricKey: String?,
    ): String? =
        metricKey?.trim()?.takeIf { it.isNotEmpty() }

    private fun normalizeSecondaryMetricKeys(
        metricKeys: List<String>?,
    ): List<String> {
        if (metricKeys == null) {
            return emptyList()
        }

        val normalized =
            metricKeys.mapIndexed { index, value ->
                val normalizedValue = value.trim()
                if (normalizedValue.isEmpty()) {
                    throw InvalidBodyException("metricKeys[$index] must not be blank")
                }
                normalizedValue
            }

        val seen = mutableSetOf<String>()
        normalized.forEachIndexed { index, metricKey ->
            val key = metricKey.lowercase()
            if (!seen.add(key)) {
                throw InvalidBodyException("metricKeys[$index] duplicates metric '$metricKey'")
            }
        }

        return normalized
    }

    private fun validateMetricsExistAndActive(
        metricSelection: ExperimentMetrics,
    ) {
        val requestedByLowerKey =
            metricSelection
                .allMetricKeys()
                .associateBy { key -> key.lowercase() }
        if (requestedByLowerKey.isEmpty()) {
            return
        }

        val metricsByKeyLower =
            metricRepository
                .findAllByKeyLowercaseIn(requestedByLowerKey.keys)
                .associateBy { metric -> metric.key.lowercase() }

        val missingOrArchived =
            requestedByLowerKey.keys.mapNotNull { keyLower ->
                val metric = metricsByKeyLower[keyLower]
                if (metric == null || metric.status != MetricStatus.ACTIVE) {
                    requestedByLowerKey.getValue(keyLower)
                } else {
                    null
                }
            }
        if (missingOrArchived.isNotEmpty()) {
            throw InvalidBodyException(
                "Metrics must reference existing ACTIVE metrics: ${missingOrArchived.joinToString(", ")}",
            )
        }
    }

    private fun replaceExperimentMetrics(
        experimentId: UUID,
        metricSelection: ExperimentMetrics,
    ) {
        experimentMetricRepository.deleteAllByExperimentId(experimentId)
        val rows = metricSelection.toEntities(experimentId)
        if (rows.isNotEmpty()) {
            experimentMetricRepository.saveAll(rows)
        }
    }

    private fun resolveMetricSelection(
        experiment: ExperimentEntity,
    ): ExperimentMetrics =
        resolveExperimentMetrics(experiment.metrics)

    private fun prepareGuardrails(
        guardrails: List<GuardrailConfig>?,
    ): List<ExperimentGuardrailModel> =
        guardrails.orEmpty().map { guardrail ->
            val metricKey = guardrail.metricKey.trim()
            if (metricKey.isEmpty()) {
                throw InvalidBodyException("guardrails.metricKey must not be blank")
            }

            if (!guardrail.threshold.isFinite()) {
                throw InvalidBodyException("guardrails.threshold must be a finite number")
            }

            if (guardrail.windowSeconds <= 0) {
                throw InvalidBodyException("guardrails.windowSeconds must be greater than 0")
            }

            ExperimentGuardrailModel(
                metricKey = metricKey,
                threshold = guardrail.threshold,
                windowSeconds = guardrail.windowSeconds,
                action = guardrail.action.toInternalAction(),
                experimentId = UUID(0, 0),
            )
        }

    private fun validateGuardrailsWithinMetricCatalog(
        guardrails: List<ExperimentGuardrailModel>,
        metricSelection: ExperimentMetrics,
    ) {
        val metricCatalogLower = metricSelection.allMetricKeys().map { metricKey -> metricKey.lowercase() }.toSet()
        val outOfCatalogMetricKeys =
            guardrails
                .asSequence()
                .map { guardrail -> guardrail.metricKey.trim() }
                .distinctBy { metricKey -> metricKey.lowercase() }
                .filter { metricKey -> metricKey.lowercase() !in metricCatalogLower }
                .toList()
        if (outOfCatalogMetricKeys.isNotEmpty()) {
            throw InvalidBodyException(
                "guardrails.metricKey must reference experiment metric catalog: ${outOfCatalogMetricKeys.joinToString(", ")}",
            )
        }
    }

    private fun prepareConflictConfig(
        conflictDomains: List<String>?,
        conflictPolicy: ConflictPolicy?,
        conflictPriority: Int?,
        conflictBid: Double?,
    ): PreparedConflictConfig {
        val normalizedDomains =
            conflictDomains
                .orEmpty()
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()

        if (conflictDomains != null && conflictDomains.any { it.isBlank() }) {
            throw InvalidBodyException("conflictDomains must not contain blank values")
        }

        if (normalizedDomains.isEmpty()) {
            if (conflictPolicy != null || conflictPriority != null || conflictBid != null) {
                throw InvalidBodyException(
                    "conflictPolicy, conflictPriority and conflictBid require non-empty conflictDomains",
                )
            }

            return PreparedConflictConfig(
                conflictDomains = emptyList(),
                conflictPolicy = null,
                conflictPriority = null,
                conflictBid = null,
            )
        }

        val internalPolicy =
            conflictPolicy?.toInternalConflictPolicy()
                ?: throw InvalidBodyException("conflictPolicy is required when conflictDomains is not empty")

        if (conflictPriority != null && conflictPriority < 0) {
            throw InvalidBodyException("conflictPriority must be greater than or equal to 0")
        }

        if (conflictBid != null && (!conflictBid.isFinite() || conflictBid < 0.0)) {
            throw InvalidBodyException("conflictBid must be a finite number greater than or equal to 0")
        }

        when (internalPolicy) {
            ExperimentConflictPolicy.MUTUAL_EXCLUSION -> {
                if (conflictPriority != null || conflictBid != null) {
                    throw InvalidBodyException("MUTUAL_EXCLUSION does not support conflictPriority or conflictBid")
                }
            }

            ExperimentConflictPolicy.PRIORITY_TIERS -> {
                if (conflictPriority == null) {
                    throw InvalidBodyException("conflictPriority is required when conflictPolicy is PRIORITY_TIERS")
                }

                if (conflictBid != null) {
                    throw InvalidBodyException("conflictBid can only be used when conflictPolicy is BID")
                }
            }

            ExperimentConflictPolicy.BID -> {
                if (conflictBid == null) {
                    throw InvalidBodyException("conflictBid is required when conflictPolicy is BID")
                }

                if (conflictBid <= 0.0) {
                    throw InvalidBodyException("conflictBid must be greater than 0 when conflictPolicy is BID")
                }

                if (conflictPriority != null) {
                    throw InvalidBodyException("conflictPriority can only be used when conflictPolicy is PRIORITY_TIERS")
                }
            }
        }

        return PreparedConflictConfig(
            conflictDomains = normalizedDomains,
            conflictPolicy = internalPolicy,
            conflictPriority = conflictPriority,
            conflictBid = conflictBid,
        )
    }

    private fun validateVariantType(
        value: Any,
        valueType: FeatureFlagValueType,
    ) {
        val isValid =
            when (valueType) {
                FeatureFlagValueType.STRING -> value is String
                FeatureFlagValueType.NUMBER -> value is Number
                FeatureFlagValueType.BOOLEAN -> value is Boolean
            }

        if (!isValid) {
            throw InvalidBodyException("Variant value type does not match ${valueType.name}")
        }
    }

    private fun saveExperimentSnapshot(
        experiment: Experiment,
    ) {
        val snapshot = objectMapper.writeValueAsString(experiment)
        experimentVersionRepository.save(
            ExperimentVersionEntity(
                experimentId = experiment.id,
                version = experiment.version,
                status = experiment.status.toInternalStatus(),
                snapshot = snapshot,
            ),
        )
    }

    private fun transitionExperiment(
        experiment: ExperimentEntity,
        targetStatus: ExperimentStatus,
        notificationEvent: NotificationTriggerEvent? = null,
    ): Experiment {
        val previousStatus = experiment.status
        val closeParticipations =
            experiment.status in ACTIVE_EXPERIMENT_STATUSES &&
                targetStatus !in ACTIVE_EXPERIMENT_STATUSES
        experiment.status = targetStatus
        experiment.version += 1
        val saved = experimentRepository.save(experiment)
        decisionCacheService.evictAll()
        if (closeParticipations) {
            closeActiveParticipations(saved.id!!)
        }
        val result = buildExperimentDto(saved)
        saveExperimentSnapshot(result)
        if (notificationEvent != null) {
            applicationEventPublisher.publishEvent(
                ExperimentLifecycleNotificationEvent(
                    triggerEvent = notificationEvent,
                    experimentId = saved.id!!,
                    flagKey = saved.flagKey,
                    ownerUserId = saved.createdById,
                    experimentName = saved.name,
                    status = targetStatus.name,
                ),
            )
        }

        logger
            .atInfo()
            .setMessage("experiment_status_transition")
            .addKeyValue("experiment_id", saved.id)
            .addKeyValue("flag_key", saved.flagKey)
            .addKeyValue("from_status", previousStatus.name)
            .addKeyValue("to_status", targetStatus.name)
            .addKeyValue("version", saved.version)
            .log()
        return result
    }

    private fun closeActiveParticipations(
        experimentId: UUID,
    ) {
        val activeParticipations = subjectParticipationRepository.findAllByExperimentIdAndEndedAtIsNull(experimentId)
        if (activeParticipations.isEmpty()) {
            return
        }

        val endedAt = Instant.now()
        subjectParticipationRepository.saveAll(
            activeParticipations.map { it.copy(endedAt = endedAt) },
        )
    }

    private fun transitionFrom(
        experimentId: UUID,
        fromStatus: ExperimentStatus,
        targetStatus: ExperimentStatus,
        notificationEvent: NotificationTriggerEvent? = null,
    ): Experiment {
        val experiment =
            experimentRepository.findByIdForUpdate(experimentId).orElseThrow {
                NotFoundException("Experiment not found")
            }
        requireOwnerOrAdmin(experiment)

        if (experiment.status != fromStatus) {
            throw ConflictException("Invalid status transition")
        }

        return transitionExperiment(
            experiment = experiment,
            targetStatus = targetStatus,
            notificationEvent = notificationEvent,
        )
    }

    companion object {
        private val ACTIVE_EXPERIMENT_STATUSES =
            setOf(
                ExperimentStatus.RUNNING,
                ExperimentStatus.PAUSED,
            )

        private val PATCHABLE_STATUSES =
            setOf(
                ExperimentStatus.DRAFT,
                ExperimentStatus.REJECTED,
            )
    }

    private fun requireOwnerOrAdmin(
        experiment: ExperimentEntity,
    ) {
        val requestUser = runCatching { getRequestUser() }.getOrNull() ?: return
        if (requestUser.role == UserRole.ADMIN) {
            return
        }

        if (experiment.createdById != requestUser.id) {
            throw AccessDeniedException("Only experiment owner or admin can modify experiment")
        }
    }

    private data class PreparedConflictConfig(
        val conflictDomains: List<String>,
        val conflictPolicy: ExperimentConflictPolicy?,
        val conflictPriority: Int?,
        val conflictBid: Double?,
    )
}
