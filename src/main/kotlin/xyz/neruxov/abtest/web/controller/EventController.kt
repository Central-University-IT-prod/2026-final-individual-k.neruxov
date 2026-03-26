package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.EventsApi
import xyz.neruxov.abtest.api.model.IngestEventsRequest
import xyz.neruxov.abtest.api.model.IngestEventsResponse
import xyz.neruxov.abtest.service.EventService
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.RateLimited

@Component
class EventController(
    private val eventService: EventService,
) : EventsApi {
    @RateLimited(rpm = "\${abtest.rate-limit.events-rpm:500}")
    override fun ingestEvents(
        ingestEventsRequest: IngestEventsRequest,
    ): ResponseEntity<IngestEventsResponse> =
        eventService.ingest(ingestEventsRequest).ok()
}
