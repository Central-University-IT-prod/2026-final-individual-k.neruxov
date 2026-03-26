package xyz.neruxov.abtest.data.notificationchannel.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.notificationchannel.dao.NotificationChannelEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface NotificationChannelRepository : JpaRepository<NotificationChannelEntity, UUID> {
    fun existsByNameIgnoreCase(
        name: String,
    ): Boolean
}
