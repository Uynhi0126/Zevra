package com.zevra.backend.auth.dto

import com.zevra.backend.user.model.AccountStatus
import com.zevra.backend.user.model.User
import com.zevra.backend.user.model.UserRole

data class AuthenticatedUser(
    val id: Long,
    val email: String,
    val fullName: String,
    val phoneNumber: String?,
    val role: UserRole,
    val status: AccountStatus
) {
    companion object {
        fun from(user: User) = AuthenticatedUser(
            id = user.id,
            email = user.email,
            fullName = user.fullName,
            phoneNumber = user.phoneNumber,
            role = user.role,
            status = user.status
        )
    }
}
