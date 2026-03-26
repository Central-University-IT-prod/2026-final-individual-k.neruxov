package xyz.neruxov.abtest.data.learning.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "learning_versions")
data class LearningVersionEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "learning_id", nullable = false)
    val learningId: UUID,
    @Column(name = "updated_by_id", nullable = false)
    val updatedById: UUID,
    @Column(nullable = false)
    val version: Int,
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
