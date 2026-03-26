package xyz.neruxov.abtest.data.metric.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import xyz.neruxov.abtest.data.metric.enum.MetricAggregation
import xyz.neruxov.abtest.data.metric.enum.MetricStatus
import xyz.neruxov.abtest.data.metric.model.MetricAggregationOptionsModel
import xyz.neruxov.abtest.data.metric.model.MetricModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "metrics")
data class MetricEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(unique = true, nullable = false)
    val key: String,
    @Column(nullable = false)
    var name: String,
    @Column(nullable = true)
    var description: String? = null,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: MetricStatus,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    val aggregation: MetricAggregation,
    @Column(name = "event_type_key", nullable = false)
    val eventTypeKey: String,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "aggregation_options", nullable = true)
    val aggregationOptions: MetricAggregationOptionsModel? = null,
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

    companion object : EntityConverter<MetricModel, MetricEntity> {
        override fun MetricEntity.asModel() =
            MetricModel(
                id = id,
                key = key,
                name = name,
                description = description,
                status = status,
                aggregation = aggregation,
                eventTypeKey = eventTypeKey,
                aggregationOptions = aggregationOptions,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )

        override fun MetricModel.asEntity() =
            MetricEntity(
                id = id,
                key = key,
                name = name,
                description = description,
                status = status,
                aggregation = aggregation,
                eventTypeKey = eventTypeKey,
                aggregationOptions = aggregationOptions,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
    }
}
