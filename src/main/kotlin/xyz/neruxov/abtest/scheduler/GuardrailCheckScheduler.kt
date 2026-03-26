package xyz.neruxov.abtest.scheduler

import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.data.experiment.repository.ExperimentRepository
import xyz.neruxov.abtest.service.GuardrailActionExecutorService
import xyz.neruxov.abtest.service.GuardrailCheckService

@Service
class GuardrailCheckScheduler(
    private val experimentRepository: ExperimentRepository,
    private val guardrailCheckService: GuardrailCheckService,
    private val guardrailActionExecutorService: GuardrailActionExecutorService,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelayString = "\${abtest.guardrails.check-interval-ms:30000}")
    fun runGuardrailChecks() {
        val experimentIdsToCheck =
            experimentRepository
                .findAllRunningWithGuardrails()
                .mapNotNull { it.id }
        if (experimentIdsToCheck.isEmpty()) {
            return
        }

        experimentIdsToCheck.forEach { experimentId ->
            try {
                val violations = guardrailCheckService.checkExperiment(experimentId)
                if (violations.isNotEmpty()) {
                    guardrailActionExecutorService.executeViolations(experimentId, violations)
                }
            } catch (e: Exception) {
                logger
                    .atError()
                    .setCause(e)
                    .setMessage("guardrail_check_failed")
                    .addKeyValue("experiment_id", experimentId)
                    .log()
            }
        }
    }
}
