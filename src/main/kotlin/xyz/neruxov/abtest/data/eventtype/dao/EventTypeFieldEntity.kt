package xyz.neruxov.abtest.data.eventtype.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.eventtype.enum.EventFieldType
import xyz.neruxov.abtest.data.eventtype.model.EventTypeFieldModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.util.UUID

@Entity
@Table(name = "event_type_fields")
data class EventTypeFieldEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(nullable = false)
    val name: String,
    @Enumerated(EnumType.STRING)
    @Column(name = "field_type", nullable = false)
    val fieldType: EventFieldType,
) {
    companion object : EntityConverter<EventTypeFieldModel, EventTypeFieldEntity> {
        override fun EventTypeFieldEntity.asModel() =
            EventTypeFieldModel(
                name = name,
                fieldType = fieldType,
            )

        override fun EventTypeFieldModel.asEntity() =
            EventTypeFieldEntity(
                name = name,
                fieldType = fieldType,
            )
    }
}
