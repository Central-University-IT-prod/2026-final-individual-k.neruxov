package xyz.neruxov.abtest.data.eventtype.model

import xyz.neruxov.abtest.api.model.EventFieldDefinition
import xyz.neruxov.abtest.data.eventtype.enum.EventFieldType
import xyz.neruxov.abtest.data.eventtype.enum.toApiFieldType

data class EventTypeFieldModel(
    val name: String,
    val fieldType: EventFieldType,
)

fun EventTypeFieldModel.toDto() =
    EventFieldDefinition(
        name = name,
        fieldType = fieldType.toApiFieldType(),
    )
