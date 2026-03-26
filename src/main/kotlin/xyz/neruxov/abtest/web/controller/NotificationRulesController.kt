package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.NotificationRulesApi
import xyz.neruxov.abtest.api.model.CreateNotificationRuleRequest
import xyz.neruxov.abtest.api.model.NotificationRule
import xyz.neruxov.abtest.api.model.NotificationRulePage
import xyz.neruxov.abtest.api.model.UpdateNotificationRuleRequest
import xyz.neruxov.abtest.service.NotificationRuleService
import xyz.neruxov.abtest.util.created
import xyz.neruxov.abtest.util.noContent
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import xyz.neruxov.abtest.web.security.annotation.IsExperimenterOrAdmin
import java.util.UUID

@Component
class NotificationRulesController(
    private val notificationRuleService: NotificationRuleService,
) : NotificationRulesApi {
    @IsExperimenterOrAdmin
    override fun createNotificationRule(
        createNotificationRuleRequest: CreateNotificationRuleRequest,
    ): ResponseEntity<NotificationRule> =
        notificationRuleService.create(createNotificationRuleRequest).created()

    @Authorized
    override fun listNotificationRules(
        page: Int,
        size: Int,
        enabled: Boolean?,
    ): ResponseEntity<NotificationRulePage> =
        notificationRuleService
            .list(
                page = page,
                size = size,
                enabled = enabled,
            ).ok()

    @Authorized
    override fun getNotificationRule(
        ruleId: UUID,
    ): ResponseEntity<NotificationRule> =
        notificationRuleService.getById(ruleId).ok()

    @IsExperimenterOrAdmin
    override fun updateNotificationRule(
        ruleId: UUID,
        updateNotificationRuleRequest: UpdateNotificationRuleRequest,
    ): ResponseEntity<NotificationRule> =
        notificationRuleService
            .update(
                ruleId = ruleId,
                request = updateNotificationRuleRequest,
            ).ok()

    @IsExperimenterOrAdmin
    override fun deleteNotificationRule(
        ruleId: UUID,
    ): ResponseEntity<Unit> =
        notificationRuleService.delete(ruleId).noContent()
}
