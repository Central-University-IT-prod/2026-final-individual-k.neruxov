package xyz.neruxov.abtest.data.notificationchannel.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import xyz.neruxov.abtest.data.notificationchannel.enum.NotificationChannelType
import xyz.neruxov.abtest.data.notificationchannel.model.NotificationChannelConfigModel
import xyz.neruxov.abtest.data.notificationchannel.model.NotificationChannelModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "notification_channels")
data class NotificationChannelEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(unique = true, nullable = false)
    val name: String,
    @Enumerated(EnumType.STRING)
    @Column(name = "channel_type", nullable = false)
    val channelType: NotificationChannelType,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config_json", nullable = false)
    val configJson: NotificationChannelConfigModel,
    @Column(nullable = false)
    val enabled: Boolean = true,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),
) {
    @PrePersist
    fun prePersist() {
        val now = Instant.now()
        createdAt = now
        updatedAt = now
    }

    @PreUpdate
    fun preUpdate() {
        updatedAt = Instant.now()
    }

    companion object : EntityConverter<NotificationChannelModel, NotificationChannelEntity> {
        override fun NotificationChannelEntity.asModel() =
            NotificationChannelModel(
                id = id,
                name = name,
                channelType = channelType,
                config = configJson,
                enabled = enabled,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )

        override fun NotificationChannelModel.asEntity() =
            NotificationChannelEntity(
                id = id,
                name = name,
                channelType = channelType,
                configJson = config,
                enabled = enabled,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
    }
}
