package com.zevra.backend.user.model

data class UserCreate(
    val email: String,
    val passwordHash: String,
    val role: UserRole,
    val status: AccountStatus,
    val fullName: String,
    val phoneNumber: String?
)
