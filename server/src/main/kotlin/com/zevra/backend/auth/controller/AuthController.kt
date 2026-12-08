package com.zevra.backend.auth.controller

import com.zevra.backend.auth.dto.RegisterRequest
import com.zevra.backend.auth.dto.LoginRequest
import com.zevra.backend.auth.dto.LoginResponse
import com.zevra.backend.auth.service.AuthService
import com.zevra.backend.security.JwtTokenService
import com.zevra.backend.user.dto.UserResponse
import com.zevra.backend.user.dto.ProfileResponse
import com.zevra.backend.user.repository.UserRepository
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val authService: AuthService,
    private val jwtTokenService: JwtTokenService,
    private val userRepository: UserRepository
) {

    @PostMapping("/register")
    fun register(@Valid @RequestBody request: RegisterRequest): ResponseEntity<UserResponse> =
        ResponseEntity.status(HttpStatus.CREATED).body(
            UserResponse.from(authService.register(request))
        )

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): ResponseEntity<LoginResponse> {
        val authenticated = authService.verifyCredentials(request.email, request.password)
            ?: throw AuthService.InvalidCredentialsException()
        val user = userRepository.findById(authenticated.id)
            ?: throw AuthService.InvalidCredentialsException()
        val token = jwtTokenService.createAccessToken(user)
        return ResponseEntity.ok(LoginResponse.from(token, user))
    }

    @GetMapping("/me")
    fun me(@AuthenticationPrincipal jwt: Jwt): ResponseEntity<ProfileResponse> {
        val id = jwt.subject.toLongOrNull()
            ?: throw AuthService.InvalidCredentialsException()
        val user = userRepository.findById(id)
            ?: throw AuthService.InvalidCredentialsException()
        if (user.status != com.zevra.backend.user.model.AccountStatus.ACTIVE) {
            throw AuthService.InvalidCredentialsException()
        }
        return ResponseEntity.ok(ProfileResponse.from(user))
    }
}
