package xyz.neruxov.abtest.data.learning.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import xyz.neruxov.abtest.data.experiment.model.ExperimentGuardrailModel
import xyz.neruxov.abtest.data.experiment.model.ExperimentModel
import xyz.neruxov.abtest.data.learning.model.LearningModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "learnings")
data class LearningEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "experiment_id", nullable = false, unique = true)
    val experimentId: UUID,
    @Column(nullable = false)
    var hypothesis: String,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tags", nullable = false)
    var tags: List<String> = emptyList(),
    @Column(name = "report_link", nullable = true)
    var reportLink: String? = null,
    @Column(name = "ticket_link", nullable = true)
    var ticketLink: String? = null,
    @Column(nullable = false)
    var notes: String,
    @Column(name = "created_by_id", nullable = false)
    val createdById: UUID,
    @Column(name = "updated_by_id", nullable = true)
    var updatedById: UUID? = null,
    @Column(nullable = false)
    var version: Int = 1,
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

    companion object : EntityConverter<LearningModel, LearningEntity> {
        override fun LearningEntity.asModel() =
            LearningModel(
                id = id,
                experimentId = experimentId,
                hypothesis = hypothesis,
                tags = tags,
                reportLink = reportLink,
                ticketLink = ticketLink,
                notes = notes,
                createdById = createdById,
                updatedById = updatedById,
                version = version,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )

        fun LearningEntity.asModel(
            experiment: ExperimentModel,
            guardrails: List<ExperimentGuardrailModel> = emptyList(),
            hadGuardrailTriggers: Boolean = false,
        ) =
            asModel().copy(
                experimentName = experiment.name,
                flagKey = experiment.flagKey,
                outcome = experiment.outcome,
                outcomeComment = experiment.outcomeComment,
                winnerVariantName = experiment.winnerVariantName,
                primaryMetricKey = experiment.primaryMetricKey,
                targetingRule = experiment.targetingRule,
                guardrails = guardrails,
                hadGuardrailTriggers = hadGuardrailTriggers,
            )

        override fun LearningModel.asEntity() =
            LearningEntity(
                id = id,
                experimentId = experimentId,
                hypothesis = hypothesis,
                tags = tags,
                reportLink = reportLink,
                ticketLink = ticketLink,
                notes = notes,
                createdById = createdById,
                updatedById = updatedById,
                version = version,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
    }
}
