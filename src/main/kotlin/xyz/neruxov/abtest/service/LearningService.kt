package xyz.neruxov.abtest.service

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.api.model.CreateLearningRequest
import xyz.neruxov.abtest.api.model.ExperimentOutcome
import xyz.neruxov.abtest.api.model.Learning
import xyz.neruxov.abtest.api.model.LearningPage
import xyz.neruxov.abtest.api.model.SimilarLearning
import xyz.neruxov.abtest.api.model.UpdateLearningRequest
import xyz.neruxov.abtest.data.experiment.dao.ExperimentEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.dao.ExperimentGuardrailEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.enum.ExperimentStatus
import xyz.neruxov.abtest.data.experiment.enum.toApiOutcome
import xyz.neruxov.abtest.data.experiment.model.toDto
import xyz.neruxov.abtest.data.experiment.repository.ExperimentGuardrailRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentRepository
import xyz.neruxov.abtest.data.experiment.repository.GuardrailTriggerRepository
import xyz.neruxov.abtest.data.learning.dao.LearningEntity
import xyz.neruxov.abtest.data.learning.dao.LearningEntity.Companion.asEntity
import xyz.neruxov.abtest.data.learning.dao.LearningEntity.Companion.asModel
import xyz.neruxov.abtest.data.learning.dao.LearningVersionEntity
import xyz.neruxov.abtest.data.learning.model.LearningModel
import xyz.neruxov.abtest.data.learning.model.toDto
import xyz.neruxov.abtest.data.learning.repository.LearningRepository
import xyz.neruxov.abtest.data.learning.repository.LearningSimilarityFeatureRepository
import xyz.neruxov.abtest.data.learning.repository.LearningVersionRepository
import xyz.neruxov.abtest.util.getRequestUser
import xyz.neruxov.abtest.web.exception.base.ConflictException
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.time.OffsetDateTime
import java.util.UUID

@Service
class LearningService(
    private val learningRepository: LearningRepository,
    private val learningVersionRepository: LearningVersionRepository,
    private val learningSimilarityFeatureRepository: LearningSimilarityFeatureRepository,
    private val experimentRepository: ExperimentRepository,
    private val experimentGuardrailRepository: ExperimentGuardrailRepository,
    private val guardrailTriggerRepository: GuardrailTriggerRepository,
    private val objectMapper: ObjectMapper,
) {
    @Transactional
    fun create(
        request: CreateLearningRequest,
    ): Learning {
        val experiment =
            experimentRepository.findById(request.experimentId).orElseThrow {
                NotFoundException("Experiment not found")
            }

        if (experiment.status != ExperimentStatus.COMPLETED) {
            throw ConflictException("Experiment must be completed")
        }

        if (learningRepository.existsByExperimentId(request.experimentId)) {
            throw ConflictException("Learning for this experiment already exists")
        }

        val currentUser = getRequestUser()
        val normalizedHypothesis = normalizeRequiredText(request.hypothesis, "hypothesis")
        val normalizedNotes = normalizeRequiredText(request.notes, "notes")

        val model =
            LearningModel(
                experimentId = request.experimentId,
                hypothesis = normalizedHypothesis,
                tags = normalizeTags(request.tags),
                reportLink = trimToNull(request.reportLink),
                ticketLink = trimToNull(request.ticketLink),
                notes = normalizedNotes,
                createdById = currentUser.id!!,
                updatedById = currentUser.id,
            )

        val saved =
            try {
                learningRepository.save(model.asEntity())
            } catch (_: DataIntegrityViolationException) {
                throw ConflictException("Learning for this experiment already exists")
            }

        val response = enrichLearningModels(listOf(saved)).first().toDto()
        saveLearningSnapshot(
            learning = response,
            updatedById = currentUser.id,
        )
        return response
    }

    fun list(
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
    ): LearningPage {
        if (from != null && to != null && !from.isBefore(to)) {
            throw InvalidBodyException("from must be before to")
        }

        val learningPage =
            learningRepository.search(
                q = trimToNull(q),
                flagKey = trimToNull(flagKey),
                ownerUserId = ownerUserId,
                outcome = outcome?.value,
                primaryMetricKey = trimToNull(primaryMetricKey),
                tag = trimToNull(tag),
                fromDateTime = from?.toInstant(),
                toDateTime = to?.toInstant(),
                pageable = PageRequest.of(page, size),
            )

        val content =
            enrichLearningModels(learningPage.content)
                .map { it.toDto() }

        return LearningPage(
            content = content,
            page = page,
            propertySize = size,
            totalElements = learningPage.totalElements,
            totalPages = learningPage.totalPages,
            hasNext = learningPage.hasNext(),
        )
    }

    fun getById(
        learningId: UUID,
    ): Learning {
        val learning =
            learningRepository.findById(learningId).orElseThrow {
                NotFoundException("Learning not found")
            }

        return enrichLearningModels(listOf(learning)).first().toDto()
    }

    fun findSimilar(
        experimentId: UUID,
        limit: Int,
    ): List<SimilarLearning> {
        val normalizedLimit = limit.coerceIn(MIN_SIMILAR_LIMIT, MAX_SIMILAR_LIMIT)

        if (!experimentRepository.existsById(experimentId)) {
            throw NotFoundException("Experiment not found")
        }

        val rankedCandidates =
            learningSimilarityFeatureRepository.findSimilarCandidatesForExperiment(
                experimentId = experimentId,
                limit = normalizedLimit,
            )
        if (rankedCandidates.isEmpty()) {
            return emptyList()
        }

        val candidateIds = rankedCandidates.map { it.getLearningId() }.distinct()
        val candidatesById =
            enrichLearningModels(
                learningRepository.findAllById(candidateIds).toList(),
            ).associateBy { it.id!! }

        return rankedCandidates.mapNotNull { candidateRow ->
            val candidate = candidatesById[candidateRow.getLearningId()] ?: return@mapNotNull null
            val candidateOutcome = candidate.outcome ?: return@mapNotNull null

            val matchReasons =
                buildList {
                    if (candidateRow.getSameFlagKey() == true) add("SAME_FLAG_KEY")
                    if (candidateRow.getSamePrimaryMetricKey() == true) add("SAME_PRIMARY_METRIC")
                    if (candidateRow.getHasMetricOverlap() == true) add("SIMILAR_METRICS")
                    if (candidateRow.getHasConflictDomainOverlap() == true) add("SIMILAR_CONFLICT_DOMAINS")
                    if (candidateRow.getHasGuardrailOverlap() == true) add("SIMILAR_GUARDRAILS")
                    if (candidateRow.getSameTargetingRule() == true) add("SAME_TARGETING_RULE")
                    if (candidateRow.getSimilarAudiencePercentage() == true) add("SIMILAR_AUDIENCE_PERCENTAGE")
                    if (candidateRow.getSameVariantCount() == true) add("SIMILAR_VARIANT_STRUCTURE")
                }

            SimilarLearning(
                learningId = candidate.id!!,
                experimentId = candidate.experimentId,
                experimentName = requireNotNull(candidate.experimentName) { "experimentName must be populated" },
                flagKey = requireNotNull(candidate.flagKey) { "flagKey must be populated" },
                outcome = candidateOutcome.toApiOutcome(),
                primaryMetricKey = candidate.primaryMetricKey,
                similarityScore = candidateRow.getSimilarityScore().coerceIn(0.0, 1.0),
                outcomeComment = candidate.outcomeComment,
                primaryMetricValue = null,
                guardrails = candidate.guardrails.map { it.toDto() },
                hadGuardrailTriggers = candidate.hadGuardrailTriggers,
                tags = candidate.tags,
                hypothesis = candidate.hypothesis,
                matchReasons = matchReasons,
            )
        }
    }

    fun listVersions(
        learningId: UUID,
    ): List<Learning> {
        if (!learningRepository.existsById(learningId)) {
            throw NotFoundException("Learning not found")
        }

        val versions =
            learningVersionRepository
                .findAllByLearningIdOrderByVersionDesc(learningId)
                .map { objectMapper.readValue(it.snapshot, Learning::class.java) }
        if (versions.isNotEmpty()) {
            return versions
        }

        return listOf(getById(learningId))
    }

    @Transactional
    fun patch(
        learningId: UUID,
        request: UpdateLearningRequest,
    ): Learning {
        val learning =
            learningRepository.findById(learningId).orElseThrow {
                NotFoundException("Learning not found")
            }

        request.hypothesis?.let { value ->
            val normalizedValue = normalizeRequiredText(value, "hypothesis")
            if (learning.hypothesis != normalizedValue) {
                learning.hypothesis = normalizedValue
            }
        }

        request.tags?.let { value ->
            val normalizedValue = normalizeTags(value)
            if (learning.tags != normalizedValue) {
                learning.tags = normalizedValue
            }
        }

        request.reportLink?.let { value ->
            val normalizedValue = trimToNull(value)
            if (learning.reportLink != normalizedValue) {
                learning.reportLink = normalizedValue
            }
        }

        request.ticketLink?.let { value ->
            val normalizedValue = trimToNull(value)
            if (learning.ticketLink != normalizedValue) {
                learning.ticketLink = normalizedValue
            }
        }

        request.notes?.let { value ->
            val normalizedValue = normalizeRequiredText(value, "notes")
            if (learning.notes != normalizedValue) {
                learning.notes = normalizedValue
            }
        }

        val currentUser = getRequestUser()
        learning.updatedById = currentUser.id!!
        learning.version += 1
        val saved = learningRepository.save(learning)
        val response = enrichLearningModels(listOf(saved)).first().toDto()
        saveLearningSnapshot(
            learning = response,
            updatedById = currentUser.id,
        )
        return response
    }

    private fun enrichLearningModels(
        entities: List<LearningEntity>,
    ): List<LearningModel> {
        if (entities.isEmpty()) {
            return emptyList()
        }

        val experimentIds = entities.map { it.experimentId }.distinct()

        val experimentsById =
            experimentRepository
                .findAllById(experimentIds)
                .map { experiment -> experiment.asModel() }
                .associateBy { it.id!! }

        val missingExperimentId = experimentIds.firstOrNull { it !in experimentsById.keys }
        if (missingExperimentId != null) {
            throw NotFoundException("Experiment not found for learning")
        }

        val guardrailsByExperimentId =
            experimentGuardrailRepository
                .findAllByExperimentIdIn(experimentIds)
                .map { it.asModel() }
                .groupBy { it.experimentId }

        val triggeredExperimentIds =
            guardrailTriggerRepository
                .findAllByExperimentIdIn(experimentIds)
                .map { it.experimentId }
                .toSet()

        return entities.map { entity ->
            entity.asModel(
                experiment = experimentsById[entity.experimentId]!!,
                guardrails = guardrailsByExperimentId[entity.experimentId].orEmpty(),
                hadGuardrailTriggers = entity.experimentId in triggeredExperimentIds,
            )
        }
    }

    private fun normalizeRequiredText(
        value: String,
        fieldName: String,
    ): String {
        val normalizedValue = value.trim()
        if (normalizedValue.isEmpty()) {
            throw InvalidBodyException("$fieldName must not be blank")
        }

        return normalizedValue
    }

    private fun normalizeTags(
        tags: List<String>?,
    ): List<String> {
        if (tags == null) {
            return emptyList()
        }

        val normalizedValues =
            tags.mapIndexed { index, value ->
                val normalizedTag = value.trim()
                if (normalizedTag.isEmpty()) {
                    throw InvalidBodyException("tags[$index] must not be blank")
                }

                normalizedTag
            }

        val hasDuplicates =
            normalizedValues
                .map { it.lowercase() }
                .distinct()
                .size != normalizedValues.size
        if (hasDuplicates) {
            throw InvalidBodyException("tags must be unique")
        }

        return normalizedValues
    }

    private fun trimToNull(
        value: String?,
    ): String? =
        value?.trim()?.takeIf { it.isNotEmpty() }

    private fun saveLearningSnapshot(
        learning: Learning,
        updatedById: UUID,
    ) {
        val snapshot = objectMapper.writeValueAsString(learning)
        learningVersionRepository.save(
            LearningVersionEntity(
                learningId = learning.id,
                updatedById = updatedById,
                version = learning.version,
                snapshot = snapshot,
            ),
        )
    }

    companion object {
        private const val MIN_SIMILAR_LIMIT: Int = 1
        private const val MAX_SIMILAR_LIMIT: Int = 20
    }
}
