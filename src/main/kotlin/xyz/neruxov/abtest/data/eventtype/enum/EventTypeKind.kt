package xyz.neruxov.abtest.data.eventtype.enum

import xyz.neruxov.abtest.api.model.EventTypeKind as ApiEventTypeKind

enum class EventTypeKind {
    EXPOSURE,
    BUSINESS,
    TECHNICAL,
}

fun EventTypeKind.toApiKind(): ApiEventTypeKind =
    ApiEventTypeKind.valueOf(name)

fun ApiEventTypeKind.toInternalKind(): EventTypeKind =
    EventTypeKind.valueOf(value)
