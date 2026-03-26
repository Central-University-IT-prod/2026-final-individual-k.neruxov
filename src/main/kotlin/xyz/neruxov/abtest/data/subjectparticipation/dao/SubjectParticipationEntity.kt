package xyz.neruxov.abtest.data.subjectparticipation.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.subjectparticipation.model.SubjectParticipationModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "subject_participations")
@IdClass(SubjectParticipationId::class)
data class SubjectParticipationEntity(
    @Id
    @Column(name = "subject_id", nullable = false)
    val subjectId: String,
    @Id
    @Column(name = "experiment_id", nullable = false)
    val experimentId: UUID,
    @Column(name = "assigned_at", nullable = false)
    var assignedAt: Instant = Instant.now(),
    @Column(name = "ended_at", nullable = true)
    val endedAt: Instant? = null,
) {
    @PrePersist
    fun prePersist() {
        assignedAt = Instant.now()
    }

    companion object : EntityConverter<SubjectParticipationModel, SubjectParticipationEntity> {
        override fun SubjectParticipationEntity.asModel() =
            SubjectParticipationModel(
                subjectId = subjectId,
                experimentId = experimentId,
                assignedAt = assignedAt,
                endedAt = endedAt,
            )

        override fun SubjectParticipationModel.asEntity() =
            SubjectParticipationEntity(
                subjectId = subjectId,
                experimentId = experimentId,
                assignedAt = assignedAt,
                endedAt = endedAt,
            )
    }
}
