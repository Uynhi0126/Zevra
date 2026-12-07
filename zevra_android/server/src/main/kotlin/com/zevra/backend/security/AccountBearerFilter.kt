package com.zevra.backend.security

import com.zevra.backend.user.model.AccountStatus
import com.zevra.backend.user.repository.UserRepository
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class AccountBearerFilter(private val userRepository: UserRepository) :
    OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val authentication = SecurityContextHolder.getContext().authentication
        if (authentication is JwtAuthenticationToken) {
            val jwt: Jwt = authentication.token
            if (jwt.getClaimAsString("typ") != "access") {
                throw InvalidBearerTokenException("JWT type is invalid")
            }
            val id = jwt.subject?.toLongOrNull()
                ?: throw InvalidBearerTokenException("JWT subject is invalid")
            val user = userRepository.findById(id)
                ?: throw InvalidBearerTokenException("Account is unavailable")
            if (user.status != AccountStatus.ACTIVE) {
                throw InvalidBearerTokenException("Account is unavailable")
            }
            val authorities = listOf(SimpleGrantedAuthority("ROLE_${user.role.name}"))
            val replacement = UsernamePasswordAuthenticationToken.authenticated(
                jwt,
                jwt,
                authorities
            )
            SecurityContextHolder.getContext().authentication = replacement
        }
        filterChain.doFilter(request, response)
    }
}
