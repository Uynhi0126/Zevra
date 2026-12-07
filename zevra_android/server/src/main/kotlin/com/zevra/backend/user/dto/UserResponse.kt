package com.zevra.backend.user.dto

import com.zevra.backend.user.model.User

data class UserResponse(
    val id: String,
    val email: String,
    val fullName: String,
    val phoneNumber: String?,
    val role: String
) {
    companion object {
        fun from(user: User) = UserResponse(
            id = user.id.toString(),
            email = user.email,
            fullName = user.fullName,
            phoneNumber = user.phoneNumber,
            role = user.role.name
        )
    }
}
