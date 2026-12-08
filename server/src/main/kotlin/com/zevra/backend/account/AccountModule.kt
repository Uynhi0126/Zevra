package com.zevra.backend.account

import com.zevra.backend.auth.service.PasswordPolicy
import com.zevra.backend.common.CurrentActor
import com.zevra.backend.common.PageResponse
import com.zevra.backend.common.badRequest
import com.zevra.backend.common.clampPage
import com.zevra.backend.common.conflict
import com.zevra.backend.common.notFound
import com.zevra.backend.user.dto.ProfileResponse
import com.zevra.backend.user.model.AccountStatus
import com.zevra.backend.user.model.User
import com.zevra.backend.user.model.UserCreate
import com.zevra.backend.user.model.UserRole
import com.zevra.backend.user.repository.UserRepository
import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.util.Locale

data class UpdateProfileRequest(
    @field:NotBlank(message = "Full name is required.")
    @field:Size(min = 2, max = 120) val fullName: String = "",
    @field:Size(max = 32) val phoneNumber: String? = null,
    @field:Size(max = 2048) val avatarUrl: String? = null
)

data class ProvisionAccountRequest(
    @field:NotBlank @field:Email @field:Size(max = 254) val email: String = "",
    @field:NotBlank val password: String = "",
    @field:NotBlank @field:Size(min = 2, max = 120) val fullName: String = "",
    @field:Size(max = 32) val phoneNumber: String? = null
)

data class UpdateAccountStatusRequest(
    @field:NotBlank val status: String = "",
    @field:Size(max = 500) val reason: String? = null
)

data class AdminUserResponse(
    val id: String, val email: String, val fullName: String,
    val phoneNumber: String?, val role: String, val status: String,
    val createdAt: String, val updatedAt: String
) {
    companion object {
        fun from(u: User) = AdminUserResponse(
            u.id.toString(), u.email, u.fullName, u.phoneNumber,
            u.role.name, u.status.name, u.createdAt, u.updatedAt
        )
    }
}

@Service
class AccountService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val passwordPolicy: PasswordPolicy,
    private val jdbc: JdbcTemplate
) {
    fun provision(request: ProvisionAccountRequest, role: UserRole): User {
        passwordPolicy.validate(request.password)?.let {
            badRequest("VALIDATION_ERROR", it)
        }
        val email = request.email.trim().lowercase(Locale.ROOT)
        if (userRepository.existsByEmailIgnoreCase(email)) {
            conflict("EMAIL_ALREADY_EXISTS", "An account with this email already exists.")
        }
        return try {
            userRepository.createUser(
                UserCreate(
                    email = email,
                    passwordHash = passwordEncoder.encode(request.password),
                    role = role,
                    status = AccountStatus.ACTIVE,
                    fullName = request.fullName.trim(),
                    phoneNumber = request.phoneNumber?.trim()?.ifBlank { null }
                )
            )
        } catch (e: UserRepository.DuplicateEmailException) {
            conflict("EMAIL_ALREADY_EXISTS", "An account with this email already exists.")
        }
    }

    @Transactional
    fun createStaffAccount(
        providerId: Long,
        businessId: Long,
        request: ProvisionAccountRequest
    ): Pair<User, Long> {
        val business = jdbc.query(
            "SELECT provider_id FROM businesses WHERE id = ?",
            { rs, _ -> rs.getLong(1) }, businessId
        ).firstOrNull() ?: notFound("Business")
        if (business != providerId) {
            throw com.zevra.backend.common.DomainException(
                "ACCESS_DENIED", HttpStatus.FORBIDDEN,
                "You do not have permission to access this resource."
            )
        }
        val user = provision(request, UserRole.STAFF)
        jdbc.update(
            "INSERT INTO staff_profiles(user_id, business_id, is_active) VALUES (?, ?, 1)",
            user.id, businessId
        )
        val profileId = jdbc.queryForObject(
            "SELECT id FROM staff_profiles WHERE user_id = ?", Long::class.java, user.id
        )!!
        return user to profileId
    }
}

@RestController
@RequestMapping("/api/v1/users")
class UserAccountController(
    private val actor: CurrentActor,
    private val userRepository: UserRepository
) {
    @PatchMapping("/me")
    fun updateMe(@Valid @RequestBody request: UpdateProfileRequest): ProfileResponse {
        val me = actor.require()
        val updated = userRepository.updateProfile(
            me.id,
            request.fullName.trim(),
            request.phoneNumber?.trim()?.ifBlank { null },
            request.avatarUrl?.trim()?.ifBlank { null }
        ) ?: notFound("User")
        return ProfileResponse.from(updated)
    }
}

@RestController
@RequestMapping("/api/v1/admin")
class AdminAccountController(
    private val actor: CurrentActor,
    private val accountService: AccountService,
    private val userRepository: UserRepository
) {
    @PostMapping("/providers")
    fun createProvider(
        @Valid @RequestBody request: ProvisionAccountRequest
    ): ResponseEntity<AdminUserResponse> {
        actor.requireRole(UserRole.ADMIN)
        val user = accountService.provision(request, UserRole.PROVIDER)
        return ResponseEntity.status(HttpStatus.CREATED).body(AdminUserResponse.from(user))
    }

    @GetMapping("/users")
    fun listUsers(
        @RequestParam(required = false) role: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): PageResponse<AdminUserResponse> {
        actor.requireRole(UserRole.ADMIN)
        val (p, s) = clampPage(page, size)
        val roleFilter = role?.uppercase()?.also {
            if (runCatching { UserRole.valueOf(it) }.isFailure) {
                badRequest("VALIDATION_ERROR", "Unknown role.")
            }
        }
        val statusFilter = status?.uppercase()?.also {
            if (runCatching { AccountStatus.valueOf(it) }.isFailure) {
                badRequest("VALIDATION_ERROR", "Unknown status.")
            }
        }
        return PageResponse(
            userRepository.list(roleFilter, statusFilter, s, p * s).map(AdminUserResponse::from),
            p, s, userRepository.count(roleFilter, statusFilter)
        )
    }

    @GetMapping("/users/{id}")
    fun getUser(@PathVariable id: Long): AdminUserResponse {
        actor.requireRole(UserRole.ADMIN)
        return AdminUserResponse.from(userRepository.findById(id) ?: notFound("User"))
    }

    @PatchMapping("/users/{id}/status")
    fun updateStatus(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateAccountStatusRequest
    ): AdminUserResponse {
        val admin = actor.requireRole(UserRole.ADMIN)
        val status = runCatching { AccountStatus.valueOf(request.status.uppercase()) }
            .getOrElse { badRequest("VALIDATION_ERROR", "Unknown status.") }
        if (id == admin.id && status != AccountStatus.ACTIVE) {
            badRequest("VALIDATION_ERROR", "Admin cannot lock or disable their own account.")
        }
        val updated = userRepository.updateStatus(id, status) ?: notFound("User")
        return AdminUserResponse.from(updated)
    }
}

/**
 * Initial Admin provisioning: only when ZEVRA_ADMIN_EMAIL/ZEVRA_ADMIN_PASSWORD
 * are supplied via environment and no ADMIN account exists yet.
 */
@Component
class AdminBootstrap(
    private val userRepository: UserRepository,
    private val accountService: AccountService,
    @Value("\${zevra.admin.email:}") private val email: String,
    @Value("\${zevra.admin.password:}") private val password: String,
    @Value("\${zevra.admin.full-name:ZEVRA Admin}") private val fullName: String
) : ApplicationRunner {
    override fun run(args: ApplicationArguments) {
        if (email.isBlank() || password.isBlank()) return
        if (userRepository.existsAdmin()) return
        accountService.provision(
            ProvisionAccountRequest(email = email, password = password, fullName = fullName),
            UserRole.ADMIN
        )
    }
}
