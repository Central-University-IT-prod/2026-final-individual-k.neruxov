package xyz.neruxov.abtest.service

import org.springframework.stereotype.Service
import xyz.neruxov.abtest.data.readiness.repository.ReadinessRepository

@Service
class ReadinessService(
    private val readinessRepository: ReadinessRepository,
) {
    fun findMissingTables(): List<String> {
        val existingTables = readinessRepository.findExistingTables()

        return REQUIRED_TABLES
            .filterNot(existingTables::contains)
            .sorted()
    }

    companion object {
        private val REQUIRED_TABLES =
            setOf(
                "approver_group_members",
                "approver_groups",
                "conflict_resolution_audits",
                "decisions",
                "event_ingest_batch_stats",
                "event_type_fields",
                "event_types",
                "events",
                "experiment_guardrails",
                "experiment_metrics",
                "experiment_reviews",
                "experiment_variants",
                "experiment_versions",
                "experiments",
                "feature_flags",
                "guardrail_triggers",
                "learning_versions",
                "learnings",
                "metrics",
                "notification_channels",
                "notification_rule_channels",
                "notification_rule_metric_keys",
                "notification_rule_triggers",
                "notification_rules",
                "notifications",
                "participation_policy",
                "subject_participations",
                "users",
            )
    }
}
