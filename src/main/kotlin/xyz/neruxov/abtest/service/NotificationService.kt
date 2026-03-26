package xyz.neruxov.abtest.service

import org.springframework.scheduling.annotation.Async
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.data.experiment.repository.ExperimentRepository
import xyz.neruxov.abtest.data.notification.dao.NotificationEntity.Companion.asEntity
import xyz.neruxov.abtest.data.notification.enum.NotificationDeliveryStatus
import xyz.neruxov.abtest.data.notification.model.NotificationModel
import xyz.neruxov.abtest.data.notification.repository.NotificationRepository
import xyz.neruxov.abtest.data.notificationchannel.dao.NotificationChannelEntity.Companion.asModel
import xyz.neruxov.abtest.data.notificationchannel.model.NotificationChannelModel
import xyz.neruxov.abtest.data.notificationchannel.repository.NotificationChannelRepository
import xyz.neruxov.abtest.data.notificationrule.dao.NotificationRuleEntity.Companion.asModel
import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import xyz.neruxov.abtest.data.notificationrule.model.NotificationRuleModel
import xyz.neruxov.abtest.data.notificationrule.repository.NotificationRuleRepository
import xyz.neruxov.abtest.notification.NotificationSenderRegistry
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

@Service
class NotificationService(
    private val notificationRuleRepository: NotificationRuleRepository,
    private val notificationChannelRepository: NotificationChannelRepository,
    private val notificationRepository: NotificationRepository,
    private val notificationSenderRegistry: NotificationSenderRegistry,
    private val experimentRepository: ExperimentRepository,
) {
    private val groupedBuckets = ConcurrentHashMap<GroupingBucketKey, GroupingBucket>()

    @Async("notificationDispatchExecutor")
    fun dispatch(
        triggerEvent: NotificationTriggerEvent,
        experimentId: UUID? = null,
        flagKey: String? = null,
        ownerUserId: UUID? = null,
        metricKey: String? = null,
        context: Map<String, Any?> = emptyMap(),
    ) {
        val payload =
            DispatchPayload(
                triggerEvent = triggerEvent,
                experimentId = experimentId,
                flagKey = normalizeOptionalText(flagKey),
                ownerUserId = ownerUserId,
                metricKey = normalizeOptionalText(metricKey),
                context = context,
                experimentName = resolveExperimentName(experimentId, context),
                occurredAt = Instant.now(),
            )

        val matchingRules = findMatchingRules(payload)
        if (matchingRules.isEmpty()) {
            return
        }

        val channelsById = resolveChannelsById(matchingRules)
        matchingRules.forEach { rule ->
            rule.channelIds.forEach { channelId ->
                val channel = channelsById[channelId] ?: return@forEach

                if (!channel.enabled) {
                    return@forEach
                }

                if (rule.groupingWindowSeconds > 0) {
                    bufferForGrouping(rule, channel, payload)
                } else {
                    dispatchSingle(rule, channel, payload)
                }
            }
        }
    }

    @Scheduled(fixedDelayString = "#{@notificationProperties.groupingFlushIntervalMs}")
    fun flushGroupedBuckets() {
        val nowEpochSecond = Instant.now().epochSecond
        groupedBuckets.entries.forEach { entry ->
            val bucketKey = entry.key
            val bucket = entry.value
            val windowEndEpochSecond = bucketKey.windowStartEpochSecond + bucketKey.groupingWindowSeconds

            if (nowEpochSecond < windowEndEpochSecond) {
                return@forEach
            }

            if (!groupedBuckets.remove(bucketKey, bucket)) {
                return@forEach
            }

            dispatchGrouped(bucket)
        }
    }

    private fun findMatchingRules(
        payload: DispatchPayload,
    ): List<NotificationRuleModel> =
        notificationRuleRepository
            .findAllByEnabledTrue()
            .map { it.asModel() }
            .filter { rule -> matchesRule(rule, payload) }

    private fun matchesRule(
        rule: NotificationRuleModel,
        payload: DispatchPayload,
    ): Boolean {
        if (payload.triggerEvent !in rule.triggerEvents) {
            return false
        }

        if (rule.experimentId != null && rule.experimentId != payload.experimentId) {
            return false
        }

        if (rule.flagKey != null && !rule.flagKey.equals(payload.flagKey, ignoreCase = true)) {
            return false
        }

        if (rule.ownerUserId != null && rule.ownerUserId != payload.ownerUserId) {
            return false
        }

        if (payload.triggerEvent == NotificationTriggerEvent.GUARDRAIL_TRIGGERED && rule.metricKeys.isNotEmpty()) {
            val ruleMetricKey = payload.metricKey ?: return false
            return rule.metricKeys.any { metricKey ->
                metricKey.equals(ruleMetricKey, ignoreCase = true)
            }
        }

        return true
    }

    private fun resolveChannelsById(
        rules: List<NotificationRuleModel>,
    ): Map<UUID, NotificationChannelModel> {
        val channelIds = rules.flatMap { it.channelIds }.toSet()
        if (channelIds.isEmpty()) {
            return emptyMap()
        }

        return notificationChannelRepository
            .findAllById(channelIds)
            .map { it.asModel() }
            .associateBy { it.id!! }
    }

    private fun bufferForGrouping(
        rule: NotificationRuleModel,
        channel: NotificationChannelModel,
        payload: DispatchPayload,
    ) {
        val windowSeconds = rule.groupingWindowSeconds
        val nowEpochSecond = Instant.now().epochSecond
        val windowStartEpochSecond = (nowEpochSecond / windowSeconds) * windowSeconds

        val bucketKey =
            GroupingBucketKey(
                ruleId = rule.id!!,
                channelId = channel.id!!,
                triggerEvent = payload.triggerEvent,
                experimentId = payload.experimentId,
                windowStartEpochSecond = windowStartEpochSecond,
                groupingWindowSeconds = windowSeconds,
            )

        groupedBuckets.compute(bucketKey) { _, existing ->
            val bucket = existing ?: GroupingBucket(rule = rule, channel = channel)
            bucket.payloads += payload
            bucket
        }
    }

    private fun dispatchGrouped(
        bucket: GroupingBucket,
    ) {
        val payloads = bucket.payloads.toList()
        if (payloads.isEmpty()) {
            return
        }

        val representativePayload = payloads.first()
        val message =
            buildGroupedMessage(
                rule = bucket.rule,
                payloads = payloads,
            )

        dispatchToChannel(
            rule = bucket.rule,
            channel = bucket.channel,
            payload = representativePayload,
            message = message,
        )
    }

    private fun buildGroupedMessage(
        rule: NotificationRuleModel,
        payloads: List<DispatchPayload>,
    ): String {
        val details =
            payloads.mapIndexed { index, payload ->
                "${index + 1}. ${renderMessage(rule, payload)}"
            }

        return buildString {
            details.forEach { detail ->
                append(detail)
                append('\n')
            }
        }.trimEnd()
    }

    private fun dispatchSingle(
        rule: NotificationRuleModel,
        channel: NotificationChannelModel,
        payload: DispatchPayload,
    ) {
        val message = renderMessage(rule, payload)
        dispatchToChannel(rule, channel, payload, message)
    }

    private fun dispatchToChannel(
        rule: NotificationRuleModel,
        channel: NotificationChannelModel,
        payload: DispatchPayload,
        message: String,
    ) {
        if (isRateLimited(rule, payload)) {
            persistNotification(
                rule = rule,
                channel = channel,
                payload = payload,
                message = message,
                status = NotificationDeliveryStatus.RATE_LIMITED,
                errorDetails = "Rate limit exceeded",
            )
            return
        }

        try {
            val sender = notificationSenderRegistry.getByType(channel.channelType)
            sender.send(channel, message)
            persistNotification(
                rule = rule,
                channel = channel,
                payload = payload,
                message = message,
                status = NotificationDeliveryStatus.SENT,
                errorDetails = null,
            )
        } catch (exception: Exception) {
            persistNotification(
                rule = rule,
                channel = channel,
                payload = payload,
                message = message,
                status = NotificationDeliveryStatus.FAILED,
                errorDetails = exception.message ?: "Notification send failed",
            )
        }
    }

    private fun isRateLimited(
        rule: NotificationRuleModel,
        payload: DispatchPayload,
    ): Boolean {
        if (rule.rateLimitSeconds <= 0) {
            return false
        }

        val windowStart = Instant.now().minusSeconds(rule.rateLimitSeconds)
        return notificationRepository.hasSentInRateLimitWindow(
            ruleId = rule.id!!,
            experimentId = payload.experimentId,
            triggerEvent = payload.triggerEvent,
            status = NotificationDeliveryStatus.SENT,
            createdAtFrom = windowStart,
        )
    }

    private fun persistNotification(
        rule: NotificationRuleModel,
        channel: NotificationChannelModel,
        payload: DispatchPayload,
        message: String,
        status: NotificationDeliveryStatus,
        errorDetails: String?,
    ) {
        notificationRepository.save(
            NotificationModel(
                ruleId = rule.id!!,
                channelId = channel.id!!,
                channelType = channel.channelType,
                triggerEvent = payload.triggerEvent,
                experimentId = payload.experimentId,
                experimentName = payload.experimentName,
                message = message,
                status = status,
                errorDetails = errorDetails,
            ).asEntity(),
        )
    }

    private fun renderMessage(
        rule: NotificationRuleModel,
        payload: DispatchPayload,
    ): String {
        val template = rule.messageTemplate ?: defaultTemplate(payload.triggerEvent)
        val placeholders = buildPlaceholders(payload)

        return TEMPLATE_PLACEHOLDER_REGEX.replace(template) { match ->
            val key = match.groupValues[1]
            placeholders[key].orEmpty()
        }
    }

    private fun defaultTemplate(
        triggerEvent: NotificationTriggerEvent,
    ): String =
        when (triggerEvent) {
            NotificationTriggerEvent.GUARDRAIL_TRIGGERED -> {
                "Guardrail triggered by metric '{{metricKey}}': {{actualValue}} > {{threshold}} (window {{windowSeconds}}s, experiment '{{experimentName}}' ({{experimentId}}), flag '{{flagKey}}')"
            }

            NotificationTriggerEvent.HIGH_REJECTION_RATE -> {
                "High rejection rate: {{rejectedCount}}/{{totalCount}} ({{rejectionRate}}) for experiment '{{experimentName}}' ({{experimentId}})"
            }

            else -> {
                "{{triggerEvent}} for experiment '{{experimentName}}' ({{experimentId}}), flag '{{flagKey}}'"
            }
        }

    private fun buildPlaceholders(
        payload: DispatchPayload,
    ): Map<String, String> {
        val context = payload.context
        return mapOf(
            "experimentName" to (payload.experimentName.orEmpty()),
            "experimentId" to (payload.experimentId?.toString().orEmpty()),
            "flagKey" to (payload.flagKey.orEmpty()),
            "status" to (context["status"]?.toString().orEmpty()),
            "metricKey" to (payload.metricKey.orEmpty()),
            "actualValue" to (context["actualValue"]?.toString().orEmpty()),
            "threshold" to (context["threshold"]?.toString().orEmpty()),
            "windowSeconds" to (context["windowSeconds"]?.toString().orEmpty()),
            "rejectedCount" to (context["rejectedCount"]?.toString().orEmpty()),
            "totalCount" to (context["totalCount"]?.toString().orEmpty()),
            "rejectionRate" to (context["rejectionRate"]?.toString().orEmpty()),
            "triggeredAt" to (context["triggeredAt"]?.toString() ?: payload.occurredAt.toString()),
            "triggerEvent" to payload.triggerEvent.name,
        )
    }

    private fun resolveExperimentName(
        experimentId: UUID?,
        context: Map<String, Any?>,
    ): String? {
        val experimentNameFromContext = normalizeOptionalText(context["experimentName"]?.toString())
        if (experimentNameFromContext != null) {
            return experimentNameFromContext
        }

        if (experimentId == null) {
            return null
        }

        return experimentRepository.findById(experimentId).map { entity -> entity.name }.orElse(null)
    }

    private fun normalizeOptionalText(
        value: String?,
    ): String? =
        value?.trim()?.takeIf { text -> text.isNotEmpty() }

    private data class DispatchPayload(
        val triggerEvent: NotificationTriggerEvent,
        val experimentId: UUID?,
        val flagKey: String?,
        val ownerUserId: UUID?,
        val metricKey: String?,
        val context: Map<String, Any?>,
        val experimentName: String?,
        val occurredAt: Instant,
    )

    private data class GroupingBucketKey(
        val ruleId: UUID,
        val channelId: UUID,
        val triggerEvent: NotificationTriggerEvent,
        val experimentId: UUID?,
        val windowStartEpochSecond: Long,
        val groupingWindowSeconds: Long,
    )

    private data class GroupingBucket(
        val rule: NotificationRuleModel,
        val channel: NotificationChannelModel,
        val payloads: CopyOnWriteArrayList<DispatchPayload> = CopyOnWriteArrayList(),
    )

    companion object {
        private val TEMPLATE_PLACEHOLDER_REGEX = Regex("\\{\\{\\s*([a-zA-Z0-9_]+)\\s*}}")
    }
}
