package xyz.neruxov.abtest.service

import com.fasterxml.jackson.databind.ObjectMapper
import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.MeterRegistry
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.data.decision.repository.DecisionRepository
import xyz.neruxov.abtest.data.experiment.dao.ExperimentEntity
import xyz.neruxov.abtest.data.experiment.dao.ExperimentGuardrailEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.model.ExperimentGuardrailModel
import xyz.neruxov.abtest.data.experiment.repository.ExperimentGuardrailRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentRepository
import xyz.neruxov.abtest.data.metric.dao.MetricEntity.Companion.asModel
import xyz.neruxov.abtest.data.metric.repository.MetricRepository
import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.time.Instant
import java.util.UUID

@Service
class GuardrailCheckService(
    private val experimentRepository: ExperimentRepository,
    private val experimentGuardrailRepository: ExperimentGuardrailRepository,
    private val decisionRepository: DecisionRepository,
    private val metricRepository: MetricRepository,
    private val metricComputationService: MetricComputationService,
    private val notificationService: NotificationService,
    private val objectMapper: ObjectMapper,
    meterRegistry: MeterRegistry,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    private val checksCounter: Counter =
        Counter
            .builder("abtest.guardrails.checks")
            .description("Number of guardrail check executions")
            .register(meterRegistry)
    private val violationsCounter: Counter =
        Counter
            .builder("abtest.guardrails.violations")
            .description("Number of guardrail violations detected")
            .register(meterRegistry)

    fun checkExperiment(
        experimentId: UUID,
        now: Instant = Instant.now(),
    ): List<GuardrailViolation> {
        checksCounter.increment()
        val experiment =
            experimentRepository.findById(experimentId).orElseThrow {
                NotFoundException("Experiment not found")
            }

        val guardrails =
            experimentGuardrailRepository
                .findAllByExperimentIdOrderByIdAsc(experiment.id!!)
                .map { it.asModel() }
        if (guardrails.isEmpty()) {
            return emptyList()
        }

        val eventsByWindow = mutableMapOf<Long, List<ReportEvent>>()

        val violations =
            guardrails.mapNotNull { guardrail ->
                val metric =
                    metricRepository.findByKeyIgnoreCase(guardrail.metricKey)?.asModel()
                        ?: throw NotFoundException("Metric '${guardrail.metricKey}' not found")

                val events =
                    eventsByWindow.getOrPut(guardrail.windowSeconds) {
                        val from = now.minusSeconds(guardrail.windowSeconds)
                        decisionRepository
                            .findExperimentEvents(
                                experimentId = experimentId,
                                from = from,
                                to = now,
                            ).map { event ->
                                ReportEvent(
                                    eventTypeKey = event.getEventTypeKey(),
                                    attributed = event.getAttributed(),
                                    properties = event.getPropertiesJson()?.let(objectMapper::readTree),
                                )
                            }
                    }

                val actualValue =
                    metricComputationService.compute(
                        metric = metric,
                        events = events,
                    )

                if (actualValue > guardrail.threshold) {
                    GuardrailViolation(
                        guardrail = guardrail,
                        actualValue = actualValue,
                    )
                } else {
                    null
                }
            }
        violationsCounter.increment(violations.size.toDouble())
        if (violations.isNotEmpty()) {
            logger
                .atWarn()
                .setMessage("guardrail_violations_detected")
                .addKeyValue("experiment_id", experimentId)
                .addKeyValue("violations_count", violations.size)
                .addKeyValue("checked_at", now)
                .log()
            dispatchGuardrailNotifications(experiment, violations, now)
        }
        return violations
    }

    private fun dispatchGuardrailNotifications(
        experiment: ExperimentEntity,
        violations: List<GuardrailViolation>,
        triggeredAt: Instant,
    ) {
        val experimentId = experiment.id!!
        violations.forEach { violation ->
            notificationService.dispatch(
                triggerEvent = NotificationTriggerEvent.GUARDRAIL_TRIGGERED,
                experimentId = experimentId,
                flagKey = experiment.flagKey,
                ownerUserId = experiment.createdById,
                metricKey = violation.guardrail.metricKey,
                context =
                    mapOf(
                        "experimentName" to experiment.name,
                        "metricKey" to violation.guardrail.metricKey,
                        "actualValue" to violation.actualValue,
                        "threshold" to violation.guardrail.threshold,
                        "windowSeconds" to violation.guardrail.windowSeconds,
                        "status" to "TRIGGERED",
                        "triggeredAt" to triggeredAt.toString(),
                    ),
            )
        }
    }
}

data class GuardrailViolation(
    val guardrail: ExperimentGuardrailModel,
    val actualValue: Double,
)
