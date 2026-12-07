package com.zevra.backend.common.exception

data class ApiError(
    val code: String,
    val message: String,
    val fieldErrors: Map<String, String>? = null
)

data class ApiErrorResponse(
    val success: Boolean = false,
    val error: ApiError
)
