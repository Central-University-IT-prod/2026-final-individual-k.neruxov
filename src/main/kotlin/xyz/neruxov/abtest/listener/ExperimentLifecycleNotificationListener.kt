package xyz.neruxov.abtest.listener

import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener
import xyz.neruxov.abtest.event.ExperimentLifecycleNotificationEvent
import xyz.neruxov.abtest.service.NotificationService

@Component
class ExperimentLifecycleNotificationListener(
    private val notificationService: NotificationService,
) {
    @TransactionalEventListener(
        phase = TransactionPhase.AFTER_COMMIT,
        fallbackExecution = true,
    )
    fun onLifecycleStatusChanged(
        event: ExperimentLifecycleNotificationEvent,
    ) {
        notificationService.dispatch(
            triggerEvent = event.triggerEvent,
            experimentId = event.experimentId,
            flagKey = event.flagKey,
            ownerUserId = event.ownerUserId,
            context =
                mapOf(
                    "experimentName" to event.experimentName,
                    "status" to event.status,
                ),
        )
    }
}
