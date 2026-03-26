package xyz.neruxov.abtest.data.event.dao

import com.fasterxml.jackson.databind.JsonNode
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import xyz.neruxov.abtest.data.event.model.EventModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "events")
data class EventEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "event_id", nullable = false, unique = true)
    val eventId: UUID,
    @Column(name = "event_type_key", nullable = false)
    val eventTypeKey: String,
    @Column(name = "decision_id", nullable = false)
    val decisionId: UUID,
    @Column(name = "subject_id", nullable = true)
    val subjectId: String? = null,
    @Column(name = "timestamp", nullable = false)
    val timestamp: Instant,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "properties", nullable = true)
    val properties: JsonNode? = null,
    @Column(nullable = false)
    var attributed: Boolean = false,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
) {
    @PrePersist
    fun prePersist() {
        createdAt = Instant.now()
    }

    companion object : EntityConverter<EventModel, EventEntity> {
        override fun EventEntity.asModel() =
            EventModel(
                id = id,
                eventId = eventId,
                eventTypeKey = eventTypeKey,
                decisionId = decisionId,
                subjectId = subjectId,
                timestamp = timestamp,
                properties = properties,
                attributed = attributed,
                createdAt = createdAt,
            )

        override fun EventModel.asEntity() =
            EventEntity(
                id = id,
                eventId = eventId,
                eventTypeKey = eventTypeKey,
                decisionId = decisionId,
                subjectId = subjectId,
                timestamp = timestamp,
                properties = properties,
                attributed = attributed,
                createdAt = createdAt,
            )
    }
}
