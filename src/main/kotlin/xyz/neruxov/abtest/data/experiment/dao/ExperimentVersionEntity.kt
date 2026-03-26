package xyz.neruxov.abtest.data.experiment.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.experiment.enum.ExperimentStatus
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "experiment_versions")
data class ExperimentVersionEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "experiment_id", nullable = false)
    val experimentId: UUID,
    @Column(nullable = false)
    val version: Int,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    val status: ExperimentStatus,
    @Column(name = "snapshot", nullable = false)
    val snapshot: String,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
) {
    @PrePersist
    fun prePersist() {
        createdAt = Instant.now()
    }
}
