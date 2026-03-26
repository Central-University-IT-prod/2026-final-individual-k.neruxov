package xyz.neruxov.abtest.data.notification.repository

import org.springframework.data.jpa.domain.Specification
import xyz.neruxov.abtest.data.notification.dao.NotificationEntity
import xyz.neruxov.abtest.data.notification.enum.NotificationDeliveryStatus
import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import java.time.Instant
import java.util.UUID

object NotificationSpecifications {
    fun hasExperimentId(
        experimentId: UUID?,
    ): Specification<NotificationEntity> =
        experimentId?.let { value ->
            Specification { root, _, criteriaBuilder ->
                criteriaBuilder.equal(root.get<UUID>(NotificationEntity::experimentId.name), value)
            }
        } ?: Specification.unrestricted()

    fun hasChannelId(
        channelId: UUID?,
    ): Specification<NotificationEntity> =
        channelId?.let { value ->
            Specification { root, _, criteriaBuilder ->
                criteriaBuilder.equal(root.get<UUID>(NotificationEntity::channelId.name), value)
            }
        } ?: Specification.unrestricted()

    fun hasRuleId(
        ruleId: UUID?,
    ): Specification<NotificationEntity> =
        ruleId?.let { value ->
            Specification { root, _, criteriaBuilder ->
                criteriaBuilder.equal(root.get<UUID>(NotificationEntity::ruleId.name), value)
            }
        } ?: Specification.unrestricted()

    fun hasTriggerEvent(
        triggerEvent: NotificationTriggerEvent?,
    ): Specification<NotificationEntity> =
        triggerEvent?.let { value ->
            Specification { root, _, criteriaBuilder ->
                criteriaBuilder.equal(
                    root.get<NotificationTriggerEvent>(NotificationEntity::triggerEvent.name),
                    value,
                )
            }
        } ?: Specification.unrestricted()

    fun hasStatus(
        status: NotificationDeliveryStatus?,
    ): Specification<NotificationEntity> =
        status?.let { value ->
            Specification { root, _, criteriaBuilder ->
                criteriaBuilder.equal(
                    root.get<NotificationDeliveryStatus>(NotificationEntity::status.name),
                    value,
                )
            }
        } ?: Specification.unrestricted()

    fun createdAtFrom(
        from: Instant?,
    ): Specification<NotificationEntity> =
        from?.let { value ->
            Specification { root, _, criteriaBuilder ->
                criteriaBuilder.greaterThanOrEqualTo(
                    root.get(NotificationEntity::createdAt.name),
                    value,
                )
            }
        } ?: Specification.unrestricted()

    fun createdAtTo(
        to: Instant?,
    ): Specification<NotificationEntity> =
        to?.let { value ->
            Specification { root, _, criteriaBuilder ->
                criteriaBuilder.lessThan(
                    root.get(NotificationEntity::createdAt.name),
                    value,
                )
            }
        } ?: Specification.unrestricted()
}
