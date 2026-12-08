package com.zevra.backend.health

data class HealthResponse(
    val status: String,
    val database: String,
    val timestamp: String
)
