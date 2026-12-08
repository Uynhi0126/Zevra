package com.zevra.backend.auth.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class LoginRequest(
    @field:NotBlank(message = "Email is required.")
    @field:Email(message = "Enter a valid email address.")
    @field:Size(max = 254, message = "Email must be at most 254 characters.")
    val email: String = "",

    @field:NotBlank(message = "Password is required.")
    val password: String = ""
)
