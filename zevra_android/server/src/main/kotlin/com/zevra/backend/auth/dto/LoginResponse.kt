package com.zevra.backend.auth.dto

import com.zevra.backend.security.JwtTokenService
import com.zevra.backend.user.dto.UserResponse
import com.zevra.backend.user.model.User

data class LoginResponse(
    val accessToken: String,
    val tokenType: String,
    val expiresIn: Long,
    val user: UserResponse
) {
    companion object {
        fun from(token: JwtTokenService.AccessToken, user: User) = LoginResponse(
            accessToken = token.accessToken,
            tokenType = token.tokenType,
            expiresIn = token.expiresIn,
            user = UserResponse.from(user)
        )
    }
}
