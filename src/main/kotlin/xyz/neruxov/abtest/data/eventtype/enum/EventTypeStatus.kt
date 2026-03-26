package xyz.neruxov.abtest.data.eventtype.enum

import xyz.neruxov.abtest.api.model.EventTypeStatus as ApiEventTypeStatus

enum class EventTypeStatus {
    ACTIVE,
    ARCHIVED,
}

fun EventTypeStatus.toApiStatus(): ApiEventTypeStatus =
    ApiEventTypeStatus.valueOf(name)

fun ApiEventTypeStatus.toInternalStatus(): EventTypeStatus =
    EventTypeStatus.valueOf(value)
