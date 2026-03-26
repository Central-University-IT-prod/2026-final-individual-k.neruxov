package xyz.neruxov.abtest.data.eventtype.enum

import xyz.neruxov.abtest.api.model.EventFieldType as ApiEventFieldType

enum class EventFieldType {
    STRING,
    NUMBER,
    BOOLEAN,
}

fun EventFieldType.toApiFieldType(): ApiEventFieldType =
    ApiEventFieldType.valueOf(name)

fun ApiEventFieldType.toInternalFieldType(): EventFieldType =
    EventFieldType.valueOf(value)
