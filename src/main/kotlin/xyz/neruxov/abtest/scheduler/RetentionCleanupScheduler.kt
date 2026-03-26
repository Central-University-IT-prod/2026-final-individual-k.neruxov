package xyz.neruxov.abtest.scheduler

import io.micrometer.core.instrument.MeterRegistry
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.config.RetentionProperties
import xyz.neruxov.abtest.data.event.repository.EventRepository
import xyz.neruxov.abtest.data.eventingestbatch.repository.EventIngestBatchStatsRepository
import xyz.neruxov.abtest.data.notification.repository.NotificationRepository
import java.time.Duration
import java.time.Instant

@Service
class RetentionCleanupScheduler(
    private val eventRepository: EventRepository,
    private val eventIngestBatchStatsRepository: EventIngestBatchStatsRepository,
    private val notificationRepository: NotificationRepository,
    private val retentionProperties: RetentionProperties,
    private val meterRegistry: MeterRegistry,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    init {
        require(retentionProperties.cleanupIntervalMs > 0) {
            "abtest.retention.cleanup-interval-ms must be > 0"
        }
        require(retentionProperties.eventsDays > 0) {
            "abtest.retention.events-days must be > 0"
        }
        require(retentionProperties.eventIngestBatchStatsDays > 0) {
            "abtest.retention.event-ingest-batch-stats-days must be > 0"
        }
        require(retentionProperties.notificationsDays > 0) {
            "abtest.retention.notifications-days must be > 0"
        }
    }

    @Scheduled(fixedDelayString = "#{@retentionProperties.cleanupIntervalMs}")
    fun cleanupOldData() {
        runCatching {
            cleanupAt(Instant.now())
        }.onFailure { exception ->
            meterRegistry.counter("abtest.retention.cleanup.failed").increment()
            logger
                .atError()
                .setCause(exception)
                .setMessage("retention_cleanup_failed")
                .log()
        }
    }

    fun cleanupAt(
        now: Instant,
    ) {
        val startedAtNanos = System.nanoTime()
        val eventsCutoff = now.minus(Duration.ofDays(retentionProperties.eventsDays))
        val batchStatsCutoff = now.minus(Duration.ofDays(retentionProperties.eventIngestBatchStatsDays))
        val notificationsCutoff = now.minus(Duration.ofDays(retentionProperties.notificationsDays))

        val deletedEvents = eventRepository.deleteByCreatedAtBefore(eventsCutoff)
        val deletedBatchStats = eventIngestBatchStatsRepository.deleteByBatchTimestampBefore(batchStatsCutoff)
        val deletedNotifications = notificationRepository.deleteByCreatedAtBefore(notificationsCutoff)

        incrementDeletedRowsCounter(table = "events", rows = deletedEvents)
        incrementDeletedRowsCounter(table = "event_ingest_batch_stats", rows = deletedBatchStats)
        incrementDeletedRowsCounter(table = "notifications", rows = deletedNotifications)
        meterRegistry.counter("abtest.retention.cleanup.success").increment()

        logger
            .atInfo()
            .setMessage("retention_cleanup_completed")
            .addKeyValue("events_cutoff", eventsCutoff)
            .addKeyValue("event_ingest_batch_stats_cutoff", batchStatsCutoff)
            .addKeyValue("notifications_cutoff", notificationsCutoff)
            .addKeyValue("deleted_events", deletedEvents)
            .addKeyValue("deleted_event_ingest_batch_stats", deletedBatchStats)
            .addKeyValue("deleted_notifications", deletedNotifications)
            .addKeyValue("duration_ms", (System.nanoTime() - startedAtNanos) / 1_000_000)
            .log()
    }

    private fun incrementDeletedRowsCounter(
        table: String,
        rows: Int,
    ) {
        meterRegistry
            .counter("abtest.retention.deleted.rows", "table", table)
            .increment(rows.toDouble())
    }
}
