package com.zevra.backend.security

import com.fasterxml.jackson.databind.ObjectMapper
import com.zevra.backend.common.exception.ApiError
import com.zevra.backend.common.exception.ApiErrorResponse
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.MediaType
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.AuthenticationException
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.access.AccessDeniedHandler

class StructuredAuthenticationEntryPoint(
    private val objectMapper: ObjectMapper
) : AuthenticationEntryPoint {
    override fun commence(
        request: HttpServletRequest,
        response: HttpServletResponse,
        exception: AuthenticationException
    ) {
        val authorization = request.getHeader("Authorization")
        val code = if (authorization.isNullOrBlank()) "MISSING_TOKEN"
        else if (exception.message?.contains("expired", ignoreCase = true) == true) "TOKEN_EXPIRED"
        else "INVALID_TOKEN"
        writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, code, "Authentication is required.")
    }

    private fun writeJson(
        response: HttpServletResponse,
        status: Int,
        code: String,
        message: String
    ) {
        response.status = status
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        objectMapper.writeValue(
            response.outputStream,
            ApiErrorResponse(error = ApiError(code = code, message = message))
        )
    }
}

class StructuredAccessDeniedHandler(
    private val objectMapper: ObjectMapper
) : AccessDeniedHandler {
    override fun handle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        exception: AccessDeniedException
    ) {
        response.status = HttpServletResponse.SC_FORBIDDEN
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        objectMapper.writeValue(
            response.outputStream,
            ApiErrorResponse(
                error = ApiError(
                    code = "ACCESS_DENIED",
                    message = "You do not have permission to access this resource."
                )
            )
        )
    }
}
