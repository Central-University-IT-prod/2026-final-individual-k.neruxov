package xyz.neruxov.abtest.data.notificationrule.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.notificationrule.dao.NotificationRuleChannelEntity
import xyz.neruxov.abtest.data.notificationrule.dao.NotificationRuleChannelId
import java.util.UUID

@RepositoryRestResource(exported = false)
interface NotificationRuleChannelRepository : JpaRepository<NotificationRuleChannelEntity, NotificationRuleChannelId> {
    fun existsByChannelId(
        channelId: UUID,
    ): Boolean
}
