package xyz.neruxov.abtest.data.notification.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.notification.enum.NotificationDeliveryStatus
import xyz.neruxov.abtest.data.notification.model.NotificationModel
import xyz.neruxov.abtest.data.notificationchannel.enum.NotificationChannelType
import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "notifications")
data class NotificationEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "rule_id", nullable = false)
    val ruleId: UUID,
    @Column(name = "channel_id", nullable = false)
    val channelId: UUID,
    @Enumerated(EnumType.STRING)
    @Column(name = "channel_type", nullable = false)
    val channelType: NotificationChannelType,
    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_event", nullable = false)
    val triggerEvent: NotificationTriggerEvent,
    @Column(name = "experiment_id", nullable = true)
    val experimentId: UUID? = null,
    @Column(name = "experiment_name", nullable = true)
    val experimentName: String? = null,
    @Column(nullable = false)
    val message: String,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    val status: NotificationDeliveryStatus,
    @Column(name = "error_details", nullable = true)
    val errorDetails: String? = null,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
) {
    @PrePersist
    fun prePersist() {
        createdAt = Instant.now()
    }

    companion object : EntityConverter<NotificationModel, NotificationEntity> {
        override fun NotificationEntity.asModel() =
            NotificationModel(
                id = id,
                ruleId = ruleId,
                channelId = channelId,
                channelType = channelType,
                triggerEvent = triggerEvent,
                experimentId = experimentId,
                experimentName = experimentName,
                message = message,
                status = status,
                errorDetails = errorDetails,
                createdAt = createdAt,
            )

        override fun NotificationModel.asEntity() =
            NotificationEntity(
                id = id,
                ruleId = ruleId,
                channelId = channelId,
                channelType = channelType,
                triggerEvent = triggerEvent,
                experimentId = experimentId,
                experimentName = experimentName,
                message = message,
                status = status,
                errorDetails = errorDetails,
                createdAt = createdAt,
            )
    }
}
