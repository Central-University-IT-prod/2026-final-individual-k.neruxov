package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.ReportsApi
import xyz.neruxov.abtest.api.model.ExperimentReport
import xyz.neruxov.abtest.api.model.ReportInterval
import xyz.neruxov.abtest.service.ReportService
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import java.time.OffsetDateTime
import java.util.UUID

@Component
class ReportController(
    private val reportService: ReportService,
) : ReportsApi {
    @Authorized
    override fun getExperimentReport(
        experimentId: UUID,
        from: OffsetDateTime,
        to: OffsetDateTime,
        interval: ReportInterval,
        segment: String?,
    ): ResponseEntity<ExperimentReport> =
        reportService
            .getExperimentReport(
                experimentId = experimentId,
                from = from,
                to = to,
                interval = interval,
                segment = segment,
            ).ok()
}
