package xyz.neruxov.abtest.data.notificationrule.repository

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.notificationrule.dao.NotificationRuleEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface NotificationRuleRepository : JpaRepository<NotificationRuleEntity, UUID> {
    fun findAllByEnabled(
        enabled: Boolean,
        pageable: Pageable,
    ): Page<NotificationRuleEntity>

    fun findAllByEnabledTrue(): List<NotificationRuleEntity>
}
