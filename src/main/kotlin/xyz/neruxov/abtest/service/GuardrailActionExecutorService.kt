package xyz.neruxov.abtest.service

import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.MeterRegistry
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.data.experiment.dao.ExperimentVariantEntity.Companion.asEntity
import xyz.neruxov.abtest.data.experiment.dao.ExperimentVariantEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.dao.GuardrailTriggerEntity.Companion.asEntity
import xyz.neruxov.abtest.data.experiment.enum.ExperimentStatus
import xyz.neruxov.abtest.data.experiment.enum.GuardrailAction
import xyz.neruxov.abtest.data.experiment.model.GuardrailTriggerModel
import xyz.neruxov.abtest.data.experiment.repository.ExperimentRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentVariantRepository
import xyz.neruxov.abtest.data.experiment.repository.GuardrailTriggerRepository
import xyz.neruxov.abtest.web.exception.base.ConflictException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.time.Instant
import java.util.UUID
import kotlin.math.abs

@Service
class GuardrailActionExecutorService(
    private val experimentRepository: ExperimentRepository,
    private val experimentVariantRepository: ExperimentVariantRepository,
    private val decisionCacheService: DecisionCacheService,
    private val experimentService: ExperimentService,
    private val guardrailTriggerRepository: GuardrailTriggerRepository,
    meterRegistry: MeterRegistry,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    private val pauseActionsCounter: Counter =
        Counter
            .builder("abtest.guardrails.actions.pause")
            .description("Number of PAUSE actions executed by guardrails")
            .register(meterRegistry)
    private val rollbackActionsCounter: Counter =
        Counter
            .builder("abtest.guardrails.actions.rollback")
            .description("Number of ROLLBACK_TO_CONTROL actions executed by guardrails")
            .register(meterRegistry)

    @Transactional
    fun executeViolations(
        experimentId: UUID,
        violations: List<GuardrailViolation>,
        triggeredAt: Instant = Instant.now(),
    ) {
        violations.forEach { violation ->
            executeViolation(
                experimentId = experimentId,
                violation = violation,
                triggeredAt = triggeredAt,
            )
        }
    }

    @Transactional
    fun executeViolation(
        experimentId: UUID,
        violation: GuardrailViolation,
        triggeredAt: Instant = Instant.now(),
    ) {
        val experiment =
            experimentRepository.findByIdForUpdate(experimentId).orElseThrow {
                NotFoundException("Experiment not found")
            }

        if (experiment.status != ExperimentStatus.RUNNING) {
            logger
                .atInfo()
                .setMessage("guardrail_action_skipped")
                .addKeyValue("experiment_id", experimentId)
                .addKeyValue("reason", "experiment_not_running")
                .addKeyValue("current_status", experiment.status.name)
                .log()
            return
        }

        val action = violation.guardrail.action

        try {
            when (action) {
                GuardrailAction.PAUSE -> {
                    experimentService.pause(experimentId)
                    pauseActionsCounter.increment()
                }

                GuardrailAction.ROLLBACK_TO_CONTROL -> {
                    when (
                        rollbackToControlOrPause(
                            experimentId = experimentId,
                            controlWeight = experiment.audiencePercentage,
                        )
                    ) {
                        RollbackExecutionResult.REWEIGHTED_TO_CONTROL_ONLY -> rollbackActionsCounter.increment()
                        RollbackExecutionResult.PAUSED_ALREADY_CONTROL_ONLY -> pauseActionsCounter.increment()
                    }
                }
            }
        } catch (_: ConflictException) {
            logger
                .atInfo()
                .setMessage("guardrail_action_skipped")
                .addKeyValue("experiment_id", experimentId)
                .addKeyValue("reason", "status_transition_conflict")
                .addKeyValue("action", action.name)
                .log()
            return
        }

        guardrailTriggerRepository.save(
            GuardrailTriggerModel(
                experimentId = experimentId,
                metricKey = violation.guardrail.metricKey,
                threshold = violation.guardrail.threshold,
                windowSeconds = violation.guardrail.windowSeconds,
                action = action,
                actualValue = violation.actualValue,
                triggeredAt = triggeredAt,
            ).asEntity(),
        )

        logger
            .atWarn()
            .setMessage("guardrail_action_executed")
            .addKeyValue("experiment_id", experimentId)
            .addKeyValue("action", action.name)
            .addKeyValue("metric_key", violation.guardrail.metricKey)
            .addKeyValue("actual_value", violation.actualValue)
            .addKeyValue("threshold", violation.guardrail.threshold)
            .addKeyValue("window_seconds", violation.guardrail.windowSeconds)
            .addKeyValue("triggered_at", triggeredAt)
            .log()
    }

    private fun rollbackToControlOrPause(
        experimentId: UUID,
        controlWeight: Double,
    ): RollbackExecutionResult {
        val variants =
            experimentVariantRepository
                .findAllByExperimentIdOrderByNameAsc(experimentId)
                .map { it.asModel() }

        if (variants.isEmpty()) {
            throw ConflictException("Experiment has no variants")
        }

        val controlVariants = variants.filter { it.isControl }
        if (controlVariants.size != 1) {
            throw ConflictException("Exactly one control variant is required for rollback")
        }

        val alreadyControlOnly =
            variants.all { variant ->
                if (variant.isControl) {
                    variant.weight.approximatelyEquals(controlWeight)
                } else {
                    variant.weight.approximatelyEquals(0.0)
                }
            }
        if (alreadyControlOnly) {
            experimentService.pause(experimentId)
            return RollbackExecutionResult.PAUSED_ALREADY_CONTROL_ONLY
        }

        val updatedVariants =
            variants.map { variant ->
                variant.copy(weight = if (variant.isControl) controlWeight else 0.0)
            }

        experimentVariantRepository.saveAll(updatedVariants.map { it.asEntity() })
        decisionCacheService.evictAll()
        return RollbackExecutionResult.REWEIGHTED_TO_CONTROL_ONLY
    }

    private fun Double.approximatelyEquals(
        expected: Double,
    ): Boolean =
        abs(this - expected) <= 1e-9

    private enum class RollbackExecutionResult {
        REWEIGHTED_TO_CONTROL_ONLY,
        PAUSED_ALREADY_CONTROL_ONLY,
    }
}
