package com.zevra.backend.health

import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Instant
import java.time.temporal.ChronoUnit

@RestController
class HealthController(private val jdbc: JdbcTemplate) {

    private val logger = LoggerFactory.getLogger(HealthController::class.java)

    @GetMapping("/api/v1/health")
    fun health(): ResponseEntity<HealthResponse> {
        val now = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()
        return try {
            val result = jdbc.queryForObject("SELECT 1", Int::class.java)
            if (result == 1) {
                ResponseEntity.ok(
                    HealthResponse(
                        status = "UP",
                        database = "UP",
                        timestamp = now
                    )
                )
            } else {
                logger.warn("Database health check returned unexpected result: {}", result)
                ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
                    HealthResponse(
                        status = "DOWN",
                        database = "DOWN",
                        timestamp = now
                    )
                )
            }
        } catch (ex: Exception) {
            logger.warn("Database health check failed: {}", ex.javaClass.simpleName)
            ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(
                HealthResponse(
                    status = "DOWN",
                    database = "DOWN",
                    timestamp = now
                )
            )
        }
    }
}
