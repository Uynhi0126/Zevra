package com.zevra.backend.auth.dto

import com.fasterxml.jackson.annotation.JsonAlias
import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

@JsonIgnoreProperties(ignoreUnknown = false)
data class RegisterRequest(
    @field:NotBlank(message = "Email is required.")
    @field:Email(message = "Enter a valid email address.")
    @field:Size(max = 254, message = "Email must be at most 254 characters.")
    val email: String = "",

    @field:NotBlank(message = "Password is required.")
    val password: String = "",

    @field:NotBlank(message = "Full name is required.")
    @field:Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters.")
    val fullName: String = "",

    @JsonAlias("phone")
    @field:Size(max = 32, message = "Phone number must be at most 32 characters.")
    val phoneNumber: String? = null,

    val role: String? = null,
    val status: String? = null
)
