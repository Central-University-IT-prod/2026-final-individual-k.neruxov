package xyz.neruxov.abtest.service

import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.api.model.CreateNotificationRuleRequest
import xyz.neruxov.abtest.api.model.NotificationRule
import xyz.neruxov.abtest.api.model.NotificationRulePage
import xyz.neruxov.abtest.api.model.UpdateNotificationRuleRequest
import xyz.neruxov.abtest.data.experiment.repository.ExperimentRepository
import xyz.neruxov.abtest.data.metric.repository.MetricRepository
import xyz.neruxov.abtest.data.notificationchannel.repository.NotificationChannelRepository
import xyz.neruxov.abtest.data.notificationrule.dao.NotificationRuleEntity
import xyz.neruxov.abtest.data.notificationrule.dao.NotificationRuleEntity.Companion.asEntity
import xyz.neruxov.abtest.data.notificationrule.dao.NotificationRuleEntity.Companion.asModel
import xyz.neruxov.abtest.data.notificationrule.enum.toInternalTriggerEvent
import xyz.neruxov.abtest.data.notificationrule.model.NotificationRuleModel
import xyz.neruxov.abtest.data.notificationrule.model.toDto
import xyz.neruxov.abtest.data.notificationrule.repository.NotificationRuleRepository
import xyz.neruxov.abtest.data.user.enum.UserRole
import xyz.neruxov.abtest.util.getRequestUser
import xyz.neruxov.abtest.web.exception.base.AccessDeniedException
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.util.UUID
import xyz.neruxov.abtest.api.model.NotificationTriggerEvent as ApiNotificationTriggerEvent

@Service
class NotificationRuleService(
    private val notificationRuleRepository: NotificationRuleRepository,
    private val notificationChannelRepository: NotificationChannelRepository,
    private val experimentRepository: ExperimentRepository,
    private val metricRepository: MetricRepository,
) {
    @Transactional
    fun create(
        request: CreateNotificationRuleRequest,
    ): NotificationRule {
        val name = validateAndNormalizeName(request.name)
        val triggerEvents = validateAndMapTriggerEvents(request.triggerEvents)
        val channelIds = validateChannelIds(request.channelIds)
        val metricKeys = validateAndNormalizeMetricKeys(request.metricKeys)
        val experimentId = request.experimentId
        val messageTemplate = validateAndNormalizeMessageTemplate(request.messageTemplate)

        validateExperimentExists(experimentId)
        validateChannelsExist(channelIds)
        validateMetricsExist(metricKeys)
        val ownerUserId =
            resolveManagedOwnerUserId(
                experimentId = experimentId,
                requestedOwnerUserId = request.ownerUserId,
                existingOwnerUserId = null,
            )

        val entity =
            NotificationRuleModel(
                name = name,
                triggerEvents = triggerEvents,
                channelIds = channelIds,
                enabled = true,
                experimentId = experimentId,
                flagKey = trimToNull(request.flagKey),
                ownerUserId = ownerUserId,
                metricKeys = metricKeys,
                rateLimitSeconds = request.rateLimitSeconds ?: 0,
                groupingWindowSeconds = request.groupingWindowSeconds ?: 0,
                messageTemplate = messageTemplate,
            ).asEntity()

        return notificationRuleRepository.save(entity).asModel().toDto()
    }

    fun list(
        page: Int,
        size: Int,
        enabled: Boolean?,
    ): NotificationRulePage {
        val pageable = PageRequest.of(page, size)
        val rulesPage =
            enabled?.let {
                notificationRuleRepository.findAllByEnabled(it, pageable)
            } ?: notificationRuleRepository.findAll(pageable)

        return NotificationRulePage(
            content = rulesPage.content.map { it.asModel().toDto() },
            page = page,
            propertySize = size,
            totalElements = rulesPage.totalElements,
            totalPages = rulesPage.totalPages,
            hasNext = rulesPage.hasNext(),
        )
    }

    fun getById(
        ruleId: UUID,
    ): NotificationRule =
        findById(ruleId).asModel().toDto()

    @Transactional
    fun update(
        ruleId: UUID,
        request: UpdateNotificationRuleRequest,
    ): NotificationRule {
        val existing = findById(ruleId).asModel()

        val updatedTriggerEvents =
            request.triggerEvents?.let {
                validateAndMapTriggerEvents(it)
            } ?: existing.triggerEvents
        val updatedChannelIds =
            request.channelIds?.let {
                validateChannelIds(it)
            } ?: existing.channelIds
        val updatedMetricKeys =
            request.metricKeys?.let(::validateAndNormalizeMetricKeys) ?: existing.metricKeys
        val updatedExperimentId = request.experimentId ?: existing.experimentId

        validateExperimentExists(updatedExperimentId)
        validateChannelsExist(updatedChannelIds)
        validateMetricsExist(updatedMetricKeys)
        val ownerUserId =
            resolveManagedOwnerUserId(
                experimentId = updatedExperimentId,
                requestedOwnerUserId = request.ownerUserId,
                existingOwnerUserId = existing.ownerUserId,
            )

        val updated =
            existing.copy(
                name = request.name?.let(::validateAndNormalizeName) ?: existing.name,
                triggerEvents = updatedTriggerEvents,
                channelIds = updatedChannelIds,
                enabled = request.enabled ?: existing.enabled,
                experimentId = updatedExperimentId,
                flagKey =
                    if (request.flagKey != null) {
                        trimToNull(request.flagKey)
                    } else {
                        existing.flagKey
                    },
                ownerUserId = ownerUserId,
                metricKeys = updatedMetricKeys,
                rateLimitSeconds = request.rateLimitSeconds ?: existing.rateLimitSeconds,
                groupingWindowSeconds = request.groupingWindowSeconds ?: existing.groupingWindowSeconds,
                messageTemplate =
                    if (request.messageTemplate != null) {
                        validateAndNormalizeMessageTemplate(request.messageTemplate)
                    } else {
                        existing.messageTemplate
                    },
            )

        return notificationRuleRepository.save(updated.asEntity()).asModel().toDto()
    }

    @Transactional
    fun delete(
        ruleId: UUID,
    ) {
        val existing = findById(ruleId).asModel()
        resolveManagedOwnerUserId(
            experimentId = existing.experimentId,
            requestedOwnerUserId = existing.ownerUserId,
            existingOwnerUserId = existing.ownerUserId,
        )
        notificationRuleRepository.deleteById(ruleId)
    }

    private fun findById(
        ruleId: UUID,
    ): NotificationRuleEntity =
        notificationRuleRepository.findById(ruleId).orElseThrow { NotFoundException("Notification rule not found") }

    private fun validateAndNormalizeName(
        rawName: String,
    ): String {
        val name = rawName.trim()
        if (name.isEmpty()) {
            throw InvalidBodyException("name must not be blank")
        }

        return name
    }

    private fun validateAndMapTriggerEvents(
        triggerEvents: List<ApiNotificationTriggerEvent>,
    ) =
        triggerEvents
            .also {
                if (it.isEmpty()) {
                    throw InvalidBodyException("triggerEvents must not be empty")
                }
            }.map { it.toInternalTriggerEvent() }
            .also { ensureUnique(it, "triggerEvents") }

    private fun validateChannelIds(
        channelIds: List<UUID>,
    ) =
        channelIds
            .also {
                if (it.isEmpty()) {
                    throw InvalidBodyException("channelIds must not be empty")
                }
            }.also { ensureUnique(it, "channelIds") }

    private fun validateAndNormalizeMetricKeys(
        metricKeys: List<String>?,
    ): List<String> {
        if (metricKeys == null) {
            return emptyList()
        }

        val normalized =
            metricKeys.mapIndexed { index, value ->
                val trimmed = value.trim()
                if (trimmed.isEmpty()) {
                    throw InvalidBodyException("metricKeys[$index] must not be blank")
                }

                trimmed
            }
        ensureUnique(normalized, "metricKeys")
        return normalized
    }

    private fun trimToNull(
        value: String?,
    ): String? =
        value?.trim()?.takeIf { it.isNotEmpty() }

    private fun validateAndNormalizeMessageTemplate(
        rawTemplate: String?,
    ): String? {
        val normalized = trimToNull(rawTemplate) ?: return null

        val placeholders =
            TEMPLATE_TOKEN_REGEX
                .findAll(normalized)
                .map { match -> match.groupValues[1].trim() }
                .toSet()
        val unsupportedPlaceholders =
            placeholders
                .filterNot { placeholder ->
                    PLACEHOLDER_NAME_REGEX.matches(placeholder) &&
                        placeholder in SUPPORTED_MESSAGE_TEMPLATE_PLACEHOLDERS
                }.sorted()

        if (unsupportedPlaceholders.isNotEmpty()) {
            val formatted =
                unsupportedPlaceholders.joinToString(", ") { placeholder ->
                    "{{$placeholder}}"
                }
            throw InvalidBodyException("messageTemplate contains unsupported placeholders: $formatted")
        }

        return normalized
    }

    private fun validateChannelsExist(
        channelIds: List<UUID>,
    ) {
        val existingIds =
            notificationChannelRepository
                .findAllById(channelIds)
                .mapNotNull { it.id }
                .toSet()

        if (existingIds.size != channelIds.size) {
            throw InvalidBodyException("Some channels do not exist")
        }
    }

    private fun validateExperimentExists(
        experimentId: UUID?,
    ) {
        if (experimentId == null) {
            return
        }

        if (!experimentRepository.existsById(experimentId)) {
            throw InvalidBodyException("experimentId must reference an existing experiment")
        }
    }

    private fun validateMetricsExist(
        metricKeys: List<String>,
    ) {
        if (metricKeys.isEmpty()) {
            return
        }

        val existingMetricKeys =
            metricRepository
                .findAllByKeyIn(metricKeys)
                .map { it.key }
                .toSet()
        if (existingMetricKeys.size != metricKeys.size) {
            throw InvalidBodyException("Some metricKeys do not exist")
        }
    }

    private fun <T> ensureUnique(
        values: List<T>,
        fieldName: String,
    ) {
        if (values.distinct().size != values.size) {
            throw InvalidBodyException("$fieldName must be unique")
        }
    }

    private fun resolveManagedOwnerUserId(
        experimentId: UUID?,
        requestedOwnerUserId: UUID?,
        existingOwnerUserId: UUID?,
    ): UUID? {
        val requestUser = getRequestUser()
        if (requestUser.role == UserRole.ADMIN) {
            return requestedOwnerUserId ?: existingOwnerUserId
        }

        if (requestUser.role != UserRole.EXPERIMENTER) {
            throw AccessDeniedException("Only experiment owners or admins can manage notification rules")
        }

        val requestUserId =
            requestUser.id
                ?: throw AccessDeniedException("Authenticated user id is required")
        val resolvedExperimentId =
            experimentId
                ?: throw AccessDeniedException("Only admins can manage global notification rules")
        val experiment =
            experimentRepository.findById(resolvedExperimentId).orElseThrow {
                InvalidBodyException("experimentId must reference an existing experiment")
            }
        if (experiment.createdById != requestUserId) {
            throw AccessDeniedException("Only experiment owners or admins can manage notification rules")
        }

        if (requestedOwnerUserId != null && requestedOwnerUserId != requestUserId) {
            throw AccessDeniedException("ownerUserId must match current experiment owner")
        }

        return requestUserId
    }

    companion object {
        private val TEMPLATE_TOKEN_REGEX = Regex("\\{\\{\\s*([^{}]+?)\\s*}}")
        private val PLACEHOLDER_NAME_REGEX = Regex("[a-zA-Z0-9_]+")

        private val SUPPORTED_MESSAGE_TEMPLATE_PLACEHOLDERS =
            setOf(
                "experimentName",
                "experimentId",
                "flagKey",
                "status",
                "metricKey",
                "actualValue",
                "threshold",
                "windowSeconds",
                "rejectedCount",
                "totalCount",
                "rejectionRate",
                "triggeredAt",
                "triggerEvent",
            )
    }
}
