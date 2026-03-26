package xyz.neruxov.abtest.service

import com.fasterxml.jackson.databind.ObjectMapper
import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.MeterRegistry
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.api.model.DecideRequest
import xyz.neruxov.abtest.api.model.DecideResponse
import xyz.neruxov.abtest.api.model.FlagDecision
import xyz.neruxov.abtest.config.RateLimitProperties
import xyz.neruxov.abtest.data.conflictresolutionaudit.dao.ConflictResolutionAuditEntity.Companion.asEntity
import xyz.neruxov.abtest.data.conflictresolutionaudit.model.ConflictResolutionAuditModel
import xyz.neruxov.abtest.data.conflictresolutionaudit.repository.ConflictResolutionAuditRepository
import xyz.neruxov.abtest.data.decision.repository.DecisionWriteRepository
import xyz.neruxov.abtest.data.decision.repository.DecisionWriteRow
import xyz.neruxov.abtest.data.experiment.enum.ExperimentConflictPolicy
import xyz.neruxov.abtest.data.experiment.model.ExperimentModel
import xyz.neruxov.abtest.data.experiment.model.ExperimentVariantModel
import xyz.neruxov.abtest.data.featureflag.model.FeatureFlagModel
import xyz.neruxov.abtest.data.featureflag.model.deserializeFlagValue
import xyz.neruxov.abtest.data.featureflag.model.serializeFlagValue
import xyz.neruxov.abtest.data.participationpolicy.enum.ParticipationPrioritizationStrategy
import xyz.neruxov.abtest.data.participationpolicy.model.ParticipationPolicyModel
import xyz.neruxov.abtest.data.subjectparticipation.dao.SubjectParticipationEntity.Companion.asEntity
import xyz.neruxov.abtest.data.subjectparticipation.dao.SubjectParticipationEntity.Companion.asModel
import xyz.neruxov.abtest.data.subjectparticipation.dao.SubjectParticipationId
import xyz.neruxov.abtest.data.subjectparticipation.model.SubjectParticipationModel
import xyz.neruxov.abtest.data.subjectparticipation.repository.SubjectParticipationRepository
import xyz.neruxov.abtest.util.TargetingRuleEvaluator
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

@Service
class DecisionService(
    private val decisionCacheService: DecisionCacheService,
    private val decisionWriteRepository: DecisionWriteRepository,
    private val conflictResolutionAuditRepository: ConflictResolutionAuditRepository,
    private val participationPolicyService: ParticipationPolicyService,
    private val subjectParticipationRepository: SubjectParticipationRepository,
    private val objectMapper: ObjectMapper,
    private val rateLimitProperties: RateLimitProperties,
    meterRegistry: MeterRegistry,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    private val decisionsCounter: Counter =
        Counter
            .builder("abtest.decisions")
            .description("Total number of flag decisions made")
            .register(meterRegistry)
    private val defaultDecisionsCounter: Counter =
        Counter
            .builder("abtest.decisions.default")
            .description("Number of default-value decisions made")
            .register(meterRegistry)
    private val experimentDecisionsCounter: Counter =
        Counter
            .builder("abtest.decisions.experiment")
            .description("Number of experiment-variant decisions made")
            .register(meterRegistry)

    @Transactional
    fun decide(
        request: DecideRequest,
    ): DecideResponse {
        val normalizedFlagKeys = validateAndNormalizeFlagKeys(request.flagKeys)
        if (normalizedFlagKeys.size > rateLimitProperties.decideMaxFlags) {
            throw InvalidBodyException(
                "Too many flag keys: ${normalizedFlagKeys.size}, max ${rateLimitProperties.decideMaxFlags}",
            )
        }

        val context =
            buildDecisionContext(
                subjectId = request.subjectId,
                attributes = request.attributes,
                flagKeys = normalizedFlagKeys,
            )
        val requestedFlagKeys = normalizedFlagKeys.distinct()
        val missingFlagKeys = requestedFlagKeys - context.flagsByKey.keys
        if (missingFlagKeys.isNotEmpty()) {
            throw InvalidBodyException(
                "Unknown flag keys: ${missingFlagKeys.sorted().joinToString(",")}",
            )
        }

        val candidates = buildCandidates(normalizedFlagKeys, context)
        val experimentCandidates = candidates.mapNotNull { it.experimentDecision }
        val conflictResolution =
            resolveConflicts(
                subjectId = context.subjectId,
                activeExperimentIds = context.activeExperimentIds,
                experimentCandidates = experimentCandidates,
            )
        persistConflictResolutionAudits(context.subjectId, conflictResolution.audits)

        val conflictingActiveExperimentIds =
            context.activeExperimentIds.intersect(conflictResolution.blockedExperimentIds)
        closeActiveParticipations(
            subjectId = context.subjectId,
            experimentIds = conflictingActiveExperimentIds,
        )

        val effectiveActiveExperimentIds = context.activeExperimentIds - conflictingActiveExperimentIds
        val effectiveContext =
            context.copy(
                activeExperimentIds = effectiveActiveExperimentIds,
                activeParticipationsCount =
                    (context.activeParticipationsCount - conflictingActiveExperimentIds.size)
                        .coerceAtLeast(0),
            )

        val allowedExperimentIds =
            effectiveActiveExperimentIds +
                enforceParticipationPolicy(
                    context = effectiveContext,
                    experimentCandidates =
                        experimentCandidates.filter { it.experimentId in conflictResolution.allowedExperimentIds },
                )

        val attributesPayload =
            context.attributes
                ?.takeIf { it.isNotEmpty() }
                ?.let { attrs -> objectMapper.writeValueAsString(attrs) }
        val pendingDecisions =
            candidates.map { candidate ->
                buildPendingDecision(
                    subjectId = context.subjectId,
                    candidate = candidate,
                    allowedExperimentIds = allowedExperimentIds,
                )
            }
        persistDecisionsBatch(
            subjectId = context.subjectId,
            attributesPayload = attributesPayload,
            rows = pendingDecisions,
        )
        val results = toFlagDecisions(pendingDecisions)

        decisionsCounter.increment(results.size.toDouble())

        logger
            .atDebug()
            .setMessage("decision_batch_resolved")
            .addKeyValue("subject_id", request.subjectId)
            .addKeyValue("requested_flags", normalizedFlagKeys.size)
            .addKeyValue("resolved_flags", results.size)
            .addKeyValue("experiment_candidates", experimentCandidates.size)
            .addKeyValue("allowed_experiments", allowedExperimentIds.size)
            .addKeyValue("blocked_experiments", conflictResolution.blockedExperimentIds.size)
            .addKeyValue("in_cooldown", context.inCooldown)
            .log()

        return DecideResponse(results = results)
    }

    private fun buildDecisionContext(
        subjectId: String,
        attributes: Map<String, Any>?,
        flagKeys: List<String>,
    ): DecideContext {
        val uniqueFlagKeys = flagKeys.toSet()
        val flagsByKey = decisionCacheService.resolveFlagsByKeys(uniqueFlagKeys)
        val experimentsByFlagKey = decisionCacheService.resolveRunningExperimentsByFlagKeys(uniqueFlagKeys)
        val variantsByExperimentId =
            decisionCacheService.resolveVariantsByExperimentIds(
                experimentsByFlagKey.values.mapNotNull { it.id }.toSet(),
            )

        val participationContext = resolveParticipationContext(subjectId)
        return DecideContext(
            subjectId = subjectId,
            attributes = attributes,
            flagsByKey = flagsByKey,
            experimentsByFlagKey = experimentsByFlagKey,
            variantsByExperimentId = variantsByExperimentId,
            policy = participationContext.policy,
            activeParticipationsCount = participationContext.activeParticipationsCount,
            activeExperimentIds = participationContext.activeExperimentIds,
            inCooldown = participationContext.inCooldown,
        )
    }

    private fun buildCandidates(
        flagKeys: List<String>,
        context: DecideContext,
    ): List<CandidateDecision> =
        flagKeys.mapNotNull { flagKey ->
            buildCandidateDecision(flagKey = flagKey, context = context)
        }

    private fun validateAndNormalizeFlagKeys(
        flagKeys: List<String>,
    ): List<String> {
        val rawFlagKeys: List<Any?> = flagKeys
        return rawFlagKeys.mapIndexed { index, rawValue ->
            val value =
                rawValue as? String
                    ?: throw InvalidBodyException(
                        "flagKeys[$index] must be a non-blank string",
                    )
            val normalized = value.trim()
            if (normalized.isEmpty()) {
                throw InvalidBodyException(
                    "flagKeys[$index] must be a non-blank string",
                )
            }

            normalized
        }
    }

    private fun buildPendingDecision(
        subjectId: String,
        candidate: CandidateDecision,
        allowedExperimentIds: Set<UUID>,
    ): PendingDecisionRow {
        val appliedExperimentDecision =
            candidate.experimentDecision
                ?.takeIf { it.experimentId in allowedExperimentIds }

        if (appliedExperimentDecision != null) {
            ensureActiveParticipation(subjectId, appliedExperimentDecision.experimentId)
            experimentDecisionsCounter.increment()
        } else {
            defaultDecisionsCounter.increment()
        }

        val finalDecision = appliedExperimentDecision?.toDecisionValue() ?: candidate.defaultDecision
        return PendingDecisionRow(
            decisionId = UUID.randomUUID(),
            flagKey = candidate.flagKey,
            value = finalDecision.value,
            experimentId = finalDecision.experimentId,
            variantName = finalDecision.variantName,
        )
    }

    private fun resolveParticipationContext(
        subjectId: String,
    ): ParticipationContext {
        val policy = participationPolicyService.resolve()
        val activeParticipations =
            subjectParticipationRepository
                .findAllBySubjectIdAndEndedAtIsNull(subjectId)
                .map { it.asModel() }
        val activeExperimentIds = activeParticipations.map { it.experimentId }.toSet()
        val latestEndedParticipation =
            subjectParticipationRepository
                .findFirstBySubjectIdAndEndedAtIsNotNullOrderByEndedAtDesc(subjectId)
                ?.asModel()
        val inCooldown =
            latestEndedParticipation
                ?.endedAt
                ?.plusSeconds(policy.cooldownSeconds)
                ?.isAfter(Instant.now()) == true

        return ParticipationContext(
            policy = policy,
            activeParticipationsCount = activeParticipations.size,
            activeExperimentIds = activeExperimentIds,
            inCooldown = inCooldown,
        )
    }

    private fun buildCandidateDecision(
        flagKey: String,
        context: DecideContext,
    ): CandidateDecision? {
        val flag = context.flagsByKey[flagKey] ?: return null
        val experiment = context.experimentsByFlagKey[flagKey]
        val variants = experiment?.id?.let { context.variantsByExperimentId[it] }.orEmpty()
        val defaultDecision = DecisionValue(value = flag.defaultValue)
        val experimentDecision =
            makeExperimentDecision(
                context = context,
                flag = flag,
                experiment = experiment,
                variants = variants,
            )

        return CandidateDecision(
            flagKey = flagKey,
            defaultDecision = defaultDecision,
            experimentDecision = experimentDecision,
        )
    }

    private fun makeExperimentDecision(
        context: DecideContext,
        flag: FeatureFlagModel,
        experiment: ExperimentModel?,
        variants: List<ExperimentVariantModel>,
    ): ExperimentDecision? {
        val experimentId = experiment?.id ?: return null
        if (!isExperimentApplicable(context, experiment)) {
            return null
        }

        val variant = pickVariantForSubject(context.subjectId, experimentId, variants) ?: return null
        val parsedValue =
            runCatching {
                deserializeFlagValue(variant.value, flag.valueType)
            }.getOrNull() ?: return null

        return ExperimentDecision(
            value = parsedValue,
            experimentId = experimentId,
            variantName = variant.name,
            experimentCreatedAt = experiment.createdAt,
            conflictDomains = experiment.conflictDomains,
            conflictPolicy = experiment.conflictPolicy,
            conflictPriority = experiment.conflictPriority,
            conflictBid = experiment.conflictBid,
        )
    }

    private fun isExperimentApplicable(
        context: DecideContext,
        experiment: ExperimentModel,
    ): Boolean {
        val experimentId = experiment.id ?: return false
        if (!TargetingRuleEvaluator.matches(experiment.targetingRule, context.attributes)) {
            return false
        }

        val audienceBucket = stableBucket(seed = "audience:${context.subjectId}:$experimentId")
        return audienceBucket < experiment.audiencePercentage
    }

    private fun pickVariantForSubject(
        subjectId: String,
        experimentId: UUID,
        variants: List<ExperimentVariantModel>,
    ): ExperimentVariantModel? {
        if (variants.isEmpty()) {
            return null
        }

        val totalWeight = variants.sumOf { it.weight.coerceAtLeast(0.0) }
        if (totalWeight <= 0.0) {
            return variants.last()
        }

        val variantBucket = stableBucket(seed = "variant:$subjectId:$experimentId")
        return pickByWeight(
            items = variants,
            bucket = variantBucket,
            weightSelector = { it.weight.coerceAtLeast(0.0) / totalWeight },
        )
    }

    private fun resolveConflicts(
        subjectId: String,
        activeExperimentIds: Set<UUID>,
        experimentCandidates: List<ExperimentDecision>,
    ): ConflictResolutionResult {
        if (experimentCandidates.isEmpty()) {
            return ConflictResolutionResult(
                allowedExperimentIds = emptySet(),
                blockedExperimentIds = emptySet(),
                audits = emptyList(),
            )
        }

        val blockedExperimentIds = mutableSetOf<UUID>()
        val audits = mutableListOf<ConflictAuditRecord>()
        val candidatesByDomain = linkedMapOf<String, MutableList<ExperimentDecision>>()

        experimentCandidates.forEach { candidate ->
            candidate.conflictDomains
                .distinct()
                .forEach { domain ->
                    candidatesByDomain.getOrPut(domain) { mutableListOf() }.add(candidate)
                }
        }

        candidatesByDomain.forEach { (domain, domainCandidatesRaw) ->
            val domainCandidates = domainCandidatesRaw.distinctBy { it.experimentId }
            if (domainCandidates.size <= 1) {
                return@forEach
            }
            val activeDomainCandidates =
                domainCandidates.filter { it.experimentId in activeExperimentIds }

            val policy =
                domainCandidates
                    .mapNotNull { it.conflictPolicy }
                    .distinct()
                    .singleOrNull() ?: ExperimentConflictPolicy.MUTUAL_EXCLUSION
            val winnerCandidates =
                if (activeDomainCandidates.isNotEmpty()) {
                    activeDomainCandidates
                } else {
                    domainCandidates
                }

            val winner =
                when (policy) {
                    ExperimentConflictPolicy.MUTUAL_EXCLUSION -> {
                        pickConflictTieBreakWinner(
                            subjectId = subjectId,
                            domain = domain,
                            candidates = winnerCandidates,
                        )
                    }

                    ExperimentConflictPolicy.PRIORITY_TIERS -> {
                        val maxPriority = winnerCandidates.maxOf { it.conflictPriority ?: 0 }
                        val highestPriorityCandidates =
                            winnerCandidates.filter { (it.conflictPriority ?: 0) == maxPriority }
                        pickConflictTieBreakWinner(
                            subjectId = subjectId,
                            domain = domain,
                            candidates = highestPriorityCandidates,
                        )
                    }

                    ExperimentConflictPolicy.BID -> {
                        pickBidWinner(
                            subjectId = subjectId,
                            domain = domain,
                            candidates = winnerCandidates,
                        )
                    }
                }

            val losingExperimentIds =
                domainCandidates
                    .asSequence()
                    .map { it.experimentId }
                    .filter { it != winner.experimentId }
                    .toSet()

            if (losingExperimentIds.isEmpty()) {
                return@forEach
            }

            blockedExperimentIds += losingExperimentIds
            audits +=
                ConflictAuditRecord(
                    conflictDomain = domain,
                    policy = policy,
                    winnerExperimentId = winner.experimentId,
                    losingExperimentIds = losingExperimentIds,
                )
        }

        return ConflictResolutionResult(
            allowedExperimentIds =
                experimentCandidates
                    .map { it.experimentId }
                    .toSet() - blockedExperimentIds,
            blockedExperimentIds = blockedExperimentIds,
            audits = audits,
        )
    }

    private fun pickBidWinner(
        subjectId: String,
        domain: String,
        candidates: List<ExperimentDecision>,
    ): ExperimentDecision {
        val sortedCandidates = candidates.sortedBy { it.experimentId.toString() }
        val totalWeight = sortedCandidates.sumOf { (it.conflictBid ?: 0.0).coerceAtLeast(0.0) }
        if (totalWeight <= 0.0) {
            return pickConflictTieBreakWinner(subjectId, domain, sortedCandidates)
        }

        val bucket = stableBucket(seed = "conflict:bid:$domain:$subjectId")
        return pickByWeight(
            items = sortedCandidates,
            bucket = bucket,
            weightSelector = { candidate ->
                ((candidate.conflictBid ?: 0.0).coerceAtLeast(0.0)) / totalWeight
            },
        )
    }

    private fun pickConflictTieBreakWinner(
        subjectId: String,
        domain: String,
        candidates: List<ExperimentDecision>,
    ): ExperimentDecision =
        candidates.minWithOrNull(
            compareBy<ExperimentDecision> {
                stableBucket(seed = "conflict:tiebreak:$domain:$subjectId:${it.experimentId}")
            }.thenBy { it.experimentId.toString() },
        ) ?: error("Conflict tie-break requested with empty candidate list")

    private fun persistConflictResolutionAudits(
        subjectId: String,
        audits: List<ConflictAuditRecord>,
    ) {
        if (audits.isEmpty()) {
            return
        }

        conflictResolutionAuditRepository.saveAll(
            audits.map { audit ->
                ConflictResolutionAuditModel(
                    subjectId = subjectId,
                    conflictDomain = audit.conflictDomain,
                    policy = audit.policy,
                    winnerExperimentId = audit.winnerExperimentId,
                    losingExperimentIds = audit.losingExperimentIds.sortedBy { it.toString() },
                ).asEntity()
            },
        )
    }

    private fun enforceParticipationPolicy(
        context: DecideContext,
        experimentCandidates: List<ExperimentDecision>,
    ): Set<UUID> {
        val newCandidates =
            experimentCandidates
                .filter { it.experimentId !in context.activeExperimentIds }
                .distinctBy { it.experimentId }

        if (newCandidates.isEmpty()) {
            return emptySet()
        }

        if (context.inCooldown) {
            return emptySet()
        }

        val availableSlots = context.policy.maxConcurrentExperiments - context.activeParticipationsCount
        if (availableSlots <= 0) {
            return emptySet()
        }

        if (newCandidates.size <= availableSlots) {
            return newCandidates.map { it.experimentId }.toSet()
        }

        return selectByPrioritizationStrategy(context.subjectId, context.policy, newCandidates, availableSlots)
    }

    private fun selectByPrioritizationStrategy(
        subjectId: String,
        policy: ParticipationPolicyModel,
        candidates: List<ExperimentDecision>,
        take: Int,
    ): Set<UUID> {
        val sorted =
            when (policy.prioritizationStrategy) {
                ParticipationPrioritizationStrategy.OLDEST -> {
                    candidates
                        .sortedWith(
                            compareBy<ExperimentDecision> { it.experimentCreatedAt }
                                .thenBy { it.experimentId.toString() },
                        )
                }

                ParticipationPrioritizationStrategy.RANDOM -> {
                    candidates
                        .sortedWith(
                            compareBy<ExperimentDecision> {
                                stableBucket("priority:$subjectId:${it.experimentId}")
                            }.thenBy { it.experimentId.toString() },
                        )
                }

                ParticipationPrioritizationStrategy.LEAST_PARTICIPANTS -> {
                    val activeCounts =
                        candidates
                            .map { it.experimentId }
                            .associateWith { experimentId ->
                                subjectParticipationRepository.countByExperimentIdAndEndedAtIsNull(experimentId)
                            }

                    candidates.sortedWith(
                        compareBy<ExperimentDecision> { activeCounts[it.experimentId] ?: Long.MAX_VALUE }
                            .thenBy { it.experimentCreatedAt }
                            .thenBy { it.experimentId.toString() },
                    )
                }
            }

        return sorted.take(take).map { it.experimentId }.toSet()
    }

    private fun ensureActiveParticipation(
        subjectId: String,
        experimentId: UUID,
    ) {
        val id = SubjectParticipationId(subjectId = subjectId, experimentId = experimentId)
        val existing = subjectParticipationRepository.findById(id).orElse(null)

        if (existing == null) {
            subjectParticipationRepository.save(
                SubjectParticipationModel(
                    subjectId = subjectId,
                    experimentId = experimentId,
                    assignedAt = Instant.now(),
                    endedAt = null,
                ).asEntity(),
            )
            return
        }

        if (existing.endedAt != null) {
            subjectParticipationRepository.save(existing.asModel().copy(endedAt = null).asEntity())
        }
    }

    private fun closeActiveParticipations(
        subjectId: String,
        experimentIds: Set<UUID>,
    ) {
        if (experimentIds.isEmpty()) {
            return
        }

        val activeParticipationsToClose =
            subjectParticipationRepository
                .findAllBySubjectIdAndEndedAtIsNull(subjectId)
                .filter { it.experimentId in experimentIds }
        if (activeParticipationsToClose.isEmpty()) {
            return
        }

        val endedAt = Instant.now()
        subjectParticipationRepository.saveAll(
            activeParticipationsToClose.map { participation ->
                participation.asModel().copy(endedAt = endedAt).asEntity()
            },
        )
    }

    private fun persistDecisionsBatch(
        subjectId: String,
        attributesPayload: String?,
        rows: List<PendingDecisionRow>,
    ) {
        if (rows.isEmpty()) {
            return
        }

        val decisionInsertRows =
            rows.map { row ->
                DecisionWriteRow(
                    decisionId = row.decisionId,
                    subjectId = subjectId,
                    flagKey = row.flagKey,
                    value = serializeFlagValue(row.value),
                    experimentId = row.experimentId,
                    variantName = row.variantName,
                    attributesPayload = attributesPayload,
                )
            }
        decisionWriteRepository.insertBatch(decisionInsertRows)
    }

    private fun toFlagDecisions(
        rows: List<PendingDecisionRow>,
    ): List<FlagDecision> =
        rows.map { row ->
            FlagDecision(
                flagKey = row.flagKey,
                value = row.value,
                decisionId = row.decisionId,
                experimentId = row.experimentId,
                variantName = row.variantName,
            )
        }

    private fun stableBucket(
        seed: String,
    ): Double {
        val hash = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(StandardCharsets.UTF_8))
        val raw = ByteBuffer.wrap(hash, 0, 8).long and Long.MAX_VALUE
        return raw.toDouble() / Long.MAX_VALUE.toDouble()
    }

    private fun <T> pickByWeight(
        items: List<T>,
        bucket: Double,
        weightSelector: (T) -> Double,
    ): T {
        var cumulative = 0.0
        for (item in items) {
            cumulative += weightSelector(item)
            if (bucket < cumulative) {
                return item
            }
        }

        return items.last()
    }

    private data class CandidateDecision(
        val flagKey: String,
        val defaultDecision: DecisionValue,
        val experimentDecision: ExperimentDecision?,
    )

    private data class ExperimentDecision(
        val value: Any,
        val experimentId: UUID,
        val variantName: String,
        val experimentCreatedAt: Instant,
        val conflictDomains: List<String>,
        val conflictPolicy: ExperimentConflictPolicy?,
        val conflictPriority: Int?,
        val conflictBid: Double?,
    ) {
        fun toDecisionValue() =
            DecisionValue(
                value = value,
                experimentId = experimentId,
                variantName = variantName,
            )
    }

    private data class DecisionValue(
        val value: Any,
        val experimentId: UUID? = null,
        val variantName: String? = null,
    )

    private data class ParticipationContext(
        val policy: ParticipationPolicyModel,
        val activeParticipationsCount: Int,
        val activeExperimentIds: Set<UUID>,
        val inCooldown: Boolean,
    )

    private data class DecideContext(
        val subjectId: String,
        val attributes: Map<String, Any>?,
        val flagsByKey: Map<String, FeatureFlagModel>,
        val experimentsByFlagKey: Map<String, ExperimentModel>,
        val variantsByExperimentId: Map<UUID, List<ExperimentVariantModel>>,
        val policy: ParticipationPolicyModel,
        val activeParticipationsCount: Int,
        val activeExperimentIds: Set<UUID>,
        val inCooldown: Boolean,
    )

    private data class ConflictResolutionResult(
        val allowedExperimentIds: Set<UUID>,
        val blockedExperimentIds: Set<UUID>,
        val audits: List<ConflictAuditRecord>,
    )

    private data class ConflictAuditRecord(
        val conflictDomain: String,
        val policy: ExperimentConflictPolicy,
        val winnerExperimentId: UUID,
        val losingExperimentIds: Set<UUID>,
    )

    private data class PendingDecisionRow(
        val decisionId: UUID,
        val flagKey: String,
        val value: Any,
        val experimentId: UUID?,
        val variantName: String?,
    )
}
