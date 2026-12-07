package com.zevra.backend.common

import com.zevra.backend.user.model.UserRole
import com.zevra.backend.user.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.stereotype.Component
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class DomainException(
    val code: String,
    val status: HttpStatus,
    message: String
) : RuntimeException(message)

fun notFound(what: String = "Resource"): Nothing =
    throw DomainException("NOT_FOUND", HttpStatus.NOT_FOUND, "$what was not found.")

fun forbidden(message: String = "You do not have permission to access this resource."): Nothing =
    throw DomainException("ACCESS_DENIED", HttpStatus.FORBIDDEN, message)

fun conflict(code: String, message: String): Nothing =
    throw DomainException(code, HttpStatus.CONFLICT, message)

fun badRequest(code: String, message: String): Nothing =
    throw DomainException(code, HttpStatus.BAD_REQUEST, message)

data class Actor(val id: Long, val role: UserRole)

@Component
class CurrentActor(private val userRepository: UserRepository) {
    fun require(): Actor {
        val auth = SecurityContextHolder.getContext().authentication
            ?: throw DomainException("MISSING_TOKEN", HttpStatus.UNAUTHORIZED, "Authentication is required.")
        val jwt = auth.principal as? Jwt
            ?: throw DomainException("INVALID_TOKEN", HttpStatus.UNAUTHORIZED, "Authentication is required.")
        val id = jwt.subject?.toLongOrNull()
            ?: throw DomainException("INVALID_TOKEN", HttpStatus.UNAUTHORIZED, "Authentication is required.")
        val user = userRepository.findById(id)
            ?: throw DomainException("INVALID_TOKEN", HttpStatus.UNAUTHORIZED, "Authentication is required.")
        if (user.status.name != "ACTIVE") {
            throw DomainException("INVALID_TOKEN", HttpStatus.UNAUTHORIZED, "Authentication is required.")
        }
        return Actor(user.id, user.role)
    }

    fun requireRole(vararg roles: UserRole): Actor {
        val actor = require()
        if (actor.role !in roles) forbidden()
        return actor
    }
}

data class PageResponse<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val total: Long
)

fun clampPage(page: Int, size: Int): Pair<Int, Int> =
    maxOf(page, 0) to size.coerceIn(1, 100)

object TimePolicy {
    val ZONE: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
    private val utcFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneId.of("UTC"))

    fun formatUtc(instant: Instant): String = utcFormatter.format(instant.truncatedTo(ChronoUnit.SECONDS))

    fun parseInstant(value: String): Instant = try {
        Instant.parse(value)
    } catch (e: Exception) {
        badRequest("VALIDATION_ERROR", "startAt must be an ISO-8601 UTC timestamp.")
    }

    fun parseTime(value: String): LocalTime = try {
        LocalTime.parse(value)
    } catch (e: Exception) {
        badRequest("VALIDATION_ERROR", "Time must use HH:mm format.")
    }

    /** Business-local weekday: 1=Monday .. 7=Sunday (schema convention). */
    fun localDayOfWeek(instant: Instant): Int = instant.atZone(ZONE).dayOfWeek.value

    fun localDate(instant: Instant): LocalDate = instant.atZone(ZONE).toLocalDate()

    fun localTime(instant: Instant): LocalTime = instant.atZone(ZONE).toLocalTime()

    fun instantAt(date: LocalDate, time: LocalTime): Instant =
        date.atTime(time).atZone(ZONE).toInstant()
}

fun requireValidImageUrl(url: String) {
    val trimmed = url.trim()
    if (trimmed.length > 2048 ||
        !(trimmed.startsWith("https://") || trimmed.startsWith("http://"))
    ) {
        badRequest("VALIDATION_ERROR", "imageUrl must be an http(s) URL of at most 2048 characters.")
    }
}
