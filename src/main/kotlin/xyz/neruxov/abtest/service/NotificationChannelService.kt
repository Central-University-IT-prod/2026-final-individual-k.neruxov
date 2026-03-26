package xyz.neruxov.abtest.service

import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.api.model.CreateNotificationChannelRequest
import xyz.neruxov.abtest.api.model.NotificationChannel
import xyz.neruxov.abtest.api.model.NotificationChannelConfig
import xyz.neruxov.abtest.api.model.NotificationChannelPage
import xyz.neruxov.abtest.api.model.TestNotificationResponse
import xyz.neruxov.abtest.api.model.UpdateNotificationChannelRequest
import xyz.neruxov.abtest.data.notificationchannel.dao.NotificationChannelEntity
import xyz.neruxov.abtest.data.notificationchannel.dao.NotificationChannelEntity.Companion.asEntity
import xyz.neruxov.abtest.data.notificationchannel.dao.NotificationChannelEntity.Companion.asModel
import xyz.neruxov.abtest.data.notificationchannel.enum.toApiType
import xyz.neruxov.abtest.data.notificationchannel.enum.toInternalType
import xyz.neruxov.abtest.data.notificationchannel.model.NotificationChannelConfigModel
import xyz.neruxov.abtest.data.notificationchannel.model.NotificationChannelModel
import xyz.neruxov.abtest.data.notificationchannel.model.toDto
import xyz.neruxov.abtest.data.notificationchannel.repository.NotificationChannelRepository
import xyz.neruxov.abtest.data.notificationrule.repository.NotificationRuleChannelRepository
import xyz.neruxov.abtest.notification.NotificationSenderRegistry
import xyz.neruxov.abtest.web.exception.base.ConflictException
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.util.UUID
import xyz.neruxov.abtest.api.model.NotificationChannelType as ApiNotificationChannelType

@Service
class NotificationChannelService(
    private val notificationChannelRepository: NotificationChannelRepository,
    private val notificationSenderRegistry: NotificationSenderRegistry,
    private val notificationRuleChannelRepository: NotificationRuleChannelRepository,
) {
    fun list(
        page: Int,
        size: Int,
    ): NotificationChannelPage {
        val pageable = PageRequest.of(page, size)
        val channelsPage =
            notificationChannelRepository
                .findAll(pageable)
                .map { it.asModel().toDto() }

        return NotificationChannelPage(
            content = channelsPage.content,
            page = page,
            totalElements = channelsPage.totalElements,
            totalPages = channelsPage.totalPages,
            propertySize = size,
            hasNext = channelsPage.hasNext(),
        )
    }

    fun create(
        request: CreateNotificationChannelRequest,
    ): NotificationChannel {
        val name = normalizeName(request.name)
        if (notificationChannelRepository.existsByNameIgnoreCase(name)) {
            throw ConflictException("Notification channel with name '$name' already exists")
        }

        val channelType = request.channelType.toInternalType()
        val config = validateAndNormalizeConfig(request.channelType, request.config)

        val entity =
            NotificationChannelModel(
                name = name,
                channelType = channelType,
                config = config,
                enabled = true,
            ).asEntity()

        return notificationChannelRepository.save(entity).asModel().toDto()
    }

    fun getById(
        channelId: UUID,
    ): NotificationChannel =
        findById(channelId).asModel().toDto()

    fun update(
        channelId: UUID,
        request: UpdateNotificationChannelRequest,
    ): NotificationChannel {
        val existing = findById(channelId).asModel()
        val updatedName = request.name?.let(::normalizeName) ?: existing.name

        if (
            !updatedName.equals(existing.name, ignoreCase = true) &&
            notificationChannelRepository.existsByNameIgnoreCase(updatedName)
        ) {
            throw ConflictException("Notification channel with name '$updatedName' already exists")
        }

        val updatedConfig =
            request.config?.let {
                validateAndNormalizeConfig(existing.channelType.toApiType(), it)
            } ?: existing.config

        val updated =
            existing.copy(
                name = updatedName,
                config = updatedConfig,
                enabled = request.enabled ?: existing.enabled,
            )

        return notificationChannelRepository.save(updated.asEntity()).asModel().toDto()
    }

    fun delete(
        channelId: UUID,
    ) {
        if (isReferencedByNotificationRules(channelId)) {
            throw ConflictException("Notification channel is referenced by notification rules")
        }

        notificationChannelRepository.delete(findById(channelId))
    }

    fun testChannel(
        channelId: UUID,
    ): TestNotificationResponse {
        val channel = findById(channelId).asModel()
        val sender = notificationSenderRegistry.getByType(channel.channelType)

        return try {
            sender.send(channel, "test message, yay you got it!")
            TestNotificationResponse(success = true, message = "Test notification sent")
        } catch (ex: Exception) {
            TestNotificationResponse(success = false, message = ex.message ?: "Test notification failed")
        }
    }

    private fun findById(
        channelId: UUID,
    ): NotificationChannelEntity =
        notificationChannelRepository
            .findById(channelId)
            .orElseThrow { NotFoundException("Notification channel not found") }

    private fun normalizeName(
        name: String,
    ): String {
        val normalized = name.trim()
        if (normalized.isEmpty()) {
            throw InvalidBodyException("name must not be blank")
        }

        return normalized
    }

    private fun validateAndNormalizeConfig(
        channelType: ApiNotificationChannelType,
        config: NotificationChannelConfig,
    ): NotificationChannelConfigModel =
        when (channelType) {
            ApiNotificationChannelType.TELEGRAM -> {
                NotificationChannelConfigModel(
                    botToken = requireConfigValue(config.botToken, "config.botToken"),
                    chatId = requireConfigValue(config.chatId, "config.chatId"),
                )
            }

            ApiNotificationChannelType.SLACK -> {
                NotificationChannelConfigModel(
                    webhookUrl = requireConfigValue(config.webhookUrl, "config.webhookUrl"),
                )
            }
        }

    private fun requireConfigValue(
        value: String?,
        fieldName: String,
    ): String {
        val normalized = value?.trim()
        if (normalized.isNullOrEmpty()) {
            throw InvalidBodyException("$fieldName must not be blank")
        }

        return normalized
    }

    private fun isReferencedByNotificationRules(
        channelId: UUID,
    ): Boolean =
        notificationRuleChannelRepository.existsByChannelId(channelId)
}
