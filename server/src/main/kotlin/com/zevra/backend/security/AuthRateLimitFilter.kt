package com.zevra.backend.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.zevra.backend.common.exception.ApiError
import com.zevra.backend.common.exception.ApiErrorResponse
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import java.util.concurrent.ConcurrentHashMap

/**
 * Bounded in-memory abuse protection for credential endpoints.
 * Single-instance only; a distributed limiter is deferred (documented limitation).
 */
@Component
class AuthRateLimitFilter(private val objectMapper: ObjectMapper) : OncePerRequestFilter() {

    private data class Window(var startMillis: Long, var count: Int)

    private val windows = ConcurrentHashMap<String, Window>()

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val path = request.requestURI
        val isCredentialEndpoint = request.method == "POST" &&
            (path == "/api/v1/auth/login" || path == "/api/v1/auth/register")
        if (!isCredentialEndpoint) {
            filterChain.doFilter(request, response)
            return
        }
        val key = "${request.remoteAddr}|$path"
        val now = System.currentTimeMillis()
        val window = windows.compute(key) { _, existing ->
            if (existing == null || now - existing.startMillis >= WINDOW_MS) {
                Window(now, 1)
            } else {
                existing.count += 1
                existing
            }
        }!!
        if (window.count > MAX_REQUESTS) {
            response.status = 429
            response.contentType = MediaType.APPLICATION_JSON_VALUE
            objectMapper.writeValue(
                response.outputStream,
                ApiErrorResponse(
                    error = ApiError(
                        code = "RATE_LIMITED",
                        message = "Too many attempts. Please try again later."
                    )
                )
            )
            return
        }
        filterChain.doFilter(request, response)
    }

    companion object {
        const val WINDOW_MS = 60_000L
        const val MAX_REQUESTS = 30
    }
}
