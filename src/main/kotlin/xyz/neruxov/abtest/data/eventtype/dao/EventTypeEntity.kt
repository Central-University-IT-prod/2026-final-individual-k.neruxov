package xyz.neruxov.abtest.data.eventtype.dao

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.eventtype.dao.EventTypeFieldEntity.Companion.asEntity
import xyz.neruxov.abtest.data.eventtype.dao.EventTypeFieldEntity.Companion.asModel
import xyz.neruxov.abtest.data.eventtype.enum.EventTypeKind
import xyz.neruxov.abtest.data.eventtype.enum.EventTypeStatus
import xyz.neruxov.abtest.data.eventtype.model.EventTypeModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "event_types")
data class EventTypeEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(unique = true, nullable = false)
    val key: String,
    @Column(nullable = false)
    var name: String,
    @Enumerated(EnumType.STRING)
    @Column(name = "event_kind", nullable = false)
    var eventKind: EventTypeKind,
    @Column(nullable = true)
    var description: String? = null,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: EventTypeStatus,
    @OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "event_type_id", nullable = false)
    @OrderBy("name ASC")
    var requiredFields: MutableList<EventTypeFieldEntity> = mutableListOf(),
    @Column(name = "requires_exposure", nullable = false)
    var requiresExposure: Boolean,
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

    companion object : EntityConverter<EventTypeModel, EventTypeEntity> {
        override fun EventTypeEntity.asModel() =
            EventTypeModel(
                id = id,
                key = key,
                name = name,
                eventKind = eventKind,
                description = description,
                status = status,
                requiredFields = requiredFields.map { it.asModel() },
                requiresExposure = requiresExposure,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )

        override fun EventTypeModel.asEntity() =
            EventTypeEntity(
                id = id,
                key = key,
                name = name,
                eventKind = eventKind,
                description = description,
                status = status,
                requiredFields = requiredFields.map { it.asEntity() }.toMutableList(),
                requiresExposure = requiresExposure,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
    }
}
