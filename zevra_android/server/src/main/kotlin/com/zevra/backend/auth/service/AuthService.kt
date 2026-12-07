package com.zevra.backend.auth.service

import com.zevra.backend.auth.dto.RegisterRequest
import com.zevra.backend.auth.dto.AuthenticatedUser
import com.zevra.backend.user.model.AccountStatus
import com.zevra.backend.user.model.User
import com.zevra.backend.user.model.UserCreate
import com.zevra.backend.user.model.UserRole
import com.zevra.backend.user.repository.UserRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.Locale

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val passwordPolicy: PasswordPolicy
) {
    private val dummyPasswordHash = passwordEncoder.encode(
        "ZEVRA_DUMMY_PASSWORD_NOT_FOR_STORAGE"
    )

    @Transactional
    fun register(request: RegisterRequest): User {
        val passwordError = passwordPolicy.validate(request.password)
        if (passwordError != null) throw ValidationException(mapOf("password" to passwordError))
        if (request.role != null) throw AccessDeniedException("Role cannot be assigned publicly.")
        if (request.status != null) throw AccessDeniedException("Account status cannot be assigned publicly.")

        val normalizedEmail = normalizeEmail(request.email)
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw EmailAlreadyExistsException()
        }

        val fullName = request.fullName.trim()
        val phoneNumber = request.phoneNumber?.trim()?.ifBlank { null }
        val passwordHash = passwordEncoder.encode(request.password)
        try {
            return userRepository.createCustomer(
                UserCreate(
                    email = normalizedEmail,
                    passwordHash = passwordHash,
                    role = UserRole.CUSTOMER,
                    status = AccountStatus.ACTIVE,
                    fullName = fullName,
                    phoneNumber = phoneNumber
                )
            )
        } catch (_: com.zevra.backend.user.repository.UserRepository.DuplicateEmailException) {
            throw EmailAlreadyExistsException()
        }
    }

    fun verifyCredentials(email: String, password: String): AuthenticatedUser? {
        val normalizedEmail = normalizeEmail(email)
        val user = userRepository.findByEmailIgnoreCase(normalizedEmail)
        val hashToCheck = user?.passwordHash ?: dummyPasswordHash
        val passwordMatches = try {
            passwordPolicy.validate(password) == null &&
                passwordEncoder.matches(password, hashToCheck)
        } catch (_: IllegalArgumentException) {
            false
        }
        if (user == null || !passwordMatches) return null
        if (user.status != AccountStatus.ACTIVE) return null
        return AuthenticatedUser.from(user)
    }

    private fun normalizeEmail(email: String): String =
        email.trim().lowercase(Locale.ROOT)

    class ValidationException(val fieldErrors: Map<String, String>) :
        RuntimeException("Request validation failed")

    class EmailAlreadyExistsException :
        RuntimeException("Email already exists")

    class AccessDeniedException(message: String) :
        RuntimeException(message)

    class InvalidCredentialsException :
        RuntimeException("Invalid credentials")
}
