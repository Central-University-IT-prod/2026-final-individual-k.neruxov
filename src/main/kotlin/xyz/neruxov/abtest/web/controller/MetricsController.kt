package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.MetricsApi
import xyz.neruxov.abtest.api.model.CreateMetricRequest
import xyz.neruxov.abtest.api.model.Metric
import xyz.neruxov.abtest.api.model.MetricPage
import xyz.neruxov.abtest.api.model.MetricStatus
import xyz.neruxov.abtest.api.model.UpdateMetricRequest
import xyz.neruxov.abtest.service.MetricService
import xyz.neruxov.abtest.util.created
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import xyz.neruxov.abtest.web.security.annotation.IsExperimenterOrAdmin

@Component
class MetricsController(
    private val metricService: MetricService,
) : MetricsApi {
    @IsExperimenterOrAdmin
    override fun createMetric(
        createMetricRequest: CreateMetricRequest,
    ): ResponseEntity<Metric> =
        metricService.create(createMetricRequest).created()

    @Authorized
    override fun listMetrics(
        page: Int,
        size: Int,
        status: MetricStatus?,
    ): ResponseEntity<MetricPage> =
        metricService.list(page = page, size = size, status = status).ok()

    @Authorized
    override fun getMetric(
        metricKey: String,
    ): ResponseEntity<Metric> =
        metricService.getByKey(metricKey).ok()

    @IsExperimenterOrAdmin
    override fun updateMetric(
        metricKey: String,
        updateMetricRequest: UpdateMetricRequest,
    ): ResponseEntity<Metric> =
        metricService.patch(metricKey, updateMetricRequest).ok()

    @IsExperimenterOrAdmin
    override fun archiveMetric(
        metricKey: String,
    ): ResponseEntity<Metric> =
        metricService.archive(metricKey).ok()
}
