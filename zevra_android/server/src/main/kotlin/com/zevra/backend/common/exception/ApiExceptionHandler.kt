package com.zevra.backend.common.exception

import com.zevra.backend.auth.service.AuthService
import com.zevra.backend.common.DomainException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.validation.FieldError
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.servlet.resource.NoResourceFoundException
import org.springframework.security.access.AccessDeniedException

@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun validation(ex: MethodArgumentNotValidException): ResponseEntity<ApiErrorResponse> {
        val fieldErrors = linkedMapOf<String, String>()
        ex.bindingResult.allErrors.forEach { error ->
            val field = (error as? FieldError)?.field ?: "request"
            fieldErrors.putIfAbsent(field, error.defaultMessage ?: "Invalid value.")
        }
        return error(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_ERROR",
            "Request validation failed.",
            fieldErrors
        )
    }

    @ExceptionHandler(AuthService.ValidationException::class)
    fun validation(ex: AuthService.ValidationException): ResponseEntity<ApiErrorResponse> =
        error(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_ERROR",
            "Request validation failed.",
            ex.fieldErrors
        )

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun unreadable(): ResponseEntity<ApiErrorResponse> =
        error(
            HttpStatus.BAD_REQUEST,
            "VALIDATION_ERROR",
            "Request validation failed."
        )

    @ExceptionHandler(AuthService.EmailAlreadyExistsException::class)
    fun duplicate(): ResponseEntity<ApiErrorResponse> =
        error(
            HttpStatus.CONFLICT,
            "EMAIL_ALREADY_EXISTS",
            "An account with this email already exists."
        )

    @ExceptionHandler(AuthService.AccessDeniedException::class)
    fun accessDenied(ex: AuthService.AccessDeniedException): ResponseEntity<ApiErrorResponse> =
        error(
            HttpStatus.BAD_REQUEST,
            "ACCESS_DENIED",
            ex.message ?: "This assignment is not allowed."
        )

    @ExceptionHandler(AuthService.InvalidCredentialsException::class)
    fun invalidCredentials(): ResponseEntity<ApiErrorResponse> =
        error(
            HttpStatus.UNAUTHORIZED,
            "INVALID_CREDENTIALS",
            "Email or password is incorrect."
        )

    @ExceptionHandler(AccessDeniedException::class)
    fun accessDenied(ex: AccessDeniedException): ResponseEntity<ApiErrorResponse> =
        error(
            HttpStatus.FORBIDDEN,
            "ACCESS_DENIED",
            "You do not have permission to access this resource."
        )

    @ExceptionHandler(NoResourceFoundException::class)
    fun noResource(): ResponseEntity<ApiErrorResponse> =
        error(
            HttpStatus.NOT_FOUND,
            "INTERNAL_SERVER_ERROR",
            "The requested resource was not found."
        )

    @ExceptionHandler(DomainException::class)
    fun domain(ex: DomainException): ResponseEntity<ApiErrorResponse> =
        error(ex.status, ex.code, ex.message ?: "Request failed.")

    @ExceptionHandler(DataIntegrityViolationException::class)
    fun integrity(ex: DataIntegrityViolationException): ResponseEntity<ApiErrorResponse> {
        val msg = ex.mostSpecificCause.message ?: ""
        val (status, code, message) = when {
            msg.contains("STAFF_DOUBLE_BOOKING") ->
                Triple(HttpStatus.CONFLICT, "STAFF_UNAVAILABLE", "Staff already has a booking in this time range.")
            msg.contains("TABLE_DOUBLE_BOOKING") ->
                Triple(HttpStatus.CONFLICT, "TABLE_UNAVAILABLE", "No suitable table is available in this time range.")
            msg.contains("STAFF_NOT_QUALIFIED") ->
                Triple(HttpStatus.CONFLICT, "STAFF_NOT_QUALIFIED", "Staff is not qualified for every selected service.")
            msg.contains("BOOKING_NOT_COMPLETED") ->
                Triple(HttpStatus.CONFLICT, "REVIEW_NOT_ELIGIBLE", "Only completed bookings can be reviewed.")
            msg.contains("UNIQUE constraint failed") ->
                Triple(HttpStatus.CONFLICT, "DUPLICATE_RESOURCE", "The resource already exists.")
            msg.contains("FOREIGN KEY constraint failed") ->
                Triple(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "A referenced resource does not exist.")
            else ->
                Triple(HttpStatus.CONFLICT, "CONFLICT", "The request conflicts with the current state.")
        }
        return error(status, code, message)
    }

    @ExceptionHandler(Exception::class)
    fun internal(): ResponseEntity<ApiErrorResponse> =
        error(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "INTERNAL_SERVER_ERROR",
            "An internal server error occurred."
        )

    private fun error(
        status: HttpStatus,
        code: String,
        message: String,
        fieldErrors: Map<String, String>? = null
    ) = ResponseEntity.status(status).body(
        ApiErrorResponse(
            error = ApiError(code = code, message = message, fieldErrors = fieldErrors)
        )
    )
}
