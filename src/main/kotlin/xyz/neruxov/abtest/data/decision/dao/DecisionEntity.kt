package xyz.neruxov.abtest.data.decision.dao

import com.fasterxml.jackson.databind.JsonNode
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import xyz.neruxov.abtest.data.decision.model.DecisionModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "decisions")
data class DecisionEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "subject_id", nullable = false)
    val subjectId: String,
    @Column(name = "flag_key", nullable = false)
    val flagKey: String,
    @Column(nullable = false)
    val value: String,
    @Column(name = "experiment_id", nullable = true)
    val experimentId: UUID? = null,
    @Column(name = "variant_name", nullable = true)
    val variantName: String? = null,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attributes", columnDefinition = "jsonb", nullable = true)
    val attributes: JsonNode? = null,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
) {
    @PrePersist
    fun prePersist() {
        createdAt = Instant.now()
    }

    companion object : EntityConverter<DecisionModel, DecisionEntity> {
        override fun DecisionEntity.asModel() =
            DecisionModel(
                id = id,
                subjectId = subjectId,
                flagKey = flagKey,
                value = value,
                experimentId = experimentId,
                variantName = variantName,
                attributes = attributes,
                createdAt = createdAt,
            )

        override fun DecisionModel.asEntity() =
            DecisionEntity(
                id = id,
                subjectId = subjectId,
                flagKey = flagKey,
                value = value,
                experimentId = experimentId,
                variantName = variantName,
                attributes = attributes,
                createdAt = createdAt,
            )
    }
}
