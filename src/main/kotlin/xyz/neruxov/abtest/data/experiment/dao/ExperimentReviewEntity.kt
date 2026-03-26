package xyz.neruxov.abtest.data.experiment.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.experiment.enum.ReviewDecision
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "experiment_reviews")
data class ExperimentReviewEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "experiment_id", nullable = false)
    val experimentId: UUID,
    @Column(name = "reviewer_id", nullable = false)
    val reviewerId: UUID,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    val decision: ReviewDecision,
    @Column(name = "reviewed_version", nullable = false)
    val reviewedVersion: Int,
    @Column(nullable = true)
    val comment: String? = null,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
) {
    @PrePersist
    fun prePersist() {
        createdAt = Instant.now()
    }
}
