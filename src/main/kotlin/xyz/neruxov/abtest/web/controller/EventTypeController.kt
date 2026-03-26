package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.EventTypesApi
import xyz.neruxov.abtest.api.model.CreateEventTypeRequest
import xyz.neruxov.abtest.api.model.EventType
import xyz.neruxov.abtest.api.model.EventTypePage
import xyz.neruxov.abtest.api.model.EventTypeStatus
import xyz.neruxov.abtest.api.model.UpdateEventTypeRequest
import xyz.neruxov.abtest.service.EventTypeService
import xyz.neruxov.abtest.util.created
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import xyz.neruxov.abtest.web.security.annotation.IsExperimenterOrAdmin

@Component
class EventTypeController(
    private val eventTypeService: EventTypeService,
) : EventTypesApi {
    @IsExperimenterOrAdmin
    override fun createEventType(
        createEventTypeRequest: CreateEventTypeRequest,
    ): ResponseEntity<EventType> =
        eventTypeService.create(createEventTypeRequest).created()

    @Authorized
    override fun listEventTypes(
        page: Int,
        size: Int,
        status: EventTypeStatus?,
    ): ResponseEntity<EventTypePage> =
        eventTypeService.list(page = page, size = size, status = status).ok()

    @Authorized
    override fun getEventType(
        eventTypeKey: String,
    ): ResponseEntity<EventType> =
        eventTypeService.getByKey(eventTypeKey).ok()

    @IsExperimenterOrAdmin
    override fun updateEventType(
        eventTypeKey: String,
        updateEventTypeRequest: UpdateEventTypeRequest,
    ): ResponseEntity<EventType> =
        eventTypeService.patch(eventTypeKey, updateEventTypeRequest).ok()

    @IsExperimenterOrAdmin
    override fun archiveEventType(
        eventTypeKey: String,
    ): ResponseEntity<EventType> =
        eventTypeService.archive(eventTypeKey).ok()
}
