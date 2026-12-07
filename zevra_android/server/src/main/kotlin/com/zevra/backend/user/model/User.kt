package com.zevra.backend.user.model

enum class UserRole { CUSTOMER, STAFF, PROVIDER, ADMIN }

enum class AccountStatus { ACTIVE, LOCKED, DISABLED }

data class User(
    val id: Long,
    val email: String,
    val passwordHash: String,
    val role: UserRole,
    val status: AccountStatus,
    val fullName: String,
    val phoneNumber: String?,
    val avatarUrl: String?,
    val createdAt: String,
    val updatedAt: String
)
