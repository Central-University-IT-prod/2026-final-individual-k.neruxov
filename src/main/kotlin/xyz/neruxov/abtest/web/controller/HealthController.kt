package xyz.neruxov.abtest.web.controller

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.HealthApi
import xyz.neruxov.abtest.service.ReadinessService
import xyz.neruxov.abtest.util.ok

@Component
class HealthController(
    private val readinessService: ReadinessService,
) : HealthApi {
    private val logger = LoggerFactory.getLogger(javaClass)

    override fun healthCheck(): ResponseEntity<String> =
        "АЛЕКСАНДР ШАХОВ Я ВАШ ФАНАТ".ok()

    override fun readinessCheck(): ResponseEntity<String> {
        val missingTables = readinessService.findMissingTables()
        if (missingTables.isNotEmpty()) {
            logger
                .atWarn()
                .setMessage("readiness_missing_tables")
                .addKeyValue("missing_tables_count", missingTables.size)
                .addKeyValue("missing_tables", missingTables.joinToString(","))
                .log()
            return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body("Database is not ready")
        }

        return "АЛЕКСАНДР ШАХОВ Я ВАШ ФАНАТ".ok()
    }
}
